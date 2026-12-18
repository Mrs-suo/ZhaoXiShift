package cn.banxu

import android.app.*
import android.content.*
import android.net.Uri
import android.os.*
import kotlinx.coroutines.flow.MutableStateFlow

private const val ENABLED="oppo_guard"
private const val CHANNEL="shift_guard"
private const val NOTICE=21
internal enum class GuardState(val title:String){
    IDLE("暂无计划"), STARTING("启动中"), ACTIVE("守护中"), FAILED("未能启动"), OFF("已关闭")
}
internal val guardState=MutableStateFlow(GuardState.IDLE)
internal val Context.guardEnabled get()=devicePhone==Phone.OPPO && bootStore.getBoolean(ENABLED,true)
internal fun Context.enableGuard(enable:Boolean){
    bootStore.edit().putBoolean(ENABLED,enable).apply()
    syncGuard()
}

internal data class Deadline(val action:String,val key:String,val at:Long){
    // Allow the system receiver to run first. A Handler cannot wake a sleeping CPU.
    fun waitMs(now:Long)=(at+1000L-now).coerceAtLeast(0L)
    fun expired(now:Long)=now-at>=if(action==PROBE)PROBE_GRACE else 60_000L
}
internal fun guardDeadline(enabled:Boolean,allowed:Boolean,entries:List<Deadline>,now:Long):Deadline? {
    if(!enabled || !allowed)return null
    // A delayed callback can span multiple alarms. Never let an expired entry
    // rebuild the queue and discard a newer alarm that is still in its window.
    return entries.filter{it.at<=now && !it.expired(now)}
        .minByOrNull{when(it.action){FIRE->0;RETRY->1;else->2}}
        ?:entries.minByOrNull{it.at}
}

private fun Context.deadlines()=buildList{
    val last=bootStore.getString("last",null)
    queued().filter{it.key!=last}.forEach{add(Deadline(FIRE,it.key,it.atMillis()))}
    savedRetries().forEach{add(Deadline(RETRY,it.source,it.at))}
    val at=bootStore.getLong(PROBE_AT,0)
    if(at>0)add(Deadline(PROBE,at.toString(),at))
}
private fun Context.target()=guardDeadline(guardEnabled,exact && visibleAlarm,deadlines(),System.currentTimeMillis())

// Refreshing the calendar replaces the queue with future events. Check the old
// queue first when ColorOS unfreezes us on return to the app.
internal fun Context.checkGuardOnResume(){
    val next=target()?:return
    val now=System.currentTimeMillis()
    if(now>=next.at)deliverGuard(next)
}

private fun Context.deliverGuard(next:Deadline){
    trace(if(next.expired(System.currentTimeMillis()))"守护检查 · 已超时，不补播" else "守护检查 · 核对到期提醒")
    val event=Intent(next.action,Uri.fromParts("banxu",next.key,null))
    Wake().dispatch(this,event)
    if(next.action==PROBE)clock.cancel(signal(PROBE,next.key))
}

// All updates, including receiver callbacks, are serialized on the main looper.
private var running:AlarmGuard?=null
internal fun Context.syncGuard(){
    if(devicePhone!=Phone.OPPO)return
    running?.let{it.requestRefresh();return}
    if(target()==null){
        guardState.value=if(guardEnabled)GuardState.IDLE else GuardState.OFF
        return
    }
    if(guardState.value==GuardState.STARTING)return
    guardState.value=GuardState.STARTING
    runCatching{startForegroundService(Intent(this,AlarmGuard::class.java))?:error("service missing")}
        .onFailure{
            guardState.value=GuardState.FAILED
            trace("守护服务启动被拒 · "+it.javaClass.simpleName)
        }
}

class AlarmGuard:Service(){
    private val main=Handler(Looper.getMainLooper())
    private var armed:Deadline?=null
    private var listening=false
    private val screen=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){requestRefresh()}
    }
    private val update=Runnable{refresh()}
    internal fun requestRefresh(){
        main.removeCallbacks(update)
        main.post(update)
    }
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        running=this
        return refresh()
    }
    private fun finishGuard(state:GuardState):Int{
        main.removeCallbacks(update)
        running=null
        armed=null
        guardState.value=state
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
    }
    private fun refresh():Int{
        if(running!==this)return START_NOT_STICKY
        main.removeCallbacks(update)
        val next=target()?:return finishGuard(if(guardEnabled)GuardState.IDLE else GuardState.OFF)
        if(next!=armed){
            try{
                notices.createNotificationChannel(NotificationChannel(CHANNEL,"闹钟守护",NotificationManager.IMPORTANCE_LOW).apply{
                    setSound(null,null)
                    setShowBadge(false)
                })
                val note=Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.alarm_status)
                    .setContentTitle("朝夕班表 · 闹钟守护")
                    .setContentText("下次提醒  "+next.at.localStamp())
                    .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(home())
                    .setShowWhen(false).setOnlyAlertOnce(true).setOngoing(true)
                    .setCategory(Notification.CATEGORY_SERVICE).build()
                startForeground(NOTICE,note)
                if(!listening){
                    val filter=IntentFilter(Intent.ACTION_SCREEN_ON)
                    if(Build.VERSION.SDK_INT>=33)registerReceiver(screen,filter,Context.RECEIVER_NOT_EXPORTED)
                    else registerReceiver(screen,filter)
                    listening=true
                }
            }catch(e:RuntimeException){
                trace("守护不可用 · "+e.javaClass.simpleName)
                return finishGuard(GuardState.FAILED)
            }
            armed=next
            guardState.value=GuardState.ACTIVE
            trace("闹钟守护 · "+next.at.localStamp())
        }
        val now=System.currentTimeMillis()
        val delay=next.waitMs(now)
        if(delay>0)main.postDelayed(update,delay)
        else{
            // Re-read persisted state above. Wake also checks today's shift, skips and
            // consumption token, so a late OS broadcast cannot ring the same event twice.
            deliverGuard(next)
            requestRefresh()
        }
        return START_STICKY
    }
    override fun onDestroy(){
        main.removeCallbacks(update)
        if(listening)unregisterReceiver(screen)
        if(running===this){
            running=null
            guardState.value=GuardState.FAILED
        }
        trace("闹钟守护结束")
        super.onDestroy()
    }
}
