package cn.banxu

import java.time.*
import kotlin.math.*

val beijingZone:ZoneId=ZoneId.of("Asia/Shanghai")

data class Daylight(val rise:Int,val set:Int){
    fun darkAt(time:LocalTime)=time.hour*60+time.minute !in rise until set
}

// NOAA General Solar Position Calculations, local solar noon and 90.833° zenith.
// https://gml.noaa.gov/grad/solcalc/solareqns.PDF
fun beijingSun(date:LocalDate):Daylight{
    val g=2*PI*(date.dayOfYear-1)/date.lengthOfYear()
    val eq=229.18*(.000075+.001868*cos(g)-.032077*sin(g)-.014615*cos(2*g)-.040849*sin(2*g))
    val decl=.006918-.399912*cos(g)+.070257*sin(g)-.006758*cos(2*g)+.000907*sin(2*g)-.002697*cos(3*g)+.00148*sin(3*g)
    val lat=Math.toRadians(39.9042)
    val noon=720+480-4*116.4074-eq
    val half=4*Math.toDegrees(acos((cos(Math.toRadians(90.833))-sin(lat)*sin(decl))/(cos(lat)*cos(decl))))
    return Daylight((noon-half).roundToInt(),(noon+half).roundToInt())
}
