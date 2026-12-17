package cn.banxu

import android.graphics.*
import androidx.compose.ui.graphics.toArgb
import java.time.LocalDate
import kotlin.math.*

internal class WidgetPalette(val dark:Boolean){
    val ink=if(dark)0xfff1fff9.toInt() else 0xff12231f.toInt()
    val accent=if(dark)0xffb1f5d6.toInt() else 0xff075c47.toInt()
    val muted=if(dark)0xffabc8bd.toInt() else 0xff637972.toInt()
    val highlight=if(dark)0xff087755.toInt() else 0xff007850.toInt()
    fun shiftInk(s:Shift)=if(dark)s.tint.toArgb() else s.ink.toArgb()
    fun badge(s:Shift)=if(dark)Color.argb(49,Color.red(s.tint.toArgb()),Color.green(s.tint.toArgb()),Color.blue(s.tint.toArgb()))
        else s.tint.toArgb()
}

internal class WidgetGrid(private val colors:WidgetPalette,private val plan:Plan,
    private val mode:WidgetPeriod,private val today:LocalDate,private val days:List<LocalDate>){
    fun draw(width:Int,height:Int,density:Float):Bitmap{
        // Bound the bitmap payload even when the launcher stretches a widget across a tablet.
        val scale=minOf(density,3.5f,sqrt(780000f/(width*height)))
        val bitmap=Bitmap.createBitmap((width*scale).roundToInt(),(height*scale).roundToInt(),Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        canvas.scale(scale,scale)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply{textAlign=Paint.Align.CENTER}
        val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        val bold=Typeface.create("sans-serif",Typeface.BOLD)
        val cell=width/7f
        val rows=days.size/7
        val head=minOf(27f,cell*.62f,height/(rows*2.8f+1f))
        val row=(height-head)/rows
        val dots=row<27f
        val detailed=row>=36f && cell>=19f
        val num=minOf(if(mode==WidgetPeriod.MONTH)18f else 23f,cell*.63f,row*when{dots->.62f;detailed->.34f;else->.40f})
        val tag=minOf(12f,cell*.43f,row*(if(detailed).215f else .275f))
        val badgeHeight=tag*1.43f
        fun text(value:String,x:Float,y:Float,size:Float,color:Int,weight:Typeface=medium,alpha:Int=255){
            paint.color=color
            paint.alpha=alpha
            paint.typeface=weight
            paint.textSize=size
            canvas.drawText(value,x,y-(paint.ascent()+paint.descent())/2f,paint)
        }
        fun pill(x:Float,y:Float,w:Float,h:Float,r:Float,color:Int){
            paint.color=color
            canvas.drawRoundRect(x-w/2,y-h/2,x+w/2,y+h/2,r,r,paint)
        }
        for(i in 0..6){
            val day=days[i].dayOfWeek.value
            text(week[day-1].toString(),cell*(i+.5f),head/2,minOf(13f,head*.72f,cell*.54f),
                if(day>=6)colors.accent else colors.muted)
        }
        days.forEachIndexed{i,d->
            val s=plan.shift(d)
            val x=cell*(i%7+.5f)
            val y=head+row*(i/7+.5f)
            val selected=d==today
            val dim=mode==WidgetPeriod.MONTH && d.month!=today.month
            val sub=if(detailed)minOf(11f,row*.205f,cell*.45f) else 0f
            val spacing=sub*1.20f
            val content=if(dots)row*.9f else num*1.25f+badgeHeight+spacing
            if(selected)pill(x,y,cell*.89f,min(row*.97f,content+9),min(10f,cell*.25f),colors.highlight)
            val fg=when{selected->Color.WHITE;dim->colors.muted;else->colors.ink}
            text(d.dayOfMonth.toString(),x,y-if(dots)row*.13f else (badgeHeight+spacing)*.53f,
                num,fg,bold,if(dim)155 else 255)
            val color=if(selected)Color.WHITE else colors.shiftInk(s)
            if(dots){
                paint.color=color
                canvas.drawCircle(x,y+row*.31f,min(2.1f,row*.11f),paint)
            }else{
                val label=when(s){Shift.AM->"上午";Shift.PM->"下午";Shift.FULL->"全天";Shift.REST->"休"}
                if(detailed){
                    val caption=requireNotNull(labelCache.get(d))
                    val labelColor=when{
                        selected->Color.WHITE
                        caption.special->if(colors.dark)0xffffbb89.toInt() else 0xffb4471c.toInt()
                        else->colors.muted
                    }
                    text(caption.name,x,y+(num*1.2f-badgeHeight)*.5f,min(sub,cell*.95f/caption.name.length),
                        labelColor,medium,if(dim)154 else 255)
                }
                val badgeY=y+num*.61f+spacing*.5f
                if(!selected)pill(x,badgeY,min(cell*.88f,tag*3.12f),badgeHeight,badgeHeight*.43f,colors.badge(s))
                text(if(cell<32f)label.take(1) else label,x,badgeY,tag,color)
            }
        }
        return bitmap
    }
}
