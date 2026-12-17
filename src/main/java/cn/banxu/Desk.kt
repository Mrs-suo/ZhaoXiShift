package cn.banxu

import android.appwidget.*
import android.content.*
import android.graphics.*
import android.os.*
import android.view.View
import android.widget.RemoteViews
import java.time.*

class Desk:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray)=refreshWidgets(c,c.readPlan())
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,b:Bundle)=refreshWidgets(c,c.readPlan())
}
fun LocalDate.gridStart(monday:Boolean)=withDayOfMonth(1).let{it.minusDays(((it.dayOfWeek.value-(if(monday)1 else 0))%7).toLong())}
fun refreshWidgets(c:Context,p:Plan){
    val m=AppWidgetManager.getInstance(c)
    for(id in m.getAppWidgetIds(ComponentName(c,Desk::class.java))){
        val r=RemoteViews(c.packageName,R.layout.widget)
        r.setOnClickPendingIntent(R.id.box,c.home())
        if(p.anchor!=null){
            val opts=m.getAppWidgetOptions(id)
            val wide=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)>=210
            val big=wide && opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)>230
            val now=LocalDateTime.now()
            val d=now.toLocalDate()
            val s=p.shift(d)
            r.setTextViewText(R.id.info,"今日  "+s.title+"\n"+p.range(s)+if(wide)"\n明日  "+p.shift(d.plusDays(1)).title else "")
            val (label,target)=p.boundary(now)
            val remaining=Duration.between(now,target).toMillis()
            val alarm=android.app.PendingIntent.getBroadcast(c,4,Intent(c,Wake::class.java).setAction("cn.banxu.REFRESH"),android.app.PendingIntent.FLAG_IMMUTABLE)
            val at=minOf(target,d.plusDays(1).atStartOfDay()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if(c.exact)runCatching{c.clock.setExact(android.app.AlarmManager.RTC,at,alarm)}
            else c.clock.set(android.app.AlarmManager.RTC,at,alarm)
            r.setChronometerCountDown(R.id.timer,true)
            r.setChronometer(R.id.timer,SystemClock.elapsedRealtime()+remaining,label+" %s",true)
            r.setViewVisibility(R.id.month,if(big)View.VISIBLE else View.GONE)
            if(big){
                val bitmap=Bitmap.createBitmap(560,348,Bitmap.Config.ARGB_8888)
                val canvas=Canvas(bitmap)
                val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=24f;textAlign=Paint.Align.CENTER}
                repeat(d.lengthOfMonth()){
                    val day=d.withDayOfMonth(it+1)
                    val pos=(day.toEpochDay()-d.gridStart(p.monday).toEpochDay()).toInt()
                    paint.color=if(day==d) Color.YELLOW else Color.WHITE
                    canvas.drawText("${it+1}"+when(p.shift(day)){Shift.REST->"休";Shift.FULL->"全";Shift.AM->"上";Shift.PM->"下"},pos%7*80+40f,pos/7*56+42f,paint)
                }
                r.setImageViewBitmap(R.id.month,bitmap)
            }
        }
        m.updateAppWidget(id,r)
    }
}
