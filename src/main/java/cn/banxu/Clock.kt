package cn.banxu

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.*
import java.time.*

internal val Context.unlocked get()=getSystemService(UserManager::class.java).isUserUnlocked
internal val Context.bootStore get()=createDeviceProtectedStorageContext().getSharedPreferences("wake",Context.MODE_PRIVATE)
val Context.store get()=if(unlocked)getSharedPreferences("local",Context.MODE_PRIVATE) else bootStore
fun Context.readPlan()=store.getString("plan",null)?.let(Plan::decode)?.individualSwitches()?:Plan()
val Context.clock get()=getSystemService(AlarmManager::class.java)!!
val Context.notices get()=getSystemService(NotificationManager::class.java)!!
val Context.exact get()=Build.VERSION.SDK_INT<31 || clock.canScheduleExactAlarms()
val Context.visibleAlarm get()=notices.areNotificationsEnabled() && notices.getNotificationChannel("bell")?.importance!=0
internal const val FIRE="cn.banxu.FIRE"
internal const val RETRY="cn.banxu.RETRY"
private const val SNOOZE="cn.banxu.SNOOZE"
private const val STOP="cn.banxu.STOP"
fun Context.home()=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
internal fun Context.signal(action:String,key:String?=null)=PendingIntent.getBroadcast(this,2,
    Intent(this,Wake::class.java).setAction(action).apply{
        if(key!=null)data=android.net.Uri.fromParts("banxu",key,null)
    },PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

private fun Context.register(events:List<Event>):Boolean {
    val accepted=mutableListOf<Long>()
    val previous=bootStore.getStringSet("queue",emptySet()).orEmpty()
    val queue=events.map{it.key}.toSet()
    bootStore.edit().putStringSet("queue",queue).apply()
    clock.cancel(signal(FIRE)) // retire 0.4 single pending intent
    for(key in previous-queue)clock.cancel(signal(FIRE,key))
    if(!exact || !visibleAlarm){
        queue.forEach{clock.cancel(signal(FIRE,it))}
        booked.value=emptyList()
        bookingFailure.value=queue.isNotEmpty()
        return queue.isEmpty()
    }
    return try{
        val show=home()
        events.forEach{event->
            val time=event.atMillis()
            clock.setAlarmClock(AlarmManager.AlarmClockInfo(time,show),signal(FIRE,event.key))
            accepted.add(time)
        }
        true
    }catch(e:RuntimeException){trace("登记失败 · "+e.javaClass.simpleName);android.util.Log.e("Banxu","登记失败",e);false}
    finally{
        booked.value=accepted.toList()
        bookingFailure.value=accepted.size!=events.size
    }
}
private const val RETRY_PREFIX="retry:"
internal val retries=MutableStateFlow<List<BellRetry>>(emptyList())
internal fun Context.savedRetries()=bootStore.all.mapNotNull{(name,value)->
    if(name.startsWith(RETRY_PREFIX) && value is Long)BellRetry(name.removePrefix(RETRY_PREFIX),value) else null
}.sortedBy{it.at}

internal fun Context.cancelRetry(item:BellRetry){
    bootStore.edit().remove(RETRY_PREFIX+item.source).apply()
    clock.cancel(signal(RETRY,item.source))
    retries.value=savedRetries()
    syncGuard()
}

private fun Context.refreshRetries(plan:Plan?){
    val now=System.currentTimeMillis()
    for(item in savedRetries()){
        if(!item.valid(plan) || now>=item.at+60_000L || !exact || !visibleAlarm){
            cancelRetry(item)
        }else if(item.at>now){
            runCatching{
                clock.setAlarmClock(AlarmManager.AlarmClockInfo(item.at,home()),signal(RETRY,item.source))
            }.onFailure{
                android.util.Log.e("Banxu","补响登记失败",it)
                cancelRetry(item)
            }
        }
    }
    retries.value=savedRetries()
}

fun Context.schedule(plan:Plan):Boolean{
    refreshRetries(plan)
    return register(plan.upcoming(LocalDateTime.now())).also{restoreProbe();syncGuard()}
}

// Only date, shift and minute are needed before the first unlock.
internal fun Context.queued()=bootStore.getStringSet("queue",emptySet()).orEmpty().mapNotNull{key->
    runCatching{
        val (d,s,m)=key.split('/')
        Event(LocalDate.parse(d),Bell(Shift.valueOf(s),m.toInt()))
    }.getOrNull()
}.sortedBy{it.time}

private fun Context.enqueueRetry(item:BellRetry):Boolean{
    bootStore.edit().putLong(RETRY_PREFIX+item.source,item.at).apply()
    refreshRetries(if(unlocked)readPlan() else null)
    syncGuard()
    return item in retries.value
}

// Broadcast delivery and service lifecycle callbacks are serialized on the main thread.
private var activeAction:Pair<String,(Boolean)->Unit>?=null
private var focusedTarget:java.lang.ref.WeakReference<AlarmDisplay>?=null

internal fun dueWork(events:List<Event>,key:String?,last:String?,now:LocalDateTime)=events.find{
    it.key==key && it.key!=last && !it.time.isAfter(now) && now<it.time.plusMinutes(1)
}

class Wake:BroadcastReceiver(){
    override fun onReceive(c:Context,i:Intent){
        dispatch(c,i)
    }
    internal fun dispatch(c:Context,i:Intent){
        if(i.action==PROBE){c.receiveProbe(i);return}
        if(i.action==Intent.ACTION_LOCKED_BOOT_COMPLETED || i.action==Intent.ACTION_TIME_CHANGED ||
            i.action==Intent.ACTION_MY_PACKAGE_REPLACED)c.restoreProbe(reset=true)
        if(i.action==STOP || i.action==SNOOZE){
            val active=activeAction?:return
            if(i.data?.schemeSpecificPart==active.first)active.second(i.action==SNOOZE)
            return
        }
        val plan=if(c.unlocked)c.readPlan() else null
        val now=LocalDateTime.now()
        val pending=c.queued()
        if(i.action==RETRY){
            val item=c.savedRetries().find{it.source==i.data?.schemeSpecificPart}
            if(item!=null && item.due(System.currentTimeMillis())){
                c.triggerTrace("补响",item.at)
                c.cancelRetry(item)
                if(c.visibleAlarm && item.valid(plan) && playing.value.isEmpty()){
                    val label=item.shift.title+" · 再次提醒   "+item.time.toLocalTime().toString().take(5)
                    runCatching{
                        c.startForegroundService(Intent(c,Sound::class.java).putExtra("label",label)
                            .putExtra("retry",true).putExtra("source",item.source))
                    }.onFailure{c.trace("补响启动失败 · "+it.javaClass.simpleName);android.util.Log.e("Banxu","补响启动失败",it)}
                }
            }
        }
        if(i.action==FIRE && c.visibleAlarm){
            val key=i.data?.schemeSpecificPart?:i.getStringExtra("key")
            pending.find{it.key==key}?.let{c.triggerTrace("工作闹钟",it.atMillis())}
            val event=dueWork(plan?.events(now.toLocalDate())?:pending,key,c.bootStore.getString("last",null),now)
            if(event!=null){
                runCatching{
                    c.startForegroundService(Intent(c,Sound::class.java).putExtra("source",event.key).putExtra("label",
                        event.bell.shift.title+"   "+event.bell.minute.hm()))
                    c.bootStore.edit().putString("last",event.key).apply()
                }.onFailure{c.trace("启动闹钟失败 · "+it.javaClass.simpleName);android.util.Log.e("Banxu","启动闹钟失败",it)}
            }else{
                c.trace("未播放 · 排班已变、重复或超出触发窗口")
            }
        }
        if(i.action==FIRE && !c.visibleAlarm)c.trace("通知不可用 · 未启动工作闹钟")
        if(plan==null){c.refreshRetries(null);c.register(pending.filter{it.time>now});c.syncGuard()}
        else{
            c.schedule(plan)
            refreshWidgets(c,plan)
        }
    }
}
internal val playing=MutableStateFlow("")
fun Context.alarmBanner(label:String,again:Boolean,token:String,open:PendingIntent):Notification{
    val time=label.takeLast(5)
    val probe=label.startsWith(PROBE_LABEL)
    val shift=if(probe)PROBE_LABEL else work.firstOrNull{label.startsWith(it.title)}?.title?:"工作闹钟"
    val later=signal(SNOOZE,token)
    val stop=signal(STOP,token)
    val config=resources.configuration
    val width=config.screenWidthDp/config.fontScale.coerceAtLeast(1f)
    // SystemUI sizes action chips from their text. Reduce padding on narrow screens.
    val pad=when{
        width>=390f->"　 "
        width>=350f->"　"
        else->""
    }
    val right=if(width>=330f)pad+"　" else ""
    val green=getColor(R.color.alarm_ink)
    fun accent(text:String,color:Int)=android.text.SpannableString(text).apply{
        setSpan(android.text.style.ForegroundColorSpan(color),0,length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD),0,length,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    val heading=android.text.TextUtils.concat(accent(time,green),"    ",shift)
    val description=if(probe)"单次试响 · 15 秒后停止" else if(again)"${getString(R.string.app_name)} · 再次提醒" else "${getString(R.string.app_name)} · 稍后再响间隔 10 分钟"
    return Notification.Builder(this,"bell").setSmallIcon(R.drawable.alarm_status)
        .setContentTitle(heading).setContentText(description)
        .setCategory(Notification.CATEGORY_ALARM).setShowWhen(false)
        .setVisibility(Notification.VISIBILITY_PUBLIC).setOngoing(true).setContentIntent(open)
        .setFullScreenIntent(open,true)
        .apply{if(Build.VERSION.SDK_INT>=31)setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)}
        .apply{if(!probe)addAction(Notification.Action.Builder(null,accent(pad+"稍后再响"+pad.reversed(),green),later).build())}
        .addAction(Notification.Action.Builder(null,accent(right+"停止"+right.reversed(),getColor(R.color.alarm_stop_ink)),stop).build())
        .build()
}

class Sound:Service(){
    private var currentDisplay:AlarmDisplay?=null
    private var player:MediaPlayer?=null
    private var backup:ToneGenerator?=null
    private var lock:PowerManager.WakeLock?=null
    private val handler=Handler(Looper.getMainLooper())
    private val beep=object:Runnable{
        override fun run(){
            backup?.startTone(ToneGenerator.TONE_PROP_BEEP2,700)
            handler.postDelayed(this,1500)
        }
    }
    private fun fallback(){
        if(backup!=null)return
        runCatching{backup=ToneGenerator(AudioManager.STREAM_ALARM,85);handler.post(beep)}
            .onFailure{android.util.Log.e("Banxu","备用音不可用",it)}
    }
    override fun onBind(i:Intent?)=null
    override fun onStartCommand(i:Intent?,flags:Int,id:Int):Int{
        val label=i?.getStringExtra("label")?:return START_NOT_STICKY
        val probe=i.getBooleanExtra("probe",false)
        if(probe && playing.value.isNotEmpty()){
            probeReport(0,"正式闹钟优先，本次自检已跳过")
            return START_NOT_STICKY
        }
        playing.value=label
        trace("响铃服务启动 · "+when{probe->"自检";i.getBooleanExtra("retry",false)->"补响";else->"工作闹钟"})
        ensureBellChannel()
        currentDisplay?.dispose()
        val display=AlarmDisplay(this,probe)
        currentDisplay=display
        focusedTarget=java.lang.ref.WeakReference(display)
        val open=PendingIntent.getActivity(this,3,ringIntent(),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val token=java.util.UUID.randomUUID().toString()
        val source=i.getStringExtra("source")
        val again=i.getBooleanExtra("retry",false)
        activeAction=token to {snooze:Boolean->
            trace(if(snooze)"手动稍后再响" else "手动停止")
            activeAction=null
            handler.removeCallbacksAndMessages(null)
            stopSelf()
            if(snooze){
                val retry=manualRetry(source,System.currentTimeMillis())
                val ok=retry!=null && enqueueRetry(retry)
                say(if(ok)"10 分钟后再次响铃" else "已停止，未能安排补响，请检查班次和闹钟权限")
            }
        }
        startForeground(5,alarmBanner(label,again,token,open))
        trace("已提交通知与全屏请求")
        traceEnvironment()
        if(lock?.isHeld==true)lock?.release()
        lock=getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"Banxu:alarm").apply{acquire(RING_DURATION_MS+5000L)}
        handler.removeCallbacksAndMessages(null)
        runCatching{display.schedule(handler,label){later->activeAction?.takeIf{it.first==token}?.second?.invoke(later)}}
            .onFailure{trace("兼容显示初始化异常 · "+it.javaClass.simpleName)}
        backup?.release();backup=null
        player?.release()
        player=MediaPlayer()
        runCatching {
            player!!.apply{
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                setDataSource(this@Sound,RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                isLooping=true
                setOnErrorListener{_,_,_->display.playback("默认铃声出错，已尝试备用音");fallback();true}
                setOnPreparedListener{mp->
                    runCatching{
                        mp.start()
                        display.playback("已启动播放")
                    }.onFailure{display.playback("播放失败，已尝试备用音");fallback()}
                }
                prepareAsync()
            }
        }.onFailure { android.util.Log.e("Banxu","无法播放系统闹钟音",it);display.playback("铃声读取失败，已尝试备用音");fallback() }
        handler.postDelayed({
            trace("响铃超时，自动停止")
            activeAction=null
            stopSelf()
            afterTimeout(source,again,System.currentTimeMillis())?.let{enqueueRetry(it)}
        },if(probe)PROBE_LENGTH else RING_DURATION_MS)
        return START_NOT_STICKY
    }
    override fun onDestroy(){
        trace("响铃服务结束")
        currentDisplay?.dispose()
        currentDisplay=null
        focusedTarget=null
        handler.removeCallbacksAndMessages(null);player?.release();backup?.release()
        if(lock?.isHeld==true)lock?.release()
        activeAction=null
        playing.value="";super.onDestroy()
    }
}
class Ringing:ComponentActivity(){
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent)
        if(playing.value.isEmpty())return
        trace("响铃页收到新的显示请求")
        if(Build.VERSION.SDK_INT>=27)setTurnScreenOn(true)
        if(window.decorView.hasWindowFocus())focusedTarget?.get()?.onFocus()
    }
    override fun onResume(){
        super.onResume()
        trace("响铃页进入前台")
        if(window.decorView.hasWindowFocus())focusedTarget?.get()?.onFocus()
    }
    override fun onPause(){
        trace("响铃页暂停")
        super.onPause()
    }
    override fun onDestroy(){
        trace("响铃页销毁")
        super.onDestroy()
    }
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus)focusedTarget?.get()?.onFocus() else focusedTarget?.get()?.lostFocus()
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        trace("响铃页创建")
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true)}
        else window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        setContent {
            val label by playing.collectAsState()
            LaunchedEffect(label){if(label.isEmpty())finish()}
            fun stop(){trace("响铃页手动停止");stopService(Intent(this@Ringing,Sound::class.java));finish()}
            BackHandler {stop()}
            DayTheme{
                if(label.isNotEmpty()){
                    val token=activeAction?.first
                    RingFace(label,::stop){
                        val current=activeAction
                        if(current!=null && current.first==token && playing.value==label){
                            current.second(true)
                            finish()
                        }
                    }
                }
            }
        }
    }
}
