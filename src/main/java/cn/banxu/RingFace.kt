package cn.banxu

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.time.LocalDate
import kotlin.math.*

@Composable fun RingFace(label:String,stop:()->Unit){
    val shift=work.firstOrNull{label.startsWith(it.title)}?:Shift.AM
    val night=isSystemInDarkTheme()
    val view=LocalView.current
    SideEffect{
        (view.context as? android.app.Activity)?.let{
            androidx.core.view.WindowCompat.getInsetsController(it.window,view).apply{
                isAppearanceLightStatusBars=false
                isAppearanceLightNavigationBars=false
            }
        }
    }
    val date=remember(label){LocalDate.now().label()}
    val motion=rememberInfiniteTransition()
    val beat=motion.animateFloat(0f,1f,infiniteRepeatable(tween(1900,easing=LinearEasing)))
    var drag by remember(label){mutableFloatStateOf(0f)}
    var held by remember(label){mutableStateOf(false)}
    val back=animateFloatAsState(if(held)drag else 0f,if(held)snap() else spring(.68f,430f))
    val done by remember{derivedStateOf{held && drag>=1f}}
    val stopNow by rememberUpdatedState(stop)
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(label){
        val limit=min(88.dp.toPx(),size.height*.18f)
        awaitEachGesture {
            val down=awaitFirstDown()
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
        val height=maxHeight
        val wide=maxWidth>maxHeight
        val compact=maxHeight<620.dp || wide
        Lake(shift,night,wide)
        val digitSize=with(LocalDensity.current){minOf(maxWidth*(if(wide).135f else .245f),maxHeight*.17f,114.dp).toSp()}
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)){
            Column(Modifier.align(if(wide)Alignment.CenterStart else Alignment.TopCenter)
                .fillMaxWidth(if(wide).54f else 1f).padding(top=if(wide)0.dp else height*(if(compact).022f else .072f)),
                horizontalAlignment=Alignment.CenterHorizontally){
                Row(Modifier.background(Color.White.copy(.14f),CircleShape).border(1.dp,Color.White.copy(.22f),CircleShape)
                    .padding(horizontal=16.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
                    Canvas(Modifier.size(18.dp)){
                        repeat(5){i->
                            val x=size.width*(i+.5f)/5
                            val a=size.height*(.13f+.29f*abs(sin(beat.value*12.566f+i*1.08f)))
                            drawLine(Color.White,Offset(x,center.y-a),Offset(x,center.y+a),2.dp.toPx(),StrokeCap.Round)
                        }
                    }
                    Text(if(label.startsWith(PROBE_LABEL))PROBE_LABEL else shift.title,Modifier.padding(start=9.dp),color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Medium)
                }
                Text(label.takeLast(5),Modifier.padding(top=if(compact)2.dp else 10.dp),color=Color.White,
                    fontSize=digitSize,lineHeight=digitSize*1.12f,letterSpacing=digitSize*(-.045f),fontWeight=FontWeight.Light,
                    style=LocalTextStyle.current.copy(fontFeatureSettings="tnum"),maxLines=1)
                Text(date,color=Color.White,fontSize=16.sp,letterSpacing=1.sp)
            }
            Column(Modifier.align(if(wide)Alignment.CenterEnd else Alignment.BottomCenter)
                .fillMaxWidth(if(wide).45f else 1f).padding(bottom=if(compact)12.dp else height*.065f),
                horizontalAlignment=Alignment.CenterHorizontally){
                Icon(Icons.Rounded.KeyboardDoubleArrowUp,null,Modifier.size(34.dp).graphicsLayer{
                    translationY=(-12).dp.toPx()*beat.value
                    alpha=(1f-back.value).coerceIn(0f,1f)*sin(beat.value*3.14159f)
                },tint=Color.White)
                Box(Modifier.padding(vertical=12.dp).size(if(compact)64.dp else 80.dp)
                    .graphicsLayer{translationY=-back.value*(if(compact)42.dp else 80.dp).toPx()}
                    .semantics{contentDescription="停止响铃";role=Role.Button;onClick{stopNow();true}},
                    contentAlignment=Alignment.Center){
                    Canvas(Modifier.matchParentSize()){
                        repeat(2){i->
                            val f=(beat.value+i*.5f)%1f
                            drawCircle(Color.White.copy(.26f*(1-f)),size.width*(.56f+.32f*f),style=Stroke(1.4.dp.toPx()))
                        }
                        drawCircle(Color.White.copy(.16f),size.width*.58f)
                        drawCircle(if(night)shift.tint else Color.White)
                    }
                    Icon(if(done)Icons.Rounded.Check else Icons.Rounded.NotificationsActive,null,
                        Modifier.fillMaxSize(.45f).graphicsLayer{rotationZ=if(done)0f else 10f*sin(beat.value*37.7f)*(1f-beat.value).pow(3)},tint=shift.ink)
                }
                Text(if(done)"松开停止响铃" else "底部任意位置上滑停止",Modifier.padding(top=12.dp),color=Color.White,
                    fontSize=16.sp,fontWeight=FontWeight.Medium,letterSpacing=1.sp)
            }
        }
    }
}

