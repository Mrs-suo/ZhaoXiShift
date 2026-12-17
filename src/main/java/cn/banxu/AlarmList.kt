package cn.banxu

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.*

private fun Bell.matches(key:String)=key.endsWith("/$shift/$minute")
private fun LocalDate.whenText(today:LocalDate)=
    "${monthValue}月${dayOfMonth}日"+when(this){today->"（今天）";today.plusDays(1)->"（明天）";else->"（周${week[dayOfWeek.value-1]}）"}

@Composable fun Clocks(p:Plan,now:LocalDateTime,save:Save,scheduled:Boolean,access:AlarmAccess,guide:()->Unit){
    val c=LocalContext.current
    val today=now.toLocalDate()
    val next=remember(p,now){p.next(now)}
    val waiting by retries.collectAsState()
    val firstRetry=waiting.firstOrNull()?.takeIf{next==null || it.time<next.time}
    var group by rememberSaveable{mutableStateOf<Shift?>(null)}
    var editing by rememberSaveable{mutableStateOf<Int?>(null)}
    val draftTime=rememberSaveable{mutableIntStateOf(-1)}
    var quick by remember{mutableStateOf<Bell?>(null)}
    var disabling by remember{mutableStateOf<Bell?>(null)}
    var deleting by remember{mutableStateOf<Bell?>(null)}
    var revealed by remember{mutableStateOf<Bell?>(null)}
    fun edit(s:Shift,b:Bell?=null){draftTime.intValue=-1;group=s;editing=b?.minute}
    fun toggle(b:Bell,on:Boolean){
        save(p.copy(bells=p.bells.map{if(it==b)it.copy(enabled=on) else it},skips=p.skips.filterNot(b::matches).toSet()))
    }
    val scroll=rememberLazyListState()
    LaunchedEffect(scroll.isScrollInProgress){if(scroll.isScrollInProgress)revealed=null}
    LazyColumn(Modifier.fillMaxSize(),state=scroll,contentPadding=PaddingValues(bottom=30.dp)){
        item{
            val accent=firstRetry?.shift?:next?.bell?.shift?:p.shift(today)
            Box(Modifier.fillMaxWidth()){
                Landscape(accent,Modifier.matchParentSize())
                Column(Modifier.statusBarsPadding().padding(start=23.dp,top=16.dp,end=20.dp,bottom=52.dp)){
                    val white=androidx.compose.ui.graphics.Color.White
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Text("${c.getString(R.string.app_name)}    /    闹钟",Modifier.weight(1f),color=white,fontWeight=FontWeight.SemiBold,letterSpacing=1.sp)
                        if(p.groups.isNotEmpty())IconButton({edit(p.groups.firstOrNull{it==p.shift(today)}?:p.groups.first())},Modifier.background(accent.ink.copy(.78f),CircleShape)){
                            Icon(Icons.Rounded.Add,"添加闹钟",Modifier.size(29.dp),tint=white)
                        }
                    }
                    Text(when{
                        firstRetry!=null->firstRetry.time.toLocalTime().toString().take(5)+" 再次响铃"
                        next==null->"暂无开启的闹钟"
                        !scheduled->"闹钟尚未安排"
                        else->until(next,now)
                    },color=white,fontSize=27.sp,fontWeight=FontWeight.Bold)
                    Text(if(firstRetry!=null)firstRetry.shift.title+"  ·  仅补响一次" else next?.let{it.date.whenText(today)+"  ·  "+it.bell.shift.title+"  "+it.bell.minute.hm()}?:if(p.groups.isEmpty())"当前周期全为休息，不安排闹钟" else "选择下方班次添加闹钟",
                        Modifier.padding(top=5.dp),fontSize=14.sp,color=white)
                }
            }
            Column(Modifier.padding(horizontal=18.dp)){
            waiting.forEach{item->
                Line(item.time.toLocalTime().toString().take(8)+"  "+item.shift.title,Icons.Rounded.Alarm,"取消补响"){c.cancelRetry(item)}
            }
            Line("闹钟运行状态",Icons.Rounded.Alarm,access.summary,guide)
            }
        }
        for(s in p.groups){
            val list=p.bells.filter{it.shift==s}.sortedBy{it.minute}
            item(s.name){
                Column(Modifier.padding(horizontal=14.dp)){
                Row(Modifier.fillMaxWidth().padding(start=6.dp,top=5.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(when(s){Shift.AM->Icons.Rounded.WbTwilight;Shift.PM->Icons.Rounded.WbSunny;else->Icons.Rounded.Schedule},null,Modifier.size(20.dp),tint=s.text)
                    Text(s.title,Modifier.weight(1f).padding(start=8.dp),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                    IconButton({edit(s)},Modifier.size(42.dp)){Icon(Icons.Rounded.Add,"添加"+s.title+"闹钟",tint=colors.primary)}
                }
                if(list.isEmpty())Surface(onClick={edit(s)},shape=curve,color=colors.surface,modifier=Modifier.fillMaxWidth()){
                    Row(Modifier.padding(17.dp),verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Rounded.AlarmAdd,null,Modifier.size(22.dp),tint=s.text)
                        Text("添加"+s.title+"闹钟",Modifier.weight(1f).padding(start=10.dp),color=colors.onSurfaceVariant,fontSize=15.sp)
                        Icon(Icons.Rounded.ChevronRight,null,tint=colors.onSurfaceVariant)
                    }
                }
                }
            }
            items(list,key={s.name+it.minute}){b->
                val skip=p.skips.firstOrNull{b.matches(it) && it.substringBefore('/')>=today.toString()}
                val event=remember(p,b,now){p.copy(bells=listOf(b)).next(now)}
                val desc=when{
                    skip!=null->"跳过 "+LocalDate.parse(skip.substringBefore('/')).whenText(today)+" · 点此恢复"
                    !b.enabled->"已关闭"
                    event!=null->event.date.whenText(today)
                    else->"跟随排班"
                }
                SwipeBell(b,desc,skip!=null,revealed==b,{revealed=if(it)b else null},
                    {if(revealed!=null)revealed=null else quick=b},
                    {if(skip!=null)save(p.copy(skips=p.skips-skip)) else if(b.enabled)disabling=b else toggle(b,true)},
                    {deleting=b},{if(skip!=null)save(p.copy(skips=p.skips-skip)) else quick=b})
            }
        }
        item{Text("休息日不响 · 30 秒未关闭，10 分钟后再响一次",Modifier.fillMaxWidth().padding(top=22.dp),textAlign=TextAlign.Center,fontSize=13.sp,color=colors.onSurfaceVariant)}
    }
    group?.takeIf{it in p.groups}?.let{s->AlarmEditor(p,s,p.bells.find{it.shift==s && it.minute==editing},now,{group=null},draftTime.intValue.takeIf{it>=0}){save(p.withBell(p.bells.find{it.shift==s && it.minute==editing},it));group=null}}
    quick?.let{b->QuickTime(p,b,now,{quick=null},{minute->editing=b.minute;group=b.shift;quick=null;draftTime.intValue=minute},{v->save(p.withBell(b,b.copy(minute=v)));quick=null})}
    disabling?.let{b->
        val event=p.copy(bells=listOf(b)).next(now)
        FloatingSheet({disabling=null}){
            BellHeading(b,"关闭闹钟")
            if(event!=null)TextButton({save(p.copy(skips=p.skips+event.key));disabling=null},Modifier.fillMaxWidth().heightIn(min=58.dp)){
                Text("仅在"+event.date.whenText(today)+"关闭一次",color=colors.onSurface,fontSize=17.sp)
            }
            TextButton({toggle(b,false);disabling=null},Modifier.fillMaxWidth().heightIn(min=58.dp)){
                Text("关闭这个重复闹钟",color=colors.onSurface,fontSize=17.sp)
            }
            FilledTonalButton({disabling=null},Modifier.fillMaxWidth().padding(top=12.dp).height(52.dp),shape=RoundedCornerShape(18.dp)){Text("取消",fontSize=17.sp)}
        }
    }
    deleting?.let{b->
        val cancel={deleting=null;revealed=null}
        FloatingSheet(cancel){
            BellHeading(b,"删除闹钟")
            Text("删除后，这个时间将不再响铃。",Modifier.padding(vertical=16.dp),color=colors.onSurfaceVariant)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                FilledTonalButton(cancel,Modifier.weight(1f).height(52.dp)){Text("取消")}
                Button({
                    save(p.copy(bells=p.bells-b,skips=p.skips.filterNot(b::matches).toSet()))
                    cancel()
                },Modifier.weight(1f).height(52.dp),colors=ButtonDefaults.buttonColors(containerColor=colors.error)){Text("确认删除")}
            }
        }
    }
}

