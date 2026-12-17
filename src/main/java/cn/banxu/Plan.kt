package cn.banxu

import java.time.*

import org.json.*

enum class Shift(val title:String, val start:Int, val end:Int) {
    AM("上午班",420,840), PM("下午班",840,1320), FULL("全天班",0,1440), REST("休息",0,0)
}
val work = Shift.entries.take(3)
val week = "一二三四五六日"
fun Int.hm() = "%02d:%02d".format(java.util.Locale.ROOT,this/60,this%60)
fun LocalDate.label() = "${monthValue}月${dayOfMonth}日  周${week[dayOfWeek.value-1]}"
data class Bell(val shift:Shift,val minute:Int,val enabled:Boolean=true,val note:String="")
data class Event(val date:LocalDate,val bell:Bell) {
    val key get() = "$date/${bell.shift}/${bell.minute}"
    val time get() = date.atStartOfDay().plusMinutes(bell.minute.toLong())
}
const val RING_DURATION_MS=30_000L
const val RETRY_DELAY_MS=600_000L

data class BellRetry(val source:String,val at:Long){
    val time get()=LocalDateTime.ofInstant(Instant.ofEpochMilli(at),ZoneId.systemDefault())
    val shift get()=Shift.valueOf(source.split('/')[1])
    fun valid(plan:Plan?):Boolean{
        val day=time.toLocalDate()
        if(!source.startsWith("$day/"))return false
        if(plan==null)return true // Direct Boot uses previously validated events.
        val events=plan.events(day)
        return events.any{it.key==source} && events.none{
            kotlin.math.abs(Duration.between(it.time,time).toMillis())<RING_DURATION_MS
        }
    }
    fun due(now:Long)=now>=at && now-at<60_000L
}
fun manualRetry(source:String?,now:Long)=source?.let{BellRetry(it,now+RETRY_DELAY_MS)}
fun afterTimeout(source:String?,retry:Boolean,now:Long):BellRetry? =
    if(retry)null else manualRetry(source,now)

