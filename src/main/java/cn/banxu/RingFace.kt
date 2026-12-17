package cn.banxu

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.*

@Composable fun RingFace(label:String,stop:()->Unit,snooze:()->Unit){
    val probe=label.startsWith(PROBE_LABEL)
    val night=isSystemInDarkTheme()
    val view=LocalView.current
    SideEffect{
        (view.context as? android.app.Activity)?.let{
            androidx.core.view.WindowCompat.getInsetsController(it.window,view).apply{
                isAppearanceLightStatusBars=!night
                isAppearanceLightNavigationBars=!night
            }
        }
    }
    val date=remember(label){LocalDate.now().label().replace("周","星期")}
    val motion=rememberInfiniteTransition()
    val beat=motion.animateFloat(0f,1f,infiniteRepeatable(tween(1900,easing=LinearEasing)))
    var drag by remember(label){mutableFloatStateOf(0f)}
    var held by remember(label){mutableStateOf(false)}
    val back=animateFloatAsState(if(held)drag else 0f,if(held)snap() else spring(.68f,430f))
    val done by remember(label){derivedStateOf{held && drag>=1f}}
    val stopNow by rememberUpdatedState(stop)
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(label){
        val limit=min(88.dp.toPx(),size.height*.18f)
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val distance=if(down.position.y>=size.height*.5f) min(limit,48.dp.toPx()) else limit
            try {
                while(true){
                    val change=awaitPointerEvent().changes.singleOrNull() ?: break
                    if(change.id!=down.id || change.isConsumed) break
                    val delta=down.position-change.position
                    val upward=delta.y>abs(delta.x)
                    if(!held){
                        if(delta.getDistance()<viewConfiguration.touchSlop){
                            if(!change.pressed) break
                            continue
                        }
                        if(!upward) break
                        held=true
                    }
                    change.consume()
                    drag=if(upward) (delta.y/distance).coerceIn(0f,1.12f) else 0f
                    if(!change.pressed){
                        if(drag>=1f) stopNow()
                        break
                    }
                }
            } finally {
                held=false
                drag=0f
            }
        }
    }){
        Mist(night)
        val ink=if(night) Color(0xfff1f5ff) else Color(0xff182e49)
        val glass=if(night) Color.White.copy(.15f) else Color.White.copy(.52f)
        val secondary=ink.copy(.82f)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            val wide=maxWidth>maxHeight
            val compact=maxHeight<520.dp
            val digits=with(LocalDensity.current){
                minOf(maxWidth*(if(wide).15f else .265f),maxHeight*.19f,134.dp).toSp()
            }
            Column(Modifier.align(if(wide) Alignment.CenterStart else Alignment.TopCenter)
                .fillMaxWidth(if(wide).52f else 1f)
                .padding(top=if(wide) 0.dp else maxHeight*(if(compact).045f else .105f)),
                horizontalAlignment=Alignment.CenterHorizontally){
                Text(date,color=secondary,fontSize=17.sp,letterSpacing=.6.sp,maxLines=1)
                Text(label.takeLast(5),Modifier.padding(vertical=4.dp),color=ink,
                    fontSize=digits,lineHeight=digits*1.08f,letterSpacing=digits*(-.04f),
                    fontWeight=FontWeight.Medium,style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"),
                    maxLines=1)
                Text(label.dropLast(5).trim(),color=secondary,fontSize=16.sp,letterSpacing=1.sp,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Column(Modifier.align(if(wide) Alignment.CenterEnd else Alignment.Center)
                .fillMaxWidth(if(wide).48f else 1f)
                .offset(y=if(wide) -maxHeight*.13f else maxHeight*.075f),
                horizontalAlignment=Alignment.CenterHorizontally){
                if(probe){
                    Text("单次试响 · 15 秒后停止",color=secondary,fontSize=15.sp)
                }else{
                    Button(onClick=snooze,modifier=Modifier.heightIn(min=56.dp),
                        shape=RoundedCornerShape(20.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=glass,contentColor=ink),
                        border=BorderStroke(1.dp,Color.White.copy(if(night).12f else .55f)),
                        contentPadding=PaddingValues(horizontal=26.dp,vertical=12.dp)){
                        Icon(Icons.Rounded.Alarm,null,Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("10 分钟后提醒",fontSize=17.sp,fontWeight=FontWeight.Medium)
                    }
                }
            }
            Column(Modifier.align(if(wide) Alignment.BottomEnd else Alignment.BottomCenter)
                .fillMaxWidth(if(wide).48f else 1f)
                .padding(bottom=if(compact) 8.dp else maxHeight*.045f)
                .graphicsLayer{translationY=-back.value*(if(compact)16.dp else 36.dp).toPx()}
                .semantics(mergeDescendants=true){
                    role=Role.Button
                    onClick("停止响铃"){stopNow();true}
                },horizontalAlignment=Alignment.CenterHorizontally){
                Icon(if(done) Icons.Rounded.Check else Icons.Rounded.KeyboardArrowUp,null,
                    Modifier.size(32.dp).graphicsLayer{
                        val wave=sin(beat.value*PI.toFloat())
                        translationY=if(held)0f else -9.dp.toPx()*wave
                        alpha=if(held)1f else .48f+.52f*wave
                    },tint=ink)
                Spacer(Modifier.height(if(compact) 4.dp else 18.dp))
                Text(if(done)"松开停止响铃" else "上滑关闭闹钟",color=if(held)ink else secondary,
                    fontSize=16.sp,letterSpacing=1.sp)
            }
        }
    }
}

// Keep the large gradients cached. Only the small swipe cue animates while idle.
@Composable private fun Mist(night:Boolean){
    Box(Modifier.fillMaxSize().drawWithCache {
        val w=size.width
        val h=size.height
        val base=Brush.linearGradient(
            if(night) listOf(Color(0xff3f536c),Color(0xff172438),Color(0xff43526b))
            else listOf(Color(0xffe6eff7),Color(0xffbacfe5),Color(0xffedf1f8)),
            start=Offset.Zero,end=Offset(w*.72f,h))
        fun veil(origin:Offset,radius:Float,tone:Color)=Brush.radialGradient(
            0f to tone.copy(.26f),.66f to tone.copy(.06f),.93f to tone.copy(.025f),
            .986f to tone.copy(.095f),1f to tone.copy(0f),center=origin,radius=radius)
        val radius=hypot(w*.83f,h*.36f)
        val left=veil(Offset(-w*.19f,h*.42f),radius,if(night) Color(0xffafcbee) else Color.White)
        val right=veil(Offset(w*1.38f,h*.46f),radius*1.16f,
            if(night) Color(0xff8ea6cf) else Color(0xff809fc9))
        val glow=Brush.radialGradient(listOf(Color.White.copy(if(night).18f else .42f),
            Color.White.copy(0f)),Offset(w*.94f,h*.69f),radius*.68f)
        onDrawBehind{
            drawRect(base)
            drawRect(left)
            drawRect(right)
            drawRect(glow)
        }
    })
}
