package cn.banxu

import android.app.*
import android.content.Context
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.*
import android.provider.Settings
import android.view.Display
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val TRACE="alarm_trace_v1"
private val format=DateTimeFormatter.ofPattern("MM-dd HH:mm:ss.SSS")
internal val traceVersion=MutableStateFlow(0)
internal fun appendTrace(previous:String,line:String)=
    (previous.lines().filter{it.isNotBlank()}+line.replace(Regex("[\\r\\n]+")," ").take(360))
        .takeLast(100).joinToString("\n")

internal fun Context.traceLines()=bootStore.getString(TRACE,"").orEmpty()
internal val lastDelay=MutableStateFlow("")
internal fun Context.clearTrace(){
    bootStore.edit().remove(TRACE).remove("alarm_delay").apply()
    lastDelay.value=""
    traceVersion.value++
}

// Only main-thread events with fixed descriptions. Never pass Intent data, labels or exception messages.
internal fun Context.trace(event:String){
    runCatching{
        val stamp=Instant.now().atZone(ZoneId.systemDefault()).format(format)
        bootStore.edit().putString(TRACE,appendTrace(traceLines(),"$stamp  $event")).apply()
        traceVersion.value++
    }
}
internal fun Context.triggerTrace(kind:String,at:Long){
    val now=System.currentTimeMillis()
    trace("$kind · 收到触发，计划 "+at.localStamp()+"，偏差 "+(now-at)+" ms")
    if(devicePhone==Phone.OPPO && now-at>=3000L){
        val warning="最近延迟 · "+at.localStamp()+" "+kind+"晚了 "+(now-at)/1000+" 秒，请检查后台活动和电池优化。"
        bootStore.edit().putString("alarm_delay",warning).apply()
        lastDelay.value=warning
    }
}

internal fun Context.screenInfo():String{
    val state=getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)?.state
    val screen=when(state){
        Display.STATE_ON->"亮屏"
        Display.STATE_OFF->"熄屏"
        Display.STATE_DOZE,Display.STATE_DOZE_SUSPEND->"息屏显示"
        else->"屏幕状态未知"
    }
    return screen+if(getSystemService(KeyguardManager::class.java).isKeyguardLocked)" · 已锁定" else " · 未锁定"
}

internal data class Finding(val name:String,val value:String,val warning:Boolean=false)
internal fun Context.alarmChecks():List<Finding>{
    val a=alarmAccess()
    val power=getSystemService(PowerManager::class.java)
    val sound=getSystemService(AudioManager::class.java)
    val channel=notices.getNotificationChannel("bell")
    val level=channel?.importance
    val restricted=Build.VERSION.SDK_INT>=28 && getSystemService(ActivityManager::class.java).isBackgroundRestricted
    val volume=sound.getStreamVolume(AudioManager.STREAM_ALARM)
    fun permission(label:String,ok:Boolean)=Finding(label,if(ok)"允许" else "未允许",!ok)
    return buildList{
        add(permission("精确闹钟",a.precise))
        add(permission("闹钟通知",a.notify))
        add(Finding("通知优先级",when(level){
            null->"未创建";0->"禁止";1,2->"低";3->"默认";4,5->"高";else->"未知"
        },level==null || level in 0..3))
        if(Build.VERSION.SDK_INT>=34)add(permission("全屏提醒",a.full))
        if(a.xiaomi)add(Finding("锁屏与后台弹窗",when(a.mi){true->"允许";false->"未允许";null->"手动检查"},a.mi==false))
        if(devicePhone==Phone.OPPO)add(Finding("兼容悬浮窗",if(Settings.canDrawOverlays(this@alarmChecks))"允许" else "未开启（可选）"))
        if(Build.VERSION.SDK_INT>=28)add(Finding("系统后台限制",if(restricted)"受限" else if(devicePhone==Phone.OPPO)"厂商策略需手动检查" else "未检测到",restricted))
        if(devicePhone==Phone.OPPO)add(Finding("闹钟守护",guardState.value.title,guardState.value==GuardState.FAILED))
        add(Finding("省电模式",if(power.isPowerSaveMode)"开启" else "关闭",power.isPowerSaveMode))
        add(Finding("电池优化",if(power.isIgnoringBatteryOptimizations(packageName))"已豁免" else "未豁免"))
        add(Finding("闹钟音量","$volume / "+sound.getStreamMaxVolume(AudioManager.STREAM_ALARM),volume==0))
    }
}
internal fun Context.traceEnvironment(){
    runCatching{trace(screenInfo()+" · "+alarmChecks().joinToString("，"){it.name+"="+it.value})}
        .onFailure{trace("部分系统状态不可读")}
}
internal fun diagnosticText(device:String,checks:List<Finding>,lines:String)=buildString{
    appendLine("朝夕班表 · 闹钟诊断")
    appendLine(device)
    appendLine("\n当前状态")
    checks.forEach{appendLine(it.name+"  "+it.value)}
    appendLine("\n最近事件（本地时间，最多 100 条）")
    appendLine(lines.ifBlank{"暂无记录"})
    appendLine("播放启动不代表声音可听。窗口已添加不代表横幅可见。厂商后台开关需手动确认。")
}
