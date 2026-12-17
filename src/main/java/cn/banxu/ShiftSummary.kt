package cn.banxu

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import java.time.*

@Composable internal fun ShiftSummary(plan:Plan,day:LocalDate,today:LocalDate,edit:()->Unit){
    val live=day==today
    var now by remember(day){mutableStateOf(LocalDateTime.now())}
    val scope=rememberCoroutineScope()
    LifecycleResumeEffect(live,day){
        val ticker=if(live)scope.launch{
            while(isActive){
                now=LocalDateTime.now()
                delay(1000L-System.currentTimeMillis()%1000L)
            }
        }else null
        onPauseOrDispose{ticker?.cancel()}
    }
    val shift=plan.shift(day)
    val accent=shift.text
    val window=remember(plan,day){plan.shiftWindow(day)}
    val boundary=if(live)plan.boundary(now) else null
    val icon=when(shift){
        Shift.AM->Icons.Rounded.WbTwilight
        Shift.PM->Icons.Rounded.WbSunny
        Shift.FULL->Icons.Rounded.Schedule
        Shift.REST->Icons.Rounded.NightsStay
    }
    val subtitle=when{
        day in plan.overrides->"临时调班"
        else->"本轮第 ${plan.index(day)%plan.cycleSize+1} 天"
    }
    val background=Brush.linearGradient(listOf(lerp(colors.surface,shift.chip,.75f),colors.surface))
    Surface(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=5.dp),shape=curve,color=colors.surface){
        BoxWithConstraints(Modifier.background(background).padding(horizontal=16.dp)){
            val compact=maxWidth.value/LocalDensity.current.fontScale<296f
            Column(Modifier.fillMaxWidth().padding(bottom=13.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(day.label(),fontSize=14.sp,fontWeight=FontWeight.SemiBold,color=colors.onSurface)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.height(44.dp).clickable(onClick=edit),contentAlignment=Alignment.Center){
                        Row(Modifier.background(accent.copy(.10f),CircleShape).padding(horizontal=11.dp,vertical=5.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Icon(Icons.Rounded.SwapHoriz,null,Modifier.size(16.dp),tint=accent)
                            Text("调班",Modifier.padding(start=4.dp),color=accent,fontSize=13.sp,fontWeight=FontWeight.Medium)
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    if(!compact){
                        Box(Modifier.size(44.dp).background(accent.copy(.12f),CircleShape),contentAlignment=Alignment.Center){
                            Icon(icon,null,Modifier.size(26.dp),tint=accent)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)){
                        Text(shift.title,color=accent,fontSize=if(compact)21.sp else 24.sp,
                            fontWeight=FontWeight.Bold,lineHeight=28.sp)
                        Text(subtitle,fontSize=12.sp,color=colors.onSurfaceVariant)
                    }
                    Column(horizontalAlignment=Alignment.End){
                        if(boundary!=null){
                            Text(boundary.first,color=colors.onSurfaceVariant,fontSize=12.sp)
                            Text(remainingTime(now,boundary.second),color=colors.onSurface,
                                fontSize=if(compact)22.sp else 26.sp,fontWeight=FontWeight.SemiBold,
                                lineHeight=30.sp,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"))
                        }else{
                            Text(if(live)"暂无上班安排" else plan.range(shift),color=accent,
                                fontWeight=FontWeight.Medium,fontSize=if(compact)13.sp else 16.sp)
                        }
                    }
                }
                if(live && window!=null){
                    val (start,end)=window
                    val progress=(Duration.between(start,now).seconds.toFloat()/Duration.between(start,end).seconds).coerceIn(0f,1f)
                    val startText=start.toLocalTime().toString()
                    val endText=when{
                        end.toLocalDate()==day->end.toLocalTime().toString()
                        end.toLocalTime()==LocalTime.MIDNIGHT->"24:00"
                        else->"次日 "+end.toLocalTime()
                    }
                    Row(Modifier.padding(top=9.dp),verticalAlignment=Alignment.CenterVertically){
                        Text(startText,fontSize=12.sp,color=colors.onSurfaceVariant)
                        Canvas(Modifier.weight(1f).padding(horizontal=12.dp).height(14.dp)){
                            val r=4.dp.toPx()
                            val a=Offset(r,center.y)
                            val b=Offset(size.width-r,center.y)
                            val mark=a+(b-a)*progress
                            drawLine(accent.copy(.17f),a,b,4.dp.toPx(),StrokeCap.Round)
                            drawLine(accent,a,mark,4.dp.toPx(),StrokeCap.Round)
                            drawCircle(accent,r,mark)
                        }
                        Text(endText,fontSize=12.sp,color=colors.onSurfaceVariant)
                    }
                }else if(live && boundary!=null){
                    val at=boundary.second
                    val date=at.toLocalDate()
                    val relative=when(date){
                        today->"今天"
                        today.plusDays(1)->"明天"
                        else->"${date.monthValue}月${date.dayOfMonth}日"
                    }
                    Text(if(date==today)"今天 ${at.toLocalTime()} 交接" else
                        "下一班   $relative  ${at.toLocalTime()}  ·  ${plan.shift(date).title}",
                        Modifier.padding(top=9.dp),fontSize=13.sp,color=colors.onSurfaceVariant)
                }
            }
        }
    }
}
