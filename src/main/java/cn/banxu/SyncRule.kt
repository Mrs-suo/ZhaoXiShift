package cn.banxu

import java.time.*

data class ClockRow(val minute:Int,val once:Boolean,val on:Boolean,val tag:String="")
data class Change(val minute:Int,val date:LocalDate,val shift:Shift,val enable:Boolean,val create:Boolean=false)
data class Diff(val changes:List<Change>,val blocked:Set<Int>,val delegated:Set<String>)
fun tagFor(prefix:String,minute:Int)=prefix+"-"+minute.hm().replace(":","")
fun preview(p:Plan,rows:List<ClockRow>,prefix:String,now:LocalDateTime):Diff{
    val day=now.toLocalDate()
    val changes=mutableListOf<Change>()
    val blocked=mutableSetOf<Int>()
    val delegated=mutableSetOf<String>()
    val times=(p.bells.map{it.minute}+rows.filter{it.tag.startsWith(prefix)}.map{it.minute}).distinct().sorted()
    for(t in times){
        val today=day.atStartOfDay().plusMinutes(t.toLong())
        val date=if(today>now)day else day.plusDays(1)
        val shift=p.shift(date)
        val wanted=p.events(date).any{it.bell.minute==t}
        val tag=tagFor(prefix,t)
        val atTime=rows.filter{it.minute==t}
        val matches=rows.filter{it.tag==tag}
        val owned=matches.singleOrNull()
        if(matches.size>1 || (owned!=null && (!owned.once || owned.minute!=t)) ||
            atTime.any{it.tag.startsWith(prefix) && it.tag!=tag} ||
            (wanted && atTime.any{it.tag!=tag})){
            blocked+=t
            continue
        }
        if(owned?.on==true && wanted)delegated+="$date/$t"
        if((owned?.on==true)!=wanted)changes+=Change(t,date,shift,wanted,owned==null)
    }
    return Diff(changes.sortedBy{it.enable},blocked,delegated)
}
fun safeWindow(changes:List<Change>,now:LocalDateTime)=changes.all{
    val delta=Duration.between(now,now.toLocalDate().atStartOfDay().plusMinutes(it.minute.toLong())).seconds
    kotlin.math.abs(delta) in 91L..86309L
}
