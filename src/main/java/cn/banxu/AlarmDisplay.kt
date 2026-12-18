package cn.banxu

import android.app.*
import android.content.*
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

internal fun Context.ensureBellChannel(){
    if(notices.getNotificationChannel("bell")!=null)return
    notices.createNotificationChannel(NotificationChannel("bell","上班闹钟",NotificationManager.IMPORTANCE_HIGH).apply{
        setSound(null,null) // Sound owns playback and stops it together with the alarm.
        lockscreenVisibility=Notification.VISIBILITY_PUBLIC
    })
}

internal fun Context.ringIntent()=Intent(this,Ringing::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

internal enum class Presentation { SYSTEM, CARD, LOCK_SCREEN }
internal fun presentation(phone:Phone,overlay:Boolean,full:Boolean,locked:Boolean,shown:Boolean,high:Boolean):Presentation=when{
    phone!=Phone.OPPO || !overlay || shown || !high->Presentation.SYSTEM
    !locked->Presentation.CARD
    full->Presentation.LOCK_SCREEN
    else->Presentation.SYSTEM
}

// One attempt per stable screen state. Never reuse a pending lock-screen launch after unlock.
internal class DisplayGate(locked:Boolean){
    private var last=locked
    private var due=if(locked)1200L else 4500L
    private var attempted=false
    fun ready(elapsed:Long,locked:Boolean):Boolean{
        if(last!=locked){
            last=locked
            attempted=false
            due=elapsed+if(locked)1200L else 750L
        }
        if(attempted || elapsed<due)return false
        attempted=true
        return true
    }
}

// Owned by Sound on the main thread. Never infer a visible activity from startActivity returning.
internal class AlarmDisplay(private val c:Context,private val probe:Boolean){
    private val power=c.getSystemService(PowerManager::class.java)
    private val keyguard=c.getSystemService(KeyguardManager::class.java)
    private fun locked()=!power.isInteractive || keyguard.isKeyguardLocked
    private val startedLocked=locked()
    private var focused=false
    private var disposed=false
    private var hasFocus=false
    private var card:View?=null
    private var audio="等待播放"
    private var visual=if(startedLocked)"未检测到响铃页，请检查全屏提醒和锁屏通知" else "请确认是否看到横幅"
    private val stamp=System.currentTimeMillis().localStamp()
    private fun report(){
        if(probe)c.probeReport(0,"$stamp · $audio\n$visual")
    }
    fun playback(message:String){
        if(disposed)return
        c.trace(message)
        audio=message
        report()
    }
    fun dispose(){disposed=true;close()}
    fun lostFocus(){
        if(hasFocus)c.trace("响铃页失去焦点")
        hasFocus=false
    }
    fun onFocus(){
        hasFocus=true
        if(disposed || focused || !power.isInteractive)return
        c.trace("屏幕可交互 · 响铃页获得焦点")
        focused=true
        close()
        visual="屏幕已亮，响铃页已获得焦点"
        report()
    }
    fun schedule(handler:Handler,label:String,action:(Boolean)->Unit){
        val gate=DisplayGate(startedLocked)
        val start=SystemClock.elapsedRealtime()
        val phone=devicePhone
        var lastScreen=""
        fun monitor(){
            if(disposed)return
            runCatching{
                val screen=c.screenInfo()
                if(lastScreen!=screen){
                    c.trace("屏幕 · "+screen)
                    lastScreen=screen
                }
                if(hasFocus && !focused)onFocus()
                val nowLocked=locked()
                if(nowLocked && card!=null)close()
                if(phone!=Phone.OPPO || focused || !gate.ready(SystemClock.elapsedRealtime()-start,nowLocked))return@runCatching
                val high=c.visibleAlarm && (c.notices.getNotificationChannel("bell")?.importance?:0)>=NotificationManager.IMPORTANCE_HIGH
                val overlay=Settings.canDrawOverlays(c)
                val full=Build.VERSION.SDK_INT<34 || c.notices.canUseFullScreenIntent()
                when(presentation(phone,overlay,full,nowLocked,focused,high)){
                    Presentation.LOCK_SCREEN->{
                        c.trace("锁屏 · 再次请求响铃页")
                        c.startActivity(c.ringIntent())
                    }
                    Presentation.CARD->showCard(label,action)
                    Presentation.SYSTEM->c.trace(when{
                        !high->"仅系统提醒 · 请检查通知优先级"
                        nowLocked && !full->"仅系统提醒 · 全屏权限未开启"
                        else->"仅系统提醒 · 未授权兼容悬浮窗"
                    })
                }
            }.onFailure{
                c.trace("兼容显示异常 · "+it.javaClass.simpleName)
                android.util.Log.w("Banxu","兼容显示不可用",it)
            }
            handler.postDelayed({monitor()},400L)
        }
        monitor()
    }
    private fun showCard(label:String,action:(Boolean)->Unit){
        val ctx=if(Build.VERSION.SDK_INT>=30){
            val screen=requireNotNull(c.getSystemService(android.hardware.display.DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY))
            c.createDisplayContext(screen).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null)
        }else c
        val palette=banxuScheme(c.widgetNight())
        fun dp(n:Int)=(ctx.resources.displayMetrics.density*n+.5f).toInt()
        fun pill(fill:Color)=GradientDrawable().apply{cornerRadius=dp(22).toFloat();setColor(fill.toArgb())}
        val root=LinearLayout(ctx).apply{
            orientation=LinearLayout.VERTICAL
            background=pill(palette.surface)
            elevation=dp(6).toFloat()
            setPadding(dp(16),dp(14),dp(16),dp(14))
            addView(TextView(ctx).apply{
                text=c.getString(R.string.alarm_card_title,c.getString(R.string.app_name),label)
                textSize=18f
                setTextColor(palette.onSurface.toArgb())
                gravity=Gravity.CENTER
            })
        }
        val buttons=LinearLayout(ctx).apply{setPadding(0,dp(12),0,0)}
        fun button(title:String,later:Boolean){
            buttons.addView(Button(ctx).apply{
                text=title
                background=pill(if(later)palette.secondaryContainer else palette.primary)
                setTextColor((if(later)palette.onSecondaryContainer else palette.onPrimary).toArgb())
                minHeight=dp(48)
                setOnClickListener{if(card===root)action(later)}
            },LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),0,dp(4),0)})
        }
        if(!probe)button("稍后再响",true)
        button("停止",false)
        root.addView(buttons)
        val params=WindowManager.LayoutParams(minOf(dp(390),ctx.resources.displayMetrics.widthPixels-dp(24)),
            WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT).apply{
            gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y=dp(12)
        }
        ctx.getSystemService(WindowManager::class.java).addView(root,params)
        card=root
        c.trace("已添加悬浮窗 · 请目视确认")
        visual="已请求兼容悬浮窗，请确认是否看到操作卡"
        report()
    }
    fun close(){
        val view=card?:return
        card=null
        c.trace("收起悬浮窗")
        runCatching{view.context.getSystemService(WindowManager::class.java).removeViewImmediate(view)}
    }
}
