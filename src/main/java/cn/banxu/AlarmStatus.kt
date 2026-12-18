package cn.banxu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay

@Composable fun AlarmStatus(access:AlarmAccess,hasAlarms:Boolean,refresh:()->Unit){
    val c=LocalContext.current
    val check by selfCheck.collectAsState()
    val registered by booked.collectAsState()
    val failed by bookingFailure.collectAsState()
    val waiting by retries.collectAsState()
    val ringing by playing.collectAsState()
    var confirm by rememberSaveable{mutableStateOf(false)}
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    var resumed by remember{mutableStateOf(false)}
    LifecycleResumeEffect(Unit){
        now=System.currentTimeMillis()
        resumed=true
        onPauseOrDispose{resumed=false}
    }
    LaunchedEffect(check.at,resumed){
        while(resumed){
            now=System.currentTimeMillis()
            if(check.at>0 && now>=check.at+30_000)c.restoreProbe()
            delay(if(check.at>0)1000L else 10000L)
        }
    }
    val system=remember(registered,waiting,check.at,now/10000,resumed){runCatching{c.clock.nextAlarmClock}.getOrNull()}
    val active=check.at>0
    val entries=registered+waiting.map{it.at}+listOfNotNull(check.at.takeIf{it>0})
    val next=nextBooking(entries,now,system?.triggerTime,system?.showIntent?.creatorPackage==c.packageName)
    val ready=access.precise && access.notify
    val status=when{
        !ready->"未调度"
        failed->"登记不完整"
        next==null->"暂无计划"
        next.confirmed->"系统已登记"
        else->"已登记"
    }
    val error=!ready || failed
    Panel{
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("闹钟运行状态",Modifier.weight(1f),fontWeight=FontWeight.Bold,fontSize=17.sp)
            val ink=if(error)colors.error else colors.primary
            Text(status,Modifier.background(ink.copy(.1f),CircleShape).padding(horizontal=10.dp,vertical=4.dp),
                color=ink,fontWeight=FontWeight.Medium,fontSize=12.sp)
        }
        if(next!=null && ready){
            val kind=when{
                next.at==check.at->"自检"
                waiting.any{it.at==next.at}->"补响"
                else->"工作闹钟"
            }
            Text(next.at.localStamp(),Modifier.padding(top=10.dp),fontWeight=FontWeight.SemiBold,fontSize=21.sp)
            Text("下一次 · "+kind+if(next.confirmed)"" else "  ·  未获系统首条闹钟确认",
                fontSize=12.sp,color=colors.onSurfaceVariant)
        }else if(!hasAlarms) Text("暂无启用的工作闹钟",Modifier.padding(top=8.dp),fontSize=14.sp,color=colors.onSurfaceVariant)
        if(access.missing.isNotEmpty())Text("请开启："+access.missing.joinToString("、"),
            Modifier.padding(top=8.dp),color=colors.error,fontSize=13.sp)
        if(access.lowChannel)Text("上班闹钟通知优先级较低，请点下方「闹钟通知」检查悬浮和锁屏提醒。",color=colors.error,fontSize=13.sp)
        if(failed && ready)TextButton(refresh){Text("重新登记工作闹钟")}
        if(devicePhone==Phone.OPPO){
            val guard by guardState.collectAsState()
            var enabled by remember{mutableStateOf(c.guardEnabled)}
            val late by lastDelay.collectAsState()
            HorizontalDivider(Modifier.padding(vertical=12.dp),color=colors.outlineVariant)
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f).padding(end=12.dp)){
                    Text("ColorOS 闹钟守护",fontWeight=FontWeight.SemiBold)
                    Text(when{
                        !enabled->"已关闭，仅使用系统调度"
                        !ready->"等待精确闹钟和通知权限"
                        guard==GuardState.FAILED->"启动受限，请允许后台活动后重试"
                        else->guard.title
                    },color=if(enabled && guard==GuardState.FAILED)colors.error else colors.primary,fontSize=13.sp)
                }
                Switch(checked=enabled,onCheckedChange={enabled=it;c.enableGuard(it)})
            }
            Text("有提醒时保留常驻通知，降低后台冻结风险。请在应用耗电管理中允许后台活动，并开启横幅、锁屏通知和全屏提醒。",
                color=colors.onSurfaceVariant,fontSize=13.sp,lineHeight=19.sp)
            if(enabled && guard==GuardState.FAILED && ready)TextButton(refresh){Text("重试启动守护")}
            if(late.isNotEmpty())Text(late,Modifier.padding(top=6.dp),color=colors.error,fontSize=13.sp)
        }
        HorizontalDivider(Modifier.padding(vertical=12.dp),color=colors.outlineVariant)
        Row(verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("后台响铃自检",fontWeight=FontWeight.SemiBold)
                Text(when{
                    active && now>=check.at->"等待系统触发…"
                    active->"剩余 ${(check.at-now+999)/1000} 秒 · 可熄屏"
                    else->"60 秒后试响，不补响"
                },fontSize=13.sp,color=colors.onSurfaceVariant)
            }
            if(active)OutlinedButton({c.cancelProbe()}){Text("取消自检")}
            else Button({confirm=true},enabled=ready && ringing.isBlank()){Text("开始自检")}
        }
        if(!active && check.result.isNotEmpty())Text(check.result,Modifier.padding(top=6.dp),fontSize=13.sp,color=colors.onSurfaceVariant)
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},containerColor=colors.surface,
        icon={Icon(Icons.Rounded.Alarm,null,tint=colors.primary)},title={Text("一分钟后试响？")},
        text={Text("将使用系统默认闹钟音，最长响 15 秒。确认后请返回桌面或熄屏，请勿清理「${c.getString(R.string.app_name)}」。上滑或点通知中的「停止」即可结束，不修改排班。")},
        confirmButton={Button({confirm=false;now=System.currentTimeMillis();c.startProbe()}){Text("确认试响")}},
        dismissButton={TextButton({confirm=false}){Text("取消")}})
}
