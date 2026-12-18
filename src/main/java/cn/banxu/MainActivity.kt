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

val colors @Composable get()=MaterialTheme.colorScheme
val curve=RoundedCornerShape(24.dp)
val tiny=RoundedCornerShape(9.dp)
val Shift.chip @Composable get()=if(isSystemInDarkTheme())lerp(ink,Color.Black,.42f) else lerp(tint,Color.White,.36f)
val Shift.text @Composable get()=if(isSystemInDarkTheme())tint else ink
fun Context.say(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
fun Context.launch(i:Intent)=runCatching{startActivity(i)}.onFailure{say("设备未提供此入口，请到系统设置中查看")}
typealias Save=(Plan)->Unit

class MainActivity:ComponentActivity(){
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        ensureBellChannel()
        enableEdgeToEdge()
        val displayMode=windowManager.defaultDisplay
        val current=displayMode.mode
        val fast=displayMode.supportedModes.filter{it.physicalWidth==current.physicalWidth && it.physicalHeight==current.physicalHeight && it.refreshRate<=120.1f}.maxByOrNull{it.refreshRate}
        if(fast!=null)window.attributes=window.attributes.apply{preferredRefreshRate=fast.refreshRate}
        setContent { DayTheme { App() } }
    }
}
internal fun banxuScheme(dark:Boolean)=if(dark)darkColorScheme(primary=Color(0xff88e2c6),onPrimary=Color(0xff003829),
                secondaryContainer=Color(0xff28413c),onSecondaryContainer=Color(0xffbdf2e0),background=Color(0xff0d1717),surface=Color(0xff172323),surfaceContainerHigh=Color(0xff213330),
                onSurface=Color(0xffecf7f2),onSurfaceVariant=Color(0xffb6c8c4),outlineVariant=Color(0xff364944))
            else lightColorScheme(primary=Color(0xff086650),onPrimary=Color.White,secondaryContainer=Color(0xffe3f2ec),onSecondaryContainer=Color(0xff155443),background=Color(0xfff1f5f4),
                surface=Color.White,surfaceContainerHigh=Color(0xffe3f2ec),onSurface=Color(0xff152f2c),
                onSurfaceVariant=Color(0xff566b69),outlineVariant=Color(0xffe4ece9))
