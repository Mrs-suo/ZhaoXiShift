package cn.banxu

import android.app.*
import android.content.*
import android.os.*
import android.provider.*
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.gestures.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlin.math.*
import com.nlf.calendar.Solar
import com.nlf.calendar.util.HolidayUtil

internal data class DayCaption(val name:String,val special:Boolean)
internal val labelCache=object:android.util.LruCache<LocalDate,DayCaption>(420){
    override fun create(key:LocalDate):DayCaption {
        val s=Solar.fromYmd(key.year,key.monthValue,key.dayOfMonth)
        val l=s.lunar
        val h=HolidayUtil.getHoliday(key.year,key.monthValue,key.dayOfMonth)
        val special=s.festivals.firstOrNull()?:l.festivals.firstOrNull()?:l.jieQi.takeIf{it.isNotBlank()}
            ?:h?.let{if(it.isWork)"调休班" else "假"}
        return DayCaption((special?:if(l.day==1)l.monthInChinese+"月" else l.dayInChinese).take(3),special!=null)
    }
}

@Composable private fun LiveCountdown(plan:Plan){
    var now by remember{mutableStateOf(LocalDateTime.now())}
    val scope=rememberCoroutineScope()
    LifecycleResumeEffect(Unit){
        val ticker=scope.launch{
            while(isActive){
                now=LocalDateTime.now()
                delay(1000L-System.currentTimeMillis()%1000L)
            }
        }
        onPauseOrDispose{ticker.cancel()}
    }
    Text(plan.countdown(now),color=colors.primary,fontWeight=FontWeight.SemiBold,
        style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
}

@Composable private fun MonthStrip(p:Plan,day:LocalDate,today:LocalDate,small:Boolean,select:(LocalDate)->Unit){
    var offset by remember(small){mutableFloatStateOf(0f)}
    val state=rememberDraggableState{offset+=it}
    BoxWithConstraints(Modifier.fillMaxWidth().height(if(small)66.dp else 350.dp).clipToBounds()){
        val w=constraints.maxWidth.toFloat()
        fun page(i:Int)=if(small)day.plusWeeks(i.toLong()) else day.plusMonths(i.toLong())
        Box(Modifier.fillMaxSize().draggable(state,Orientation.Horizontal,onDragStopped={velocity->
            val step=when{
                abs(offset)<w*.19f && abs(velocity)<w*2f->0
                offset>0->-1
                else->1
            }
            val target=if(page(step).year in 1901..2099)step else 0
            try{
                state.drag(MutatePriority.Default){
                    animate(offset,-target*w,animationSpec=tween(175,easing=LinearOutSlowInEasing)){v,_->offset=v}
                    select(page(target))
                }
            }finally{offset=0f}
        })){
            for(i in -1..1){
                val date=page(i)
                val first=if(small)date.minusDays(((date.dayOfWeek.value-(if(p.monday)1 else 0))%7).toLong()) else date.gridStart(p.monday)
                val rows=if(small)1 else ((date.withDayOfMonth(date.lengthOfMonth()).toEpochDay()-first.toEpochDay())/7+1).toInt()
                key(first,small){
                    var labels by remember(first,rows){mutableStateOf(emptyList<DayCaption>())}
                    LaunchedEffect(first,rows){
                        labels=withContext(Dispatchers.Default){List(rows*7){requireNotNull(labelCache.get(first.plusDays(it.toLong())))}}
                    }
                    val dates=remember(first,rows){List(rows*7){first.plusDays(it.toLong())}}
                    val palette=colors
                    val chips=Shift.entries.map{it.chip}
                    val inks=Shift.entries.map{it.text}
                    val paint=remember{android.graphics.Paint(1).apply{textAlign=android.graphics.Paint.Align.CENTER}}
                    val medium=remember{android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)}
                    Canvas(Modifier.fillMaxSize().graphicsLayer{translationX=i*w+offset.coerceIn(-w,w)}){
                        val cw=size.width/7;val ch=size.height/rows
                        val canvas=drawContext.canvas.nativeCanvas
                        dates.forEachIndexed{index,d->
                            val sh=p.shift(d)
                            val x=(index%7+.5f)*cw;val y=(index/7+.5f)*ch
                            val active=d==date
                            val opacity=if(small||d.month==date.month)1f else .4f
                            fun text(value:String,sp:Int,dy:Float,color:Color){
                                paint.color=(if(active)Color.White else color).copy(alpha=opacity).toArgb()
                                paint.typeface=if(sp==10)null else medium
                                paint.textSize=min(sp.sp.toPx(),min(cw*.29f,ch*.21f)*sp/10)
                                canvas.drawText(value,x,y+dy*ch-(paint.ascent()+paint.descent())*.5f,paint)
                            }
                            if(active)drawRoundRect(sh.ink,Offset(x-cw*.48f,y-ch*.48f),Size(.96f*cw,.96f*ch),CornerRadius(12.dp.toPx()))
                            text(d.dayOfMonth.toString(),17,-.27f,if(d==today)palette.primary else palette.onSurface)
                            if(d in p.notes)drawCircle(if(active)Color.White else palette.primary,2.dp.toPx(),Offset(x+cw*.32f,y-ch*.37f))
                            val caption=labels.getOrNull(index)
                            text(caption?.name.orEmpty(),10,.004f,if(caption?.special==true)palette.tertiary else palette.onSurfaceVariant)
                            drawRoundRect(if(active)Color.White.copy(.18f) else chips[sh.ordinal].copy(alpha=opacity),Offset(x-cw*.45f,y+ch*.15f),Size(.9f*cw,.27f*ch),CornerRadius(6.dp.toPx()))
                            text(p.shift(d).title,11,.285f,inks[sh.ordinal])
                        }
                    }
                }
            }
            // A stationary hit grid keeps tapping independent of the moving layers.
            val start=if(small)day.minusDays(((day.dayOfWeek.value-(if(p.monday)1 else 0))%7).toLong()) else day.gridStart(p.monday)
            val count=if(small)7 else ((day.withDayOfMonth(day.lengthOfMonth()).toEpochDay()-start.toEpochDay())/7+1).toInt()*7
            val accessibility=LocalContext.current.getSystemService(android.view.accessibility.AccessibilityManager::class.java)
            if(accessibility.isTouchExplorationEnabled){
                Column(Modifier.fillMaxSize()){
                    repeat(count/7){r->Row(Modifier.weight(1f)){repeat(7){j->
                        val d=start.plusDays(7L*r+j)
                        Box(Modifier.weight(1f).fillMaxHeight().semantics{contentDescription=d.label()+p.shift(d).title;selected=d==day}
                            .clickable{select(d)})
                    }}}
                }
            }else Box(Modifier.fillMaxSize().pointerInput(start,count){
                detectTapGestures{pos->
                    val col=(pos.x*7/size.width).toInt().coerceIn(0,6)
                    val row=(pos.y*(count/7)/size.height).toInt().coerceIn(0,count/7-1)
                    val dest=start.plusDays(7L*row+col)
                    if(dest.year in 1901..2099)select(dest)
                }
            })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun CalendarPage(p:Plan,now:LocalDateTime,save:Save,cycle:()->Unit,alarms:()->Unit){
    val today=now.toLocalDate()
    var day by rememberSaveable(today){mutableStateOf(today)}
    var small by rememberSaveable{mutableStateOf(false)}
    var edit by remember{mutableStateOf(false)}
    var note by remember{mutableStateOf(false)}
    val s=p.shift(day)
    fun turn(n:Long){val dest=if(small)day.plusWeeks(n) else day.plusMonths(n); if(dest.year in 1901..2099)day=dest}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())){
        Banner(s,"${day.monthValue} 月","${day.year}    /    ${androidx.compose.ui.res.stringResource(R.string.app_name)}")
        Column(Modifier.offset(y=(-29).dp)){
            Surface(Modifier.padding(horizontal=10.dp).fillMaxWidth(),shape=curve,color=colors.surface){
                Column(Modifier.padding(horizontal=8.dp)){
                    Row(Modifier.padding(top=12.dp,bottom=6.dp)){
                        (if(p.monday)week else "日一二三四五六").forEach{Text(it.toString(),Modifier.weight(1f),textAlign=TextAlign.Center,fontSize=12.sp,color=if(it in "六日")colors.primary else colors.onSurfaceVariant)}
                    }
                    MonthStrip(p,day,today,small){day=it}
                    var dy by remember{mutableFloatStateOf(0f)}
                    Row(Modifier.fillMaxWidth().pointerInput(Unit){
                        detectVerticalDragGestures(onDragEnd={if(abs(dy)>18.dp.toPx())small=dy<0;dy=0f},onDragCancel={dy=0f}){_,a->dy+=a}
                    },verticalAlignment=Alignment.CenterVertically){
                        IconButton({turn(-1)}){Icon(Icons.Rounded.ChevronLeft,"上一页")}
                        Row(Modifier.weight(1f).clickable{small=!small}.padding(10.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                            Text(if(small)"展开月历" else "收起为周历",fontSize=12.sp,color=colors.onSurfaceVariant)
                            Icon(if(small)Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,null,Modifier.size(17.dp))
                        }
                        if(day!=today)TextButton({day=today}){Text("回今天")}
                        IconButton({turn(1)}){Icon(Icons.Rounded.ChevronRight,"下一页")}
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Panel{
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(day.label(),Modifier.weight(1f),fontWeight=FontWeight.Bold)
                    Text(if(day in p.overrides)"临时调班" else "本轮第 ${p.index(day)%p.cycleSize+1} 天",fontSize=13.sp,color=colors.onSurfaceVariant)
                }
                Row(Modifier.padding(vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(s.title,fontSize=23.sp,fontWeight=FontWeight.Bold,color=s.text)
                    Text(p.range(s),Modifier.weight(1f).padding(start=10.dp),fontSize=14.sp)
                    TextButton({edit=true}){Text("调班")}
                }
                if(day==today)LiveCountdown(p)
                HorizontalDivider(Modifier.padding(top=12.dp),color=colors.outlineVariant)
                Line("工作闹钟",Icons.Rounded.Alarm,p.events(day).joinToString("  "){it.bell.minute.hm()}.ifEmpty{if(s==Shift.REST)"休息日不响" else "暂无"}.take(23),alarms)
                Line(p.notes[day]?:"添加备注",Icons.Rounded.EditNote){note=true}
                Line("周期排班",Icons.Rounded.Autorenew,p.cycleTitle,cycle)
            }
        }
    }
    if(edit)ModalBottomSheet(onDismissRequest={edit=false},containerColor=colors.surface){
        Column(Modifier.padding(20.dp)){
            Text(day.label()+"  ·  仅修改当天",fontWeight=FontWeight.Bold,fontSize=19.sp)
            Shift.entries.forEach{v->Line(v.title,if(s==v)Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,p.range(v)){
                save(p.copy(overrides=if(v==p.base(day))p.overrides-day else p.overrides+(day to v)));edit=false
            }}
            TextButton({save(p.copy(overrides=p.overrides-day));edit=false}){Text("恢复周期班次 · "+p.base(day).title)}
        }
    }
    if(note){
        var value by remember{mutableStateOf(p.notes[day]?:"")}
        AlertDialog(onDismissRequest={note=false},title={Text(day.label())},text={
            OutlinedTextField(value,{value=it.take(500)},placeholder={Text("写点今天的事…")},minLines=3)
        },confirmButton={TextButton({save(p.copy(notes=if(value.isBlank())p.notes-day else p.notes+(day to value.trim())));note=false}){Text("保存")}},
            dismissButton={TextButton({note=false}){Text("取消")}})
    }
}
