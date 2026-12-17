package cn.banxu

import java.time.LocalDate

enum class WidgetPeriod(val title:String) {
    MONTH("月历"), WEEK("周历"), TWO_WEEKS("双周历");

    fun next(step:Int)=entries[Math.floorMod(ordinal+step,entries.size)]

    fun days(today:LocalDate,monday:Boolean):List<LocalDate>{
        val first=if(this==MONTH) today.withDayOfMonth(1) else today
        val start=first.weekStart(monday)
        val rows=when(this){
            WEEK->1
            TWO_WEEKS->2
            MONTH->((first.toEpochDay()-start.toEpochDay()).toInt()+today.lengthOfMonth()+6)/7
        }
        return List(rows*7){start.plusDays(it.toLong())}
    }
}

private fun LocalDate.weekStart(monday:Boolean)=minusDays(((dayOfWeek.value-(if(monday)1 else 0))%7).toLong())
fun LocalDate.gridStart(monday:Boolean)=withDayOfMonth(1).weekStart(monday)