@Composable fun BanxuTheme(content:@Composable ()->Unit){
            MaterialTheme(colorScheme=banxuScheme(isSystemInDarkTheme())){Surface(color=colors.background,contentColor=colors.onSurface){content()}}
}
@Composable fun App(){
    val c=LocalContext.current
    val guidePrefs=remember{c.getSharedPreferences("onboarding",Context.MODE_PRIVATE)}
    var guide by rememberSaveable{mutableStateOf(!guidePrefs.getBoolean("alarm_guide_seen",false))}
    var p by remember{mutableStateOf(c.readPlan())}
    var now by remember{mutableStateOf(LocalDateTime.now())}
    var page by rememberSaveable{mutableIntStateOf(0)}
    var cycle by rememberSaveable{mutableStateOf(false)}
    var scheduled by remember{mutableStateOf(true)}
    var resume by remember{mutableIntStateOf(0)}
    LifecycleResumeEffect(Unit){
        if(devicePhone==Phone.OPPO){
            lastDelay.value=c.bootStore.getString("alarm_delay","").orEmpty()
            c.checkGuardOnResume()
        }
        now=LocalDateTime.now();scheduled=c.schedule(p);resume++
        onPauseOrDispose{}
    }
    LaunchedEffect(Unit){while(true){delay(60000-System.currentTimeMillis()%60000+80);now=LocalDateTime.now()}}
    val save:Save={v->
        val clean=v.copy(skips=v.skips.filter{it.substringBefore('/')>=now.toLocalDate().toString()}.toSet())
        c.store.edit().putString("plan",clean.encode()).apply()
        p=clean;scheduled=c.schedule(clean);refreshWidgets(c,clean)
    }
    val access=remember(resume){c.alarmAccess()}
    val activeBell by playing.collectAsState()
    if(activeBell.isNotEmpty())LifecycleResumeEffect(activeBell){
        c.launch(c.ringIntent())
        onPauseOrDispose{}
    }
    if(guide)AlarmGuide(access,p.bells.any{it.enabled && it.shift in p.groups},{
        scheduled=c.schedule(p)
        resume++
    }){
        guidePrefs.edit().putBoolean("alarm_guide_seen",true).apply()
        guide=false
    }
    val today=now.toLocalDate()
    if(p.anchor==null || cycle){
        BackHandler(cycle){cycle=false}
        Setup(p,today,{save(it);cycle=false},{cycle=false},{guide=true})
        return
    }
    BackHandler(page!=0){page=0}
    Column(Modifier.fillMaxSize().navigationBarsPadding()){
        // Keep display lists attached offscreen to avoid rebuilding the grid on return.
        Box(Modifier.weight(1f).clipToBounds()){
            RetainedTab(page==0){CalendarPage(p,now,save,{cycle=true},{page=1})}
            RetainedTab(page==1){Clocks(p,now,save,scheduled,access){guide=true}}
            RetainedTab(page==2){Preferences(p,save,{guide=true}){cycle=true}}
        }
        NavigationDock(page){page=it}
    }
}
@Composable private fun NavigationDock(page:Int,change:(Int)->Unit){
    val position=animateFloatAsState(page.toFloat(),spring(.83f,540f))
    Surface(Modifier.padding(horizontal=18.dp,vertical=7.dp).fillMaxWidth(),shape=CircleShape,
        color=colors.surface,shadowElevation=4.dp,border=BorderStroke(1.dp,colors.outlineVariant)){
        Box(Modifier.padding(5.dp).height(54.dp)){
            Box(Modifier.fillMaxHeight().fillMaxWidth(1f/3).graphicsLayer{translationX=position.value*size.width}
                .background(colors.surfaceContainerHigh,CircleShape))
            Row(Modifier.fillMaxSize()){
                listOf("日历" to Icons.Rounded.CalendarMonth,"闹钟" to Icons.Rounded.Alarm,"我的" to Icons.Rounded.PersonOutline).forEachIndexed{i,(name,icon)->
                    val active=i==page
                    val ink by animateColorAsState(if(active)colors.primary else colors.onSurfaceVariant,tween(145))
                    val scale=animateFloatAsState(if(active)1.1f else 1f,spring(.55f))
                    Row(Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable{change(i)},
                        horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){
                        Icon(icon,null,Modifier.size(22.dp).graphicsLayer{scaleX=scale.value;scaleY=scale.value},tint=ink)
                        Text(name,Modifier.padding(start=6.dp),color=ink,fontSize=14.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
    }
}
@Composable private fun RetainedTab(active:Boolean,content:@Composable ()->Unit){
    val alpha=remember{Animatable(if(active)1f else 0f)}
    LaunchedEffect(active){
        if(active)alpha.animateTo(1f,tween(135)) else alpha.snapTo(0f)
    }
    androidx.compose.ui.layout.Layout(content={
        Box(Modifier.fillMaxSize().graphicsLayer{
            this.alpha=alpha.value
            translationY=(1f-alpha.value)*9.dp.toPx()
        }){content()}
    },modifier=Modifier.fillMaxSize()){measurables,constraints->
        val item=measurables.single().measure(constraints)
        layout(item.width,item.height){item.place(if(active)0 else item.width,0)}
    }
}
@Composable fun Panel(content:@Composable ColumnScope.()->Unit){
    Surface(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp),shape=curve,color=colors.surface){
        Column(Modifier.padding(17.dp),content=content)
    }
}
@Composable fun Heading(title:String,sub:String){
    Column(Modifier.statusBarsPadding().padding(23.dp,22.dp)){
        Text(title,fontSize=30.sp,fontWeight=FontWeight.Bold)
        Text(sub,color=colors.onSurfaceVariant,fontSize=14.sp)
    }
}
@Composable fun Line(name:String,icon:ImageVector,value:String="",action:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=action).padding(vertical=13.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,tint=colors.primary);Spacer(Modifier.width(12.dp))
        Text(name,Modifier.weight(1f),fontSize=15.sp)
        Text(value,fontSize=13.sp,color=colors.onSurfaceVariant)
        Icon(Icons.Rounded.ChevronRight,null,tint=colors.onSurfaceVariant)
    }
}
@Composable fun Banner(s:Shift,title:String,sub:String,offset:Float=0f,action:(@Composable ()->Unit)?=null){
    Box(Modifier.fillMaxWidth()){
        Landscape(s,Modifier.matchParentSize(),offset)
        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start=23.dp,top=19.dp,end=15.dp,bottom=67.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text(sub,color=Color.White,fontSize=14.sp,fontWeight=FontWeight.Medium,letterSpacing=1.sp)
                Text(title,color=Color.White,fontSize=32.sp,fontWeight=FontWeight.Bold)
            }
            action?.invoke()
        }
    }
}
@Composable fun Setup(p:Plan,d:LocalDate,save:Save,back:()->Unit,guide:()->Unit){
    var diagnose by rememberSaveable{mutableStateOf(false)}
    if(diagnose)Diagnostics(false,{diagnose=false;guide()},{diagnose=false})
    val builtIn=remember(p){p.copy(active=-1)}
    val index=if(p.anchor==null)0 else builtIn.index(d)
    var first by rememberSaveable(d){mutableStateOf(index<5)}
    var pos by rememberSaveable(d){mutableIntStateOf(if(p.anchor==null)-1 else index%5)}
    var custom by rememberSaveable{mutableStateOf(p.custom!=null)}
    val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()){
        Banner(if(custom)Shift.FULL else if(first)Shift.PM else Shift.AM,"周期排班","朝夕班表    /    我的模板")
        Column(Modifier.offset(y=(-24).dp)){
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=6.dp)
                .background(colors.surface,curve).padding(5.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                listOf("五天交替","自定义周期").forEachIndexed{i,title->
                    val selected=custom==(i==1)
                    val bg by androidx.compose.animation.animateColorAsState(if(selected)colors.primary else colors.surface)
                    Row(Modifier.weight(1f).clip(curve).background(bg).clickable{custom=i==1}.height(44.dp),
                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                        val ink=if(selected)colors.onPrimary else colors.onSurfaceVariant
                        Icon(if(i==0)Icons.Rounded.Autorenew else Icons.Rounded.Tune,null,Modifier.size(18.dp),tint=ink)
                        Text(title,Modifier.padding(start=6.dp),color=ink,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                    }
                }
            }
            if(custom){
                holder.SaveableStateProvider("custom"){CustomCycle(p,d,save)}
            }else{
                Panel{
                    Text("本轮第一天上什么班？",fontWeight=FontWeight.Bold,fontSize=19.sp)
                    Text("首日上午、下午交替，第二天全天班，接着休三天",fontSize=13.sp,color=colors.onSurfaceVariant)
                    Row(Modifier.padding(top=16.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        listOf(Shift.PM,Shift.AM).forEach{s->
                            val on=first==(s==Shift.PM)
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(if(on)s.chip else colors.background)
                                .clickable{first=s==Shift.PM}.padding(14.dp)){
                                Row{Text(s.title,Modifier.weight(1f),fontWeight=FontWeight.Bold,color=s.text)
                                    if(on)Icon(Icons.Rounded.CheckCircle,null,tint=s.text)}
                                Text(p.range(s),fontSize=13.sp,color=s.text)
                            }
                        }
                    }
                }
                Panel{
                    Text("今天是本轮第几天？",fontWeight=FontWeight.Bold,fontSize=19.sp)
                    Text(d.label(),fontSize=13.sp,color=colors.onSurfaceVariant)
                    Row(Modifier.padding(top=15.dp),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                        listOf(if(first)Shift.PM else Shift.AM,Shift.FULL,Shift.REST,Shift.REST,Shift.REST).forEachIndexed{i,s->
                            val scale by animateFloatAsState(if(i==pos)1.05f else 1f,spring(.5f))
                            Column(Modifier.weight(1f).scale(scale).clip(tiny).background(if(i==pos)s.ink else s.chip)
                                .clickable{pos=i}.padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally){
                                val col=if(i==pos)Color.White else s.text
                                Text(if(i==pos)"今天" else "第${i+1}天",color=col,fontSize=12.sp)
                                Text(s.title,color=col,fontSize=13.sp,fontWeight=FontWeight.Bold)
                            }
                        }
                    }
                }
                val plan=builtIn.copy(anchor=d.minusDays((pos+(if(first)0 else 5)).toLong()))
                if(pos>=0)CyclePreview(plan,d,10)
                Generate(plan.takeIf{pos>=0},save)
            }
            if(p.anchor!=null)TextButton(back,Modifier.align(Alignment.CenterHorizontally)){Text("取消")}
            else TextButton({diagnose=true},Modifier.align(Alignment.CenterHorizontally)){Text("暂不排班，先做闹钟诊断")}
        }
    }
}
