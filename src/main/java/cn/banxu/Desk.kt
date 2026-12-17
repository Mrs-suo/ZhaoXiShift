package cn.banxu

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.*
import android.content.*
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import java.time.*

private const val SWITCH="cn.banxu.WIDGET_PERIOD"
private fun key(id:Int)="widget_period_$id"

class MonthDesk:Desk()
class BiweekDesk:Desk()
private val providers=mapOf(
    Desk::class.java to WidgetPeriod.WEEK,
    MonthDesk::class.java to WidgetPeriod.MONTH,
    BiweekDesk::class.java to WidgetPeriod.TWO_WEEKS
)

open class Desk:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray)=refreshWidgets(c,c.readPlan())
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,b:Bundle)=refreshWidgets(c,c.readPlan())

    override fun onDeleted(c:Context,ids:IntArray){
        val edit=c.store.edit()
        for(id in ids) edit.remove(key(id))
        edit.apply()
    }

    override fun onReceive(c:Context,i:Intent){
        if(i.action!=SWITCH){super.onReceive(c,i);return}
        val id=i.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1)
        val manager=AppWidgetManager.getInstance(c)
        if(manager.getAppWidgetInfo(id)?.provider!=ComponentName(c,javaClass))return
        val step=i.getIntExtra("step",1)
        val mode=c.period(id,providers.getValue(javaClass)).next(step)
        c.store.edit().putString(key(id),mode.name).apply()
        refreshWidgets(c,c.readPlan())
    }
}

private fun Context.period(id:Int,default:WidgetPeriod)=
    WidgetPeriod.entries.find{it.name==store.getString(key(id),null)}?:default

internal fun Context.widgetNight():Boolean {
    if(!store.getBoolean(SUN_PREF,true))
        return resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK==Configuration.UI_MODE_NIGHT_YES
    val bj=LocalDateTime.now(beijingZone)
    return beijingSun(bj.toLocalDate()).darkAt(bj.toLocalTime())
}