@Composable private fun BellHeading(b:Bell,title:String){
    Text(b.shift.title+"   ·   "+b.minute.hm(),Modifier.background(b.shift.chip,CircleShape).padding(14.dp,6.dp),color=b.shift.text,fontSize=14.sp)
    Text(title,Modifier.padding(top=12.dp,bottom=5.dp),fontSize=21.sp,fontWeight=FontWeight.Bold)
}

@Composable private fun SwipeBell(b:Bell,desc:String,skipped:Boolean,open:Boolean,reveal:(Boolean)->Unit,edit:()->Unit,toggle:()->Unit,delete:()->Unit,detail:()->Unit){
    val width=with(LocalDensity.current){90.dp.toPx()}
    var drag by remember{mutableFloatStateOf(0f)}
    var moving by remember{mutableStateOf(false)}
    val target by animateFloatAsState(if(open)-width else 0f,spring(.85f,550f))
    Box(Modifier.fillMaxWidth().padding(start=14.dp,end=14.dp,bottom=10.dp).clip(curve).semantics{
        customActions=listOf(CustomAccessibilityAction("删除闹钟"){delete();true})
    }){
        if(open || moving || target<0f)Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(colors.surface,colors.surface,colors.error,colors.error))),contentAlignment=Alignment.CenterEnd){
            Box(Modifier.width(90.dp).fillMaxHeight().clickable{delete()},contentAlignment=Alignment.Center){
                Text("删除",color=colors.onError,fontSize=17.sp,fontWeight=FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth().graphicsLayer{translationX=if(moving)drag else target}
            .clip(curve).background(colors.surface).pointerInput(width){
                detectHorizontalDragGestures(onDragStart={moving=true;drag=target},
                    onDragEnd={reveal(drag< -width*.4f);moving=false},onDragCancel={moving=false}){change,dx->
                    change.consume();drag=(drag+dx).coerceIn(-width,0f)
                }
            }.clickable{edit()}.padding(start=17.dp,end=12.dp,top=12.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(b.minute.hm(),fontSize=32.sp,lineHeight=37.sp,fontWeight=FontWeight.Medium,color=if(b.enabled)colors.onSurface else colors.onSurfaceVariant)
                Text(listOf(b.note,desc).filter{it.isNotEmpty()}.joinToString(" · "),Modifier.clickable{detail()},maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=14.sp,color=colors.onSurfaceVariant)
            }
            Switch(b.enabled && !skipped,{toggle()},Modifier.semantics{contentDescription=b.minute.hm()+"闹钟开关"})
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun FloatingSheet(close:()->Unit,content:@Composable ColumnScope.()->Unit){
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        shape=RoundedCornerShape(topStart=32.dp,topEnd=32.dp),containerColor=colors.surface,contentColor=colors.onSurface,
        contentWindowInsets={WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Horizontal+WindowInsetsSides.Bottom)},dragHandle=null){
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=22.dp).padding(bottom=30.dp),
            horizontalAlignment=Alignment.CenterHorizontally){
            Box(Modifier.padding(top=10.dp,bottom=18.dp).size(42.dp,4.dp).background(colors.onSurface.copy(.16f),CircleShape))
            content()
        }
    }
}
@Composable private fun QuickTime(p:Plan,b:Bell,now:LocalDateTime,close:()->Unit,more:(Int)->Unit,save:(Int)->Unit){
    val h=rememberPagerState(24000+b.minute/60){48000}
    val m=rememberPagerState(60000+b.minute%60){120000}
    val v=h.currentPage%24*60+m.currentPage%60
    val conflict=p.bells.any{it!=b && it.shift==b.shift && it.minute==v}
    val next=remember(v,p,now){if(conflict)null else p.withBell(b,b.copy(minute=v)).copy(bells=listOf(b.copy(minute=v))).next(now)}
    FloatingSheet(close){
        BellHeading(b,"修改闹钟")
        Text(if(conflict)"这组已有相同时间" else next?.let{until(it,now)}?:"闹钟已关闭",fontSize=14.sp,color=if(conflict)colors.error else colors.onSurfaceVariant)
        Row(Modifier.fillMaxWidth().padding(vertical=18.dp).background(colors.background,curve).padding(12.dp)){
            TimeColumn("时",24,h,44.dp,Modifier.weight(1f))
            TimeColumn("分",60,m,44.dp,Modifier.weight(1f))
        }
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){
            FilledTonalButton({more(v)},Modifier.weight(1f).height(52.dp),shape=RoundedCornerShape(18.dp)){Text("更多设置",fontSize=16.sp)}
            Button({save(v)},Modifier.weight(1f).height(52.dp),enabled=!conflict && !h.isScrollInProgress && !m.isScrollInProgress,shape=RoundedCornerShape(18.dp)){Text("完成",fontSize=17.sp)}
        }
    }
}