data class Plan(
    val anchor:LocalDate?=null, // first afternoon day, may be five days before current block
    val overrides:Map<LocalDate,Shift> = emptyMap(),
    val notes:Map<LocalDate,String> = emptyMap(),
    val hours:Map<Shift,Pair<Int,Int>> = emptyMap(),
    val bells:List<Bell> = emptyList(),
    val muted:Set<Shift> = emptySet(),
    val skips:Set<String> = emptySet(),
    val monday:Boolean=true
) {
    fun individualSwitches()=if(muted.isEmpty())this else copy(
        bells=bells.map{if(it.shift in muted)it.copy(enabled=false) else it},muted=emptySet())
    fun upcoming(now:LocalDateTime,count:Int=8):List<Event> = buildList {
        var cursor=now
        repeat(count){
            val event=next(cursor)?:return@buildList
            add(event)
            cursor=event.time
        }
    }
    fun index(d:LocalDate)=Math.floorMod(d.toEpochDay()-requireNotNull(anchor).toEpochDay(),10L).toInt()
    fun base(d:LocalDate)=when(index(d)){0->Shift.PM;1,6->Shift.FULL;5->Shift.AM;else->Shift.REST}
    fun shift(d:LocalDate)=overrides[d]?:base(d)
    fun handover(d:LocalDate)=index(d)%5==2 && d !in overrides && shift(d.minusDays(1))==Shift.FULL
    fun hours(s:Shift)=hours[s] ?: (s.start to s.end)
    fun range(s:Shift)=if(s==Shift.REST) "全天休息" else hours(s).let{"${it.first.hm()} – ${it.second.hm()}"}
    fun withBell(old:Bell?,bell:Bell):Plan {
        require(bells.none{it!=old && it.shift==bell.shift && it.minute==bell.minute})
        val moved=old!=null && (old.shift!=bell.shift || old.minute!=bell.minute)
        val kept=if(moved && old!=null) skips.filterNot{it.endsWith("/${old.shift}/${old.minute}")}.toSet() else skips
        return copy(bells=bells.filterNot{it==old}+bell,skips=kept)
    }
    fun events(d:LocalDate):List<Event> {
        if(anchor==null)return emptyList()
        val s=shift(d)
        if(s==Shift.REST || s in muted)return emptyList()
        return bells.filter{it.enabled && it.shift==s}.sortedBy{it.minute}.map{Event(d,it)}.filterNot{it.key in skips}
    }
    fun next(now:LocalDateTime,delegated:Set<String> = emptySet()):Event? {
        if(anchor==null || bells.none{it.enabled && it.shift !in muted})return null
        // Every active group occurs within ten days unless an exception suppresses it.
        for(i in 0L..10L*(overrides.size+skips.size+delegated.size+1)){
            events(now.toLocalDate().plusDays(i)).firstOrNull{it.time>now && "${it.date}/${it.bell.minute}" !in delegated}?.let{return it}
        }
        return null
    }
    fun boundary(now:LocalDateTime):Pair<String,LocalDateTime> {
        val day=now.toLocalDate()
        for(i in 0L..overrides.size+10L){
            val date=day.plusDays(i)
            val s=shift(date)
            if(handover(date) && now<date.atTime(9,0))return "距下班" to date.atTime(9,0)
            if(s==Shift.REST) continue
            val (a,b)=hours(s)
            val begin=date.atStartOfDay().plusMinutes(a.toLong())
            val end=if(s==Shift.FULL && b==1440 && handover(date.plusDays(1)))date.plusDays(1).atTime(9,0) else date.atStartOfDay().plusMinutes(b.toLong())
            if(now>=end)continue
            val before=now<begin
            return if(before)"距上班" to begin else "距下班" to end
        }
        error("无有效班次")
    }
    fun countdown(now:LocalDateTime):String {
        val (label,at)=boundary(now)
        val min=(Duration.between(now,at).seconds+59)/60
        return label+"  "+(if(min>=1440)"${min/1440}天 " else "")+(min%1440).toInt().hm()
    }
    fun encode()=JSONObject().apply{
        put("version",1); put("anchor",requireNotNull(anchor).toString()); put("monday",monday)
        put("overrides",JSONObject().apply{overrides.forEach{(d,s)->put(d.toString(),s.name)}})
        put("notes",JSONObject().apply{notes.forEach{(d,n)->put(d.toString(),n)}})
        put("hours",JSONObject().apply{hours.forEach{(s,h)->put(s.name,JSONArray(listOf(h.first,h.second)))}})
        put("bells",JSONArray().apply{bells.forEach{put(JSONArray(listOf(it.shift.name,it.minute,it.enabled,it.note)))}})
        put("muted",JSONArray(muted.map{it.name}));put("skips",JSONArray(skips.toList()))
    }.toString()
    companion object {
        fun decode(raw:String):Plan {
            val j=JSONObject(raw)
            require(j.getInt("version")==1)
            fun array(a:JSONArray)=(0 until a.length()).toList()
            fun group(n:String)=Shift.valueOf(n).also{require(it in work)}
            fun date(n:String)=LocalDate.parse(n).also{require(it.year in 1900..2200)}
            val o=j.getJSONObject("overrides")
            val n=j.getJSONObject("notes")
            val h=j.getJSONObject("hours")
            val b=j.getJSONArray("bells")
            val m=j.getJSONArray("muted")
            val x=j.getJSONArray("skips")
            val items=array(b).map{b.getJSONArray(it)}.map{Bell(group(it.getString(0)),it.getInt(1).also{v->require(v in 0..1439)},it.getBoolean(2),it.optString(3,"").take(50))}
            require(items.distinctBy{it.shift to it.minute}.size==items.size)
            return Plan(date(j.getString("anchor")),o.keys().asSequence().associate{date(it) to Shift.valueOf(o.getString(it))},
                n.keys().asSequence().associate{date(it) to n.getString(it)},h.keys().asSequence().associate{
                    val v=h.getJSONArray(it);val a=v.getInt(0);val z=v.getInt(1)
                    require(a in 0..1439 && z in a+1..1440)
                    group(it) to (a to z)
                }, items,array(m).map{group(m.getString(it))}.toSet(),array(x).map{x.getString(it)}.toSet(),j.getBoolean("monday"))
        }
    }
}