@Composable private fun Lake(shift:Shift,night:Boolean,wide:Boolean){
    val phase=rememberInfiniteTransition().animateFloat(0f,6.283185f,infiniteRepeatable(tween(18000,easing=LinearEasing)))
    Box(Modifier.fillMaxSize().drawWithCache{
        val w=size.width;val h=size.height
        val deep=lerp(shift.ink,Color(0xff06152a),if(night).87f else .58f)
        val sky=lerp(shift.ink,deep,if(night).78f else .14f)
        val haze=if(night)lerp(shift.ink,shift.tint,.34f) else when(shift){
            Shift.AM->Color(0xffffd6ae)
            Shift.PM->Color(0xffffbb84)
            else->Color(0xffc6edd3)
        }
        val sun=Offset(w*(if(wide).52f else .68f),h*.482f)
        val r=min(w,h)*.077f
        val paper=Brush.verticalGradient(0f to deep,.29f to sky,.55f to haze,.64f to deep,1f to deep)
        val light=if(night)Color(0xffe3efff) else Color(0xfffff2cb)
        val halo=Brush.radialGradient(listOf(light.copy(.58f),Color.Transparent),sun,r*3.4f)
        val ridge=List(5){i->
            fun y(x:Float)=h*(.535f+i*.021f+.022f*sin(x*9+i*2)+.011f*cos(21*x+i)+.004f*sin(x*55+i)-.09f*abs(x-.62f))
            Path().apply{
                moveTo(-w*.1f,h)
                for(j in -10..110)lineTo(j*w/100,y(j/100f))
                lineTo(w*1.1f,h);close()
                if(i>=2)for(j in -10..145){
                    val x=j/130f;val b=y(x)+2
                    val a=w*(.004f+.018f*abs(sin(j*37f+i)))*(i-1)
                    moveTo(w*x-a*.28f,b);lineTo(w*x,b-a);lineTo(w*x+a*.28f,b);close()
                }
            }
        }
        val shimmer=Brush.radialGradient(listOf(light.copy(.3f),Color.Transparent),Offset(sun.x,h*.635f),r*1.9f)
        val water=Brush.verticalGradient(listOf(lerp(sky,haze,.51f),deep),h*.635f,h*.79f)
        onDrawBehind{
            val t=phase.value
            drawRect(paper)
            if(night)repeat(55){i->
                val p=Offset((i*73%107)/107f*w,(i*43%97)/97f*h*.5f)
                drawCircle(light.copy(.35f+.28f*sin(t*3+i)),(.4f+i%3*.22f).dp.toPx(),p)
            }
            drawCircle(halo,r*3.4f,sun)
            repeat(3){drawCircle(light.copy(.23f),r*(1.28f+it*.36f+.04f*sin(t)),sun,style=Stroke(.85.dp.toPx()))}
            drawCircle(light,r,sun)
            repeat(5){i->
                translate(w*.009f*sin(t+i),0f){drawPath(ridge[i],lerp(haze,deep,.22f+i*.195f))}
            }
            drawRect(water,Offset(0f,h*.635f),Size(w,h*.365f))
            clipRect(top=h*.635f){ drawRect(shimmer) }
            repeat(85){i->
                val p=i/85f
                val x=sun.x+w*(.045f+.07f*p)*sin(i*65.73f+t*.6f)*cos(i*13.37f)
                val y=h*(.636f+.102f*p)
                val span=w*(.004f+.034f*abs(sin(i*4.7f+t*1.5f)))
                drawLine(light.copy((1-p)*(.26f+.19f*cos(t*3+i))),Offset(x-span,y),Offset(x+span,y),1.dp.toPx(),StrokeCap.Round)
            }
            if(wide)drawRect(Brush.horizontalGradient(listOf(deep.copy(.64f),Color.Transparent,deep.copy(.72f))))
        }
    })
}
