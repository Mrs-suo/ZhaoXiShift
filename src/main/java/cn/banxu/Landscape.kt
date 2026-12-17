package cn.banxu

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlin.math.*
import androidx.compose.ui.unit.dp

val Shift.ink:Color get()=when(this){
    Shift.FULL->Color(0xFF126650);Shift.AM->Color(0xFF205895)
    Shift.PM->Color(0xFF9B431D);Shift.REST->Color(0xFF6546A2)
}
val Shift.tint:Color get()=when(this){
    Shift.FULL->Color(0xFFB2F1CF);Shift.AM->Color(0xFFBFE5FF)
    Shift.PM->Color(0xFFFFD6B4);Shift.REST->Color(0xFFE1D4FF)
}
@Composable fun Landscape(shift:Shift,mod:Modifier,offset:Float=0f){
    val night=isSystemInDarkTheme()
    val dusk=night
    val sky by animateColorAsState(lerp(shift.ink,Color(0xff101c33),if(night) .68f else .17f),tween(620))
    val glow by animateColorAsState(if(dusk)lerp(shift.ink,shift.tint,.52f) else if(shift==Shift.PM) Color(0xffffb46d) else shift.tint,tween(700))
    val phase=rememberInfiniteTransition().animateFloat(0f,6.283185f,infiniteRepeatable(tween(18000,easing=LinearEasing)))
    Canvas(mod.clipToBounds().drawWithCache{
        val w=size.width;val h=size.height
        val ridges=List(5){i->
            fun y(u:Float)=h*(.74f+i*.071f+.065f*sin(u*9+i*2)+.045f*cos(u*15+i)-.19f*u+.014f*sin(u*43+i))
            Path().apply{
                fillType=PathFillType.NonZero
                moveTo(-w*.3f,h)
                for(j in -30..130)lineTo(w*j/100f,y(j/100f))
                lineTo(w*1.3f,h);close()
                if(i>=3)for(j in -30..134){
                    val x=j/102f*w;val base=y(j/102f)+2
                    val a=(.008f+.049f*abs(sin(j*36f)))*h
                    moveTo(x-a*.31f,base);lineTo(x,base-a);lineTo(x+a*.31f,base);close()
                }
            }
        }
        onDrawWithContent {
            drawContent()
            for(i in 0..4){
                val col=lerp(glow,lerp(sky,Color.Black,.34f),.28f+i*.17f)
                translate(-w*(sin(phase.value+i)*.009f+offset.coerceIn(-1f,1f)*.024f*(i+1)),0f){drawPath(ridges[i],col)}
            }
        }
    }){
        val w=size.width;val h=size.height;val t=phase.value
        val sun=Offset(w*.79f+offset*16,h*.44f+sin(t)*4)
        val radius=min(w*.083f,h*.18f)
        drawRect(Brush.linearGradient(listOf(sky,glow),Offset(w*.3f,0f),Offset(w,h*1.14f)))
        drawCircle(Brush.radialGradient(listOf(Color(0x66FFF7C2),Color.Transparent),sun,radius*2.9f),radius*2.9f,sun)
        repeat(3){drawCircle(Color.White.copy(alpha=.12f),radius*(1.26f+it*.37f+sin(t)*.04f),sun,style=Stroke(1.dp.toPx()))}
        drawCircle(if(dusk)Color(0xfff6f2ff) else Color(0xffffecac),radius,sun)
        if(dusk)repeat(22){i->
            val x=w*(.48f+((i*71)%52)*.01f);val y=h*(.08f+((i*17)%59)*.01f)
            val a=2f+2f*cos(t*3+i)
            drawLine(Color.White,Offset(x-a,y),Offset(x+a,y),1.5f)
            drawLine(Color.White,Offset(x,y-a*1.6f),Offset(x,y+a*1.6f),1.5f)
        }
        repeat(3){i->
            val x=w*(.57f+i*.055f)+sin(t)*18
            val y=h*(.29f-i%2*.053f)+cos(t+i)*5
            val r=w*(.014f+i*.002f)
            drawPath(Path().apply{moveTo(x-r,y);quadraticTo(x-r*.4f,y,x,y+r*.6f);quadraticTo(x+r*.4f,y,x+r,y)},Color.White.copy(.76f),style=Stroke(1.2.dp.toPx(),cap=StrokeCap.Round))
        }

    }
}