fun refreshWidgets(c:Context,p:Plan){
    val manager=AppWidgetManager.getInstance(c)
    val now=LocalDateTime.now()
    val dark=c.widgetNight()
    var any=false
    for((provider,default) in providers){
        for(id in manager.getAppWidgetIds(ComponentName(c,provider))){
            any=true
            val opts=manager.getAppWidgetOptions(id)
            val landscape=c.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
            val width=opts.getInt(if(landscape)AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val height=opts.getInt(if(landscape)AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            val period=c.period(id,default)
            val views=c.widgetViews(p,period,now,width.takeIf{it>0}?:300,height.takeIf{it>0}?:180,dark)
            views.setOnClickPendingIntent(R.id.box,c.home())
            fun direction(view:Int,step:Int){
                val intent=Intent(c,provider).setAction(SWITCH)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("step",step)
                views.setOnClickPendingIntent(view,PendingIntent.getBroadcast(c,id*2+if(step>0)1 else 0,
                    intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            }
            direction(R.id.previous,-1)
            direction(R.id.mode,1)
            direction(R.id.next,1)
            manager.updateAppWidget(id,views)
        }
    }
    val alarm=PendingIntent.getBroadcast(c,4,Intent(c,Wake::class.java)
        .setAction("cn.banxu.REFRESH"),PendingIntent.FLAG_IMMUTABLE)
    if(!any || p.anchor==null){c.clock.cancel(alarm);return}
    val midnight=now.toLocalDate().plusDays(1).atStartOfDay()
    val boundary=minOf(p.boundary(now)?.second?:midnight,midnight)
    var at=boundary.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    if(c.store.getBoolean(SUN_PREF,true)){
        val day=LocalDate.now(beijingZone)
        val sun=beijingSun(day)
        for(minute in listOf(sun.rise,sun.set)){
            val change=day.atStartOfDay(beijingZone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
            if(change>System.currentTimeMillis())at=minOf(at,change)
        }
    }
    if(c.exact)try{c.clock.setExact(AlarmManager.RTC,at,alarm);return}catch(_:SecurityException){}
    c.clock.set(AlarmManager.RTC,at,alarm)
}

internal fun Context.widgetViews(p:Plan,period:WidgetPeriod,now:LocalDateTime,w:Int,h:Int,dark:Boolean):RemoteViews{
    val today=now.toLocalDate()
    val compact=w<238
    val palette=WidgetPalette(dark)
    val r=RemoteViews(packageName,R.layout.widget)
    fun show(id:Int,visible:Boolean)=r.setViewVisibility(id,if(visible)View.VISIBLE else View.GONE)
    fun text(id:Int,value:String,size:Int,color:Int){
        r.setTextViewText(id,value)
        r.setTextViewTextSize(id,TypedValue.COMPLEX_UNIT_DIP,size.toFloat())
        r.setTextColor(id,color)
    }
    r.setInt(R.id.box,"setBackgroundResource",if(dark)R.drawable.panel_dark else R.drawable.panel)
    text(R.id.info,"${today.monthValue}月",if(compact)16 else 23,palette.ink)
    text(R.id.year,today.year.toString(),14,palette.muted)
    show(R.id.year,!compact)
    show(R.id.sun,w>=177)
    show(R.id.previous,!compact)
    show(R.id.next,!compact)
    text(R.id.previous,"←",15,palette.accent)
    text(R.id.next,"→",15,palette.accent)
    text(R.id.mode,period.title+if(compact && w>=148)" ⇄" else "",if(compact)11 else 13,palette.accent)
    r.setContentDescription(R.id.mode,period.title+"，切换到"+period.next(1).title)
    r.setContentDescription(R.id.previous,"切换到"+period.next(-1).title)
    r.setContentDescription(R.id.next,"切换到"+period.next(1).title)
    val ready=p.anchor!=null
    val footer=ready && (h>=145 || period==WidgetPeriod.WEEK)
    show(R.id.footer,footer)
    show(R.id.line,footer)
    show(R.id.month,ready)
    show(R.id.empty,!ready)
    if(!ready){
        text(R.id.empty,"轻点设置排班",13,palette.accent)
        return r
    }
    val shift=p.shift(today)
    val days=period.days(today,p.monday)
    val grid=WidgetGrid(palette,p,period,today,days)
    r.setImageViewBitmap(R.id.month,grid.draw((w-16).coerceIn(88,650),
        (h-50-if(footer)27 else 0).coerceIn(38,600),resources.displayMetrics.density))
    r.setContentDescription(R.id.month,days.joinToString("，"){it.label()+p.shift(it).title})
    show(R.id.today_shift,w>=150)
    show(R.id.symbol,!compact)
    text(R.id.symbol,if(shift==Shift.REST)"☾" else "☀",17,palette.shiftInk(shift))
    show(R.id.watch,!compact)
    r.setImageViewResource(R.id.watch,if(dark)R.drawable.widget_watch_dark else R.drawable.widget_watch)
    text(R.id.today_shift,(if(compact)"" else "今日")+shift.title,if(compact)11 else 13,palette.ink)
    val countdown=p.boundary(now)
    show(R.id.timer,countdown!=null)
    if(countdown==null){
        show(R.id.watch,false)
        show(R.id.today_shift,true)
        text(R.id.today_shift,"暂无上班安排",12,palette.muted)
        return r
    }
    val (label,target)=countdown
    val remaining=Duration.between(now,target).toMillis()
    r.setTextColor(R.id.timer,palette.ink)
    r.setTextViewTextSize(R.id.timer,TypedValue.COMPLEX_UNIT_DIP,if(compact)11f else 13f)
    r.setChronometerCountDown(R.id.timer,true)
    r.setChronometer(R.id.timer,SystemClock.elapsedRealtime()+remaining,
        label+"  %s",true)
    return r
}
