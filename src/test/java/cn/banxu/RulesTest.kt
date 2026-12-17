package cn.banxu

import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.*
import cn.banxu.Shift.*

class RulesTest {
    val d=LocalDate.of(2026,12,31)
    val p=Plan(anchor=d,bells=listOf(Bell(AM,370),Bell(PM,370),Bell(AM,375),Bell(FULL,0)))
    @Test fun singleRetryAfterTimeout(){
        val first=p.events(d).single()
        val start=first.time.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val retry=afterTimeout(first.key,false,start+RING_DURATION_MS)!!
        assertEquals(start+630000L,retry.at)
        assertFalse(retry.due(retry.at-1))
        assertTrue(retry.due(retry.at))
        assertFalse(retry.due(retry.at+60000))
        assertNull(afterTimeout(first.key,true,retry.at+RING_DURATION_MS))
        assertNull(afterTimeout(null,false,start))
        assertTrue(retry.valid(p))
        assertFalse(retry.valid(p.copy(overrides=mapOf(d to REST))))
        assertFalse(retry.valid(p.copy(bells=emptyList())))
        assertFalse(retry.valid(p.copy(skips=setOf(first.key))))
        assertFalse(retry.valid(p.copy(bells=listOf(first.bell.copy(enabled=false)))))
        assertFalse(retry.copy(at=start+86400000).valid(p))
        assertFalse(retry.copy(at=start+5000).valid(p))
    }
    @Test fun startupLockSteps(){
        val both=AlarmAccess(true,true,false,false,true)
        assertEquals(listOf("全屏提醒","锁屏显示与后台弹窗"),both.missing)
        assertEquals(listOf("锁屏显示与后台弹窗"),both.copy(full=true).missing)
        assertTrue(both.copy(full=true,mi=true).missing.isEmpty())
        assertTrue(both.copy(full=true,mi=null).missing.isEmpty())
        assertTrue(both.copy(full=true,xiaomi=false).missing.isEmpty())
    }
    @Test fun manualSnoozeStartsAtTap(){
        val alarm=p.events(d).single()
        val tap=alarm.time.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()+8500L
        val item=manualRetry(alarm.key,tap)!!
        assertEquals(tap+600000L,item.at)
        assertTrue(item.valid(p))
        assertNull(manualRetry(null,tap))
        assertFalse(item.valid(p.copy(bells=emptyList())))
        assertFalse(item.valid(p.copy(overrides=mapOf(d to REST))))
        assertNull(afterTimeout(item.source,true,item.at+30000L))
        assertEquals(item.at+600000L,manualRetry(item.source,item.at)!!.at)
    }
    @Test fun alarmAccessGuide(){
        val mi=AlarmAccess(false,false,false,false,true)
        assertEquals(4,mi.missing.size)
        assertEquals(listOf("闹钟通知","精确闹钟"),mi.copy(full=true,mi=true).missing)
        assertTrue(mi.copy(notify=true,precise=true,full=true,mi=null).missing.isEmpty())
        assertEquals(3,mi.copy(xiaomi=false).missing.size)
    }
    @Test fun brandRouting(){
        assertEquals(Phone.IQOO,phoneFor("iQOO","vivo","V2301A"))
        assertEquals(Phone.IQOO,phoneFor("vivo","vivo","iQOO 13"))
        assertEquals(Phone.VIVO,phoneFor("VIVO","BBK","V2401"))
        assertEquals(Phone.VIVO,phoneFor("unknown","vivo","X200"))
        assertEquals(Phone.REDMI,phoneFor("Redmi","Xiaomi","K80"))
        assertEquals(Phone.MI,phoneFor("POCO","xiaomi","X7"))
        assertEquals(Phone.MI,phoneFor("XIAOMI","Xiaomi","15"))
        assertEquals(Phone.OTHER,phoneFor("other","other","NotVivo"))
    }
    @Test fun cancelledOrLateProbeCannotRing(){
        val now=100000L
        val at=now+PROBE_DELAY
        assertEquals(160000L,at)
        assertFalse(probeDue(at,at,at-1))
        assertTrue(probeDue(at,at,at))
        assertFalse(probeDue(0,at,at))
        assertFalse(probeDue(at+5000,at,at+5000))
        assertFalse(probeDue(at,at,at+30000))
        assertNull(afterTimeout(null,false,at+PROBE_LENGTH))
        assertEquals(15000L,PROBE_LENGTH)
    }
    @Test fun normalAlarmsTakePrecedence(){
        val at=500000L
        assertTrue(probeClashes(at,listOf(at-29999)))
        assertTrue(probeClashes(at,listOf(at)))
        assertTrue(probeClashes(at,listOf(at+44000)))
        assertFalse(probeClashes(at,listOf(at-31000,at+60000)))
        assertFalse(probeClashes(at,emptyList()))
    }
    @Test fun systemConfirmationIsSpecificToThisAppAndTime(){
        val times=listOf(75L,90L,5L,30L)
        assertEquals(Booking(30L,true),nextBooking(times,20L,30L,true))
        assertEquals(Booking(30L,false),nextBooking(times,20L,30L,false))
        assertEquals(Booking(30L,false),nextBooking(times,20L,22L,false))
        assertEquals(Booking(30L,false),nextBooking(times,20L,null,false))
        assertEquals(Booking(75L,false),nextBooking(times,30L,90L,true))
        assertNull(nextBooking(times,100L,110L,true))
        assertNull(nextBooking(emptyList(),0L,20L,false))
        assertEquals("检查通知",AlarmAccess(true,true,true,null,false,true).summary)
    }
    @Test fun cycle(){
        val order=listOf(PM,FULL,REST,REST,REST,AM,FULL,REST,REST,REST)
        for(i in -800..800)assertEquals(order[Math.floorMod(i,10)],p.shift(d.plusDays(i.toLong())))
    }
    @Test fun groups(){
        assertEquals(listOf(PM),p.events(d).map{it.bell.shift})
        for(i in 2L..4L)assertTrue(p.events(d.plusDays(i)).isEmpty())
        assertEquals("休息",p.shift(d.plusDays(2)).title)
        assertEquals("距下班" to d.plusDays(2).atTime(9,0),p.boundary(d.plusDays(1).atTime(15,0)))
        assertEquals("距上班" to d.plusDays(5).atTime(7,0),p.boundary(d.plusDays(2).atTime(9,0)))
        val day=d.plusDays(5)
        val a=p.events(day)
        assertEquals(listOf(370,375),a.map{it.bell.minute})
        assertEquals(a[1],p.copy(skips=setOf(a.first().key)).next(day.atStartOfDay()))
        assertEquals(a[1],p.next(day.atTime(6,10)))
        assertEquals(d.plusDays(6),p.next(day.atTime(6,15))!!.date)
        assertTrue(p.copy(muted=setOf(AM)).events(day).isEmpty())
        assertEquals(0,p.next(d.atTime(23,59))!!.bell.minute)
    }
    @Test fun linkedClockMatchesActualDate(){
        val today=d.plusDays(4)
        val now=today.atTime(10,30)
        val prefix="班序·test"
        val original=ClockRow(370,true,false)
        val a=ClockRow(370,true,true,tagFor(prefix,370))
        val b=ClockRow(375,true,true,tagFor(prefix,375))
        val first=preview(p,emptyList(),prefix,now)
        assertEquals(listOf(370,375),first.changes.map{it.minute})
        assertTrue(first.changes.all{it.create && it.date==today.plusDays(1)})
        assertTrue(preview(p,listOf(original),prefix,now).blocked.contains(370))
        val done=preview(p,listOf(a,b),prefix,now)
        assertTrue(done.changes.isEmpty())
        assertEquals(d.plusDays(6),p.next(now,done.delegated)!!.date)
        val rest=p.copy(overrides=mapOf(today.plusDays(1) to REST))
        assertEquals(2,preview(rest,listOf(a,b),prefix,now).changes.count{!it.enable})
        val edited=p.copy(bells=listOf(Bell(AM,390)))
        val change=preview(edited,listOf(a),prefix,now).changes
        assertEquals(listOf(false,true),change.map{it.enable})
        assertEquals(listOf(370,390),change.map{it.minute})
        assertTrue(preview(p.copy(bells=emptyList()),listOf(original.copy(on=true)),prefix,now).changes.isEmpty())
        assertTrue(preview(p,listOf(a,a),prefix,now).blocked.contains(370))
        assertFalse(safeWindow(first.changes,today.atTime(6,9)))
        assertTrue(safeWindow(first.changes,now))
    }
    @Test fun beijingDaylight(){
        val summer=beijingSun(LocalDate.of(2026,6,21))
        val winter=beijingSun(LocalDate.of(2026,12,21))
        assertTrue(summer.rise in 280..295 && summer.set in 1180..1205)
        assertTrue(winter.rise in 445..460 && winter.set in 1000..1020)
        for(i in 0L..365L){
            val sun=beijingSun(LocalDate.of(2028,1,1).plusDays(i))
            val midnight=java.time.LocalTime.MIDNIGHT
            assertTrue(sun.darkAt(midnight.plusMinutes(sun.rise-1L)))
            assertFalse(sun.darkAt(midnight.plusMinutes(sun.rise.toLong())))
            assertFalse(sun.darkAt(midnight.plusMinutes(sun.set-1L)))
            assertTrue(sun.darkAt(midnight.plusMinutes(sun.set.toLong())))
        }
    }
    @Test fun editingAlarm(){
        val a=p.bells.first()
        val skipped=p.copy(skips=setOf(p.events(d.plusDays(5)).first().key))
        val noted=skipped.withBell(a,a.copy(note="出门"))
        assertEquals(skipped.skips,noted.skips)
        assertEquals(noted,Plan.decode(noted.encode()))
        assertTrue(noted.withBell(noted.bells.last(),Bell(FULL,123)).skips.isEmpty())
        assertTrue(runCatching{p.withBell(a,p.bells[1])}.isFailure)
        assertEquals(375,p.withBell(a,a.copy(enabled=false)).next(d.plusDays(5).atStartOfDay())!!.bell.minute)
    }
    @Test fun queuedAlarmsAndLegacyMute(){
        val batch=p.upcoming(d.atStartOfDay())
        assertEquals(8,batch.distinctBy{it.key}.size)
        assertTrue(batch.zipWithNext().all{(a,b)->a.time<b.time})
        val skip=p.copy(skips=setOf(batch.first().key))
        assertEquals(batch[1],skip.upcoming(d.atStartOfDay()).first())
        val muted=p.copy(muted=setOf(AM))
        val migrated=muted.individualSwitches()
        assertEquals(muted.upcoming(d.atStartOfDay()),migrated.upcoming(d.atStartOfDay()))
        assertTrue(migrated.bells.filter{it.shift==AM}.all{!it.enabled})
        assertTrue(migrated.muted.isEmpty())
        assertTrue(p.copy(bells=emptyList()).upcoming(d.atStartOfDay()).isEmpty())
    }
    @Test fun restore(){
        val v=p.copy(overrides=mapOf(d to REST),notes=mapOf(d to "临时"),hours=mapOf(AM to (430 to 800)),skips=setOf(p.events(d).first().key),muted=setOf(PM))
        assertTrue(v.events(d).isEmpty())
        assertEquals(FULL,v.shift(d.plusDays(1)))
        assertEquals(v,Plan.decode(v.encode()))
        assertTrue(runCatching{Plan.decode(v.encode().replace("370","1800"))}.isFailure)
    }
}
