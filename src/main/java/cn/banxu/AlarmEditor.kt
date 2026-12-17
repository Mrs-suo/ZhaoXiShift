package cn.banxu

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.*
import kotlin.math.abs

@Composable internal fun TimeColumn(title:String,count:Int,state:PagerState,row:Dp,modifier:Modifier){
    val scope=rememberCoroutineScope()
    val ink=colors.onSurface
    val density=LocalDensity.current
    val pixels=with(density){row.roundToPx()}
    Column(modifier,horizontalAlignment=Alignment.CenterHorizontally){
        Text(title,fontSize=14.sp,fontWeight=FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        VerticalPager(
            state=state,
            pageSize=PageSize.Fixed(row),
            contentPadding=PaddingValues(vertical=with(density){(pixels*2).toDp()}),
            flingBehavior=PagerDefaults.flingBehavior(state,pagerSnapDistance=PagerSnapDistance.atMost(12)),
            modifier=Modifier.fillMaxWidth().height(with(density){(pixels*5).toDp()})
                .semantics{contentDescription=title;stateDescription=(state.currentPage%count).toString()+title},
            horizontalAlignment=Alignment.CenterHorizontally
        ){i->
            Box(Modifier.fillMaxSize().clickable(indication=null,interactionSource=null){
                scope.launch{state.animateScrollToPage(i,animationSpec=spring(.85f,460f))}
            },contentAlignment=Alignment.Center){
                Text((i%count).toString().padStart(2,'0'),color=ink,
                    fontSize=36.sp,lineHeight=40.sp,fontWeight=FontWeight.Medium,
                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"),
                    modifier=Modifier.graphicsLayer{
                        val distance=abs(state.getOffsetDistanceInPages(i)).coerceAtMost(2.5f)
                        alpha=if(distance<=1)1f-.66f*distance else (.34f-.2f*(distance-1)).coerceAtLeast(.05f)
                        scaleX=1f-.056f*distance
                        scaleY=1f-.056f*distance
                        rotationX=state.getOffsetDistanceInPages(i)*-8f
                    })
            }
        }
    }
}

internal fun until(next:Event,now:LocalDateTime):String{
    val minutes=(Duration.between(now,next.time).seconds+59)/60
    return buildString{
        if(minutes==0L)append("不到1分钟")
        if(minutes>=1440)append("${minutes/1440}天")
        if(minutes%1440>=60)append("${minutes%1440/60}小时")
        if(minutes%60!=0L)append("${minutes%60}分钟")
        append("后响铃")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun AlarmEditor(plan:Plan,group:Shift,old:Bell?,now:LocalDateTime,close:()->Unit,draft:Int?=null,save:(Bell)->Unit){
    val initial=draft?:old?.minute?:if(group==Shift.PM)780 else 360
    val hour=rememberPagerState(24*1000+initial/60){24*2000}
    val minute=rememberPagerState(60*1000+initial%60){60*2000}
    var enabled by rememberSaveable{mutableStateOf(old?.enabled?:true)}
    var shift by rememberSaveable{mutableStateOf(group)}
    var note by rememberSaveable{mutableStateOf(old?.note.orEmpty())}
    var choosing by rememberSaveable{mutableStateOf(false)}
    val time=hour.currentPage%24*60+minute.currentPage%60
    val duplicate=plan.bells.any{it!=old && it.shift==shift && it.minute==time}
    val bell=Bell(shift,time,enabled,note.trim())
    val next=remember(plan,now,shift,time,enabled,duplicate){
        if(duplicate)null else plan.withBell(old,bell).copy(bells=listOf(bell)).next(now)
    }
    val status=when{
        duplicate->"这组已有相同时间"
        !enabled->"闹钟已关闭"
        shift in plan.muted->shift.title+"组已暂停"
        next!=null->until(next,now)
        else->"暂无响铃计划"
    }
    val scope=rememberCoroutineScope()
    val sheet=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    val canSave=!duplicate && !hour.isScrollInProgress && !minute.isScrollInProgress
    val keyboard=LocalSoftwareKeyboardController.current
    fun dismiss(){
        keyboard?.hide()
        scope.launch{sheet.hide();if(!sheet.isVisible)close()}
    }
    ModalBottomSheet(onDismissRequest=close,sheetState=sheet,dragHandle=null,
        containerColor=colors.background,contentColor=colors.onSurface,
        shape=RoundedCornerShape(topStart=40.dp,topEnd=40.dp),
        contentWindowInsets={WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Horizontal+WindowInsetsSides.Bottom)}){
        BoxWithConstraints(Modifier.fillMaxWidth().fillMaxHeight(.94f).imePadding()){
            val height=maxHeight
            val row=(height*.055f).coerceIn(42.dp,54.dp)*LocalDensity.current.fontScale.coerceIn(1f,1.35f)
            Column(Modifier.fillMaxSize()){
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top=7.dp).size(58.dp,3.dp)
                    .background(colors.onSurface.copy(.13f),CircleShape))
                Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                    IconButton({dismiss()}){Icon(Icons.Rounded.Close,"取消",Modifier.size(29.dp))}
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(if(old==null)"添加闹钟" else "编辑闹钟",fontSize=19.sp,fontWeight=FontWeight.SemiBold)
                        Text(status,fontSize=14.sp,color=if(duplicate)colors.error else colors.onSurfaceVariant)
                    }
                    FilledIconButton({keyboard?.hide();save(bell)},enabled=canSave){Icon(Icons.Rounded.Check,"保存闹钟",Modifier.size(30.dp))}
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=12.dp)){
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth().background(colors.surface,curve).padding(horizontal=24.dp,vertical=16.dp)){
                        TimeColumn("时",24,hour,row,Modifier.weight(1f))
                        TimeColumn("分",60,minute,row,Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(shape=curve,color=colors.surface,modifier=Modifier.fillMaxWidth()){
                        Column{
                            EditorLine("所属班次",Modifier.clickable(enabled=plan.groups.size>1){choosing=!choosing}){
                                Text(shift.title,color=if(colors.surface.luminance()<.4f)shift.tint else shift.ink,fontWeight=FontWeight.Medium)
                                if(plan.groups.size>1)Icon(if(choosing)Icons.Rounded.ExpandLess else Icons.Rounded.ChevronRight,null,tint=colors.onSurfaceVariant)
                            }
                            AnimatedVisibility(choosing){
                                Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=6.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    plan.groups.forEach{s->
                                        Box(Modifier.weight(1f).clip(tiny).background(if(s==shift)s.chip else colors.background)
                                            .clickable{shift=s;choosing=false}.padding(vertical=12.dp),contentAlignment=Alignment.Center){
                                            Text(s.title,color=if(s==shift)s.text else colors.onSurfaceVariant,fontSize=14.sp)
                                        }
                                    }
                                }
                            }
                            EditorLine("重复"){Text("跟随排班",color=colors.onSurfaceVariant)}
                            EditorLine("下次响铃"){
                                Text(next?.let{it.date.label()+"  "+time.hm()}?:"—",color=colors.onSurfaceVariant,fontSize=14.sp)
                            }
                            EditorLine("启用闹钟"){Switch(enabled,{enabled=it})}
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Surface(shape=curve,color=colors.surface){
                        EditorLine("备注",expandValue=true){
                            BasicTextField(note,{note=it.take(50)},singleLine=true,
                                modifier=Modifier.weight(1f).padding(start=12.dp).semantics{contentDescription="闹钟备注"},
                                cursorBrush=SolidColor(colors.primary),
                                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Done),
                                keyboardActions=KeyboardActions(onDone={keyboard?.hide()}),
                                textStyle=LocalTextStyle.current.copy(color=colors.onSurface,fontSize=16.sp,textAlign=androidx.compose.ui.text.style.TextAlign.End),
                                decorationBox={inner->Box(contentAlignment=Alignment.CenterEnd){
                                    if(note.isEmpty())Text("输入内容",color=colors.onSurfaceVariant.copy(.72f))
                                    inner()
                                }})
                        }
                    }
                    Spacer(Modifier.height(56.dp))
                }
            }
        }
    }
}

@Composable private fun EditorLine(name:String,modifier:Modifier=Modifier,expandValue:Boolean=false,content:@Composable RowScope.()->Unit){
    Row(modifier.fillMaxWidth().heightIn(min=56.dp).padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically){
        Text(name,fontSize=17.sp,fontWeight=FontWeight.Medium)
        if(!expandValue)Spacer(Modifier.weight(1f))
        content()
    }
}
