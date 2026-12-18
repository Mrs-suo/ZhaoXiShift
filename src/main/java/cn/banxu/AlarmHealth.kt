package cn.banxu

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.*
import java.time.format.DateTimeFormatter

enum class Phone(val display:String){
    MI("小米"),REDMI("Redmi"),VIVO("vivo"),IQOO("iQOO"),OPPO("OPPO"),OTHER("Android");
    val mi get()=this==MI || this==REDMI
    val vivo get()=this==VIVO || this==IQOO
}
fun phoneFor(brand:String,manufacturer:String,model:String):Phone{
    val names=listOf(brand,manufacturer,model).map{it.trim().lowercase()}
    return when{
        names.any{it=="oppo" || it.startsWith("oppo ")}->Phone.OPPO
        names.any{it.startsWith("iqoo")}->Phone.IQOO
        names.any{it.startsWith("redmi")}->Phone.REDMI
        names.any{it=="vivo" || it.startsWith("vivo ")}->Phone.VIVO
        names.any{it=="xiaomi" || it=="poco"}->Phone.MI
        else->Phone.OTHER
    }
}
val devicePhone get()=phoneFor(Build.BRAND,Build.MANUFACTURER,Build.MODEL)

const val PROBE="cn.banxu.PROBE"
const val PROBE_LABEL="后台自检"
const val PROBE_DELAY=60_000L
const val PROBE_LENGTH=15_000L
internal const val PROBE_AT="probe_at"
private const val PROBE_RESULT="probe_result"
internal const val PROBE_GRACE=30_000L
data class CheckState(val at:Long=0,val result:String="")
val selfCheck=MutableStateFlow(CheckState())
val booked=MutableStateFlow<List<Long>>(emptyList())
val bookingFailure=MutableStateFlow(false)
private val stamp=DateTimeFormatter.ofPattern("M月d日 HH:mm:ss")
fun Long.localStamp():String=Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).format(stamp)
fun Event.atMillis():Long=time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun probeDue(expected:Long,received:Long,now:Long)=
    expected>0 && expected==received && now>=expected && now-expected<PROBE_GRACE
fun probeClashes(at:Long,work:List<Long>)=work.any{
    it>at-RING_DURATION_MS && it<at+PROBE_GRACE+PROBE_LENGTH
}
data class Booking(val at:Long,val confirmed:Boolean)
fun nextBooking(times:List<Long>,now:Long,systemTime:Long?,owned:Boolean):Booking?{
    val first=times.filter{it>now}.minOrNull()?:return null
    return Booking(first,owned && systemTime==first)
}
fun Context.probeReport(at:Long,message:String){
    bootStore.edit().putLong(PROBE_AT,at).putString(PROBE_RESULT,message).apply()
    selfCheck.value=CheckState(at,message)
    syncGuard()
}
fun Context.cancelProbe(reason:String="已取消自检"){
    val at=bootStore.getLong(PROBE_AT,0)
    if(at>0)trace(reason)
    if(at>0)clock.cancel(signal(PROBE,at.toString()))
    probeReport(0,reason)
}
fun Context.restoreProbe(reset:Boolean=false){
    val at=bootStore.getLong(PROBE_AT,0)
    val now=System.currentTimeMillis()
    when{
        at<=0->selfCheck.value=CheckState(0,bootStore.getString(PROBE_RESULT,"").orEmpty())
        reset || at>now+PROBE_DELAY || now-at>=PROBE_GRACE->cancelProbe("自检已过期，请重新测试")
        !exact || !visibleAlarm->cancelProbe("权限不足，自检已取消")
        probeClashes(at,booked.value+retries.value.map{it.at})->cancelProbe("与正式闹钟冲突，已取消自检")
        else->selfCheck.value=CheckState(at)
    }
}
fun Context.startProbe(){
    val at=System.currentTimeMillis()+PROBE_DELAY
    if(bootStore.getLong(PROBE_AT,0)>0)return
    if(!exact || !visibleAlarm)return probeReport(0,"请先开启精确闹钟和通知")
    if(playing.value.isNotEmpty() || probeClashes(at,booked.value+retries.value.map{it.at}))
        return probeReport(0,"与响铃时间冲突，请稍后再试")
    runCatching{
        clock.setAlarmClock(AlarmManager.AlarmClockInfo(at,home()),signal(PROBE,at.toString()))
        probeReport(at,"")
        trace("自检已登记 · "+at.localStamp())
        traceEnvironment()
    }.onFailure{probeReport(0,"未能登记自检，请检查闹钟权限")}
}
fun Context.receiveProbe(intent:Intent){
    val at=bootStore.getLong(PROBE_AT,0)
    val key=intent.data?.schemeSpecificPart?.toLongOrNull()?:return
    if(key!=at || at<=0)return
    triggerTrace("自检",at)
    val now=System.currentTimeMillis()
    if(!probeDue(at,key,now))return cancelProbe("自检超时，未试响")
    if(!exact || !visibleAlarm)return cancelProbe("权限不足，未试响")
    val day=LocalDateTime.now()
    val work=if(unlocked)readPlan().upcoming(day).map{it.atMillis()} else queued().map{it.atMillis()}
    if(playing.value.isNotEmpty() || probeClashes(now,work+savedRetries().map{it.at}))
        return cancelProbe("正式闹钟优先，本次自检已跳过")
    probeReport(0,"已收到系统触发，等待播放")
    runCatching{
        startForegroundService(Intent(this,Sound::class.java)
            .putExtra("probe",true).putExtra("label",PROBE_LABEL+"   "+day.toLocalTime().toString().take(5)))
    }.onFailure{
        trace("自检服务启动失败 · "+it.javaClass.simpleName)
        probeReport(0,"系统未能启动试响服务")
    }
}
