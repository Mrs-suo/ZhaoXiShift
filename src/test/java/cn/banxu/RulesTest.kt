package cn.banxu

import java.time.LocalDate
import org.junit.Test
import org.junit.Assert.*
import cn.banxu.Shift.*

class RulesTest {
    @Test fun lockTransitionInvalidatesStaleFallback(){
        val gate=DisplayGate(true)
        assertFalse(gate.ready(1199,true))
        assertFalse(gate.ready(1200,false))
        assertFalse(gate.ready(1949,false))
        assertTrue(gate.ready(1950,false))
        assertFalse(gate.ready(4800,false))
        assertFalse(gate.ready(4900,true))
        assertTrue(gate.ready(6100,true))
        assertFalse(gate.ready(7000,true))
    }
    @Test fun stableDisplayGivesSystemFirstChance(){
        val open=DisplayGate(false)
        assertFalse(open.ready(4499,false))
        assertTrue(open.ready(4500,false))
        assertFalse(open.ready(8000,false))
        val lock=DisplayGate(true)
        assertTrue(lock.ready(1200,true))
        assertFalse(lock.ready(3000,true))
    }
    @Test fun tracePersistenceAndExportAreBounded(){
        val saved=(1..105).fold(""){prev,n->appendTrace(prev,"事件$n")}
        assertEquals(100,saved.lines().size)
        assertEquals("事件6",saved.lines().first())
        val restored=appendTrace(saved,"播放\r\n启动")
        assertEquals("播放 启动",restored.lines().last())
        val report=diagnosticText("测试机",listOf(Finding("权限","未开启")),restored)
        assertTrue(report.contains("权限  未开启"))
        assertTrue(report.contains("事件105"))
        assertFalse(report.contains("事件6\n"))
        assertTrue(diagnosticText("测试机",emptyList(),"").contains("暂无记录"))
    }
    @Test fun oppoOnlyUsesOptionalDisplayForAnUnshownAlarm(){
        assertEquals(Phone.OPPO,phoneFor(" OPPO ","BBK","PHZ"))
        assertEquals(Phone.OPPO,phoneFor("unknown","Oppo","PHZ"))
        assertEquals(Phone.OTHER,phoneFor("unknown","unknown","NotOPPO"))
        fun route(locked:Boolean=false,full:Boolean=true,overlay:Boolean=true,shown:Boolean=false,
                  high:Boolean=true,phone:Phone=Phone.OPPO)=presentation(phone,overlay,full,locked,shown,high)
        assertEquals(Presentation.CARD,route())
        assertEquals(Presentation.LOCK_SCREEN,route(locked=true))
        assertEquals(Presentation.SYSTEM,route(locked=true,full=false))
        assertEquals(Presentation.SYSTEM,route(overlay=false))
        assertEquals(Presentation.SYSTEM,route(locked=true,shown=true))
        assertEquals(Presentation.SYSTEM,route(high=false))
        assertEquals(Presentation.SYSTEM,route(phone=Phone.VIVO))
    }
    @Test fun summaryUsesActualShiftWindow(){
        val full=d.plusDays(1)
        assertEquals(full.atStartOfDay() to full.plusDays(1).atTime(9,0),p.shiftWindow(full))
        assertNull(p.shiftWindow(full.plusDays(1)))
        assertEquals(full.plusDays(1).atStartOfDay(),p.withRotation(0,Rotation("全天",listOf(FULL),d)).shiftWindow(full)!!.second)
        val changed=p.copy(hours=mapOf(PM to (810 to 1260)))
        assertEquals(d.atTime(13,30) to d.atTime(21,0),changed.shiftWindow(d))
        assertEquals("00:00:00",remainingTime(d.atTime(14,1),d.atTime(14,0)))
    }
    @Test fun countdownTicksAcrossShiftStart(){
        val day=LocalDate.of(2026,12,18)
        val plan=Plan(anchor=day)
        assertEquals("距上班  00:00:02",plan.countdown(day.atTime(13,59,58,500000000)))
        assertEquals("距上班  00:00:01",plan.countdown(day.atTime(13,59,59)))
        assertEquals("距下班  08:00:00",plan.countdown(day.atTime(14,0)))
    }
    @Test fun widgetPeriods(){
        val sunday=LocalDate.of(2026,5,31)
        val month=WidgetPeriod.MONTH.days(sunday,true)
        assertEquals(35,month.size) // May starts on Friday and ends on Sunday.
        assertEquals(sunday,month.last())
        assertEquals(42,WidgetPeriod.MONTH.days(sunday,false).size)
        val week=WidgetPeriod.WEEK.days(d,true)
        assertEquals(7,week.size)
        assertEquals(LocalDate.of(2026,12,28),week.first())
        val both=WidgetPeriod.TWO_WEEKS.days(d,true)
        assertEquals(week,both.take(7))
        assertEquals(14,both.size)
        assertEquals(LocalDate.of(2027,1,10),both.last())
        assertEquals(WidgetPeriod.MONTH,WidgetPeriod.TWO_WEEKS.next(1))
        assertEquals(WidgetPeriod.TWO_WEEKS,WidgetPeriod.MONTH.next(-1))
    }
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
    @Test fun customPeriodFollowsSelectedDayAndRestoresGroups(){
        val custom=p.withRotation(0,Rotation("做一休二",listOf(FULL,REST,REST),d.minusDays(1)))
        assertEquals(listOf(FULL),custom.groups)
        assertEquals(1,custom.index(d))
        assertEquals(FULL,custom.shift(d.minusDays(1)))
        assertEquals(FULL,custom.shift(d.plusDays(2)))
        assertFalse(custom.handover(d))
        assertEquals("距上班" to d.plusDays(2).atStartOfDay(),custom.boundary(d.atStartOfDay()))
        assertTrue(custom.upcoming(d.atStartOfDay()).all{it.bell.shift==FULL})
        val override=custom.copy(overrides=mapOf(d to PM))
        assertTrue(override.events(d).isEmpty())
        assertFalse(BellRetry(p.events(d).single().key,d.atTime(6,20).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()).valid(override))
        val morning=custom.withRotation(1,Rotation("只上上午",listOf(AM),d))
        assertEquals(listOf(AM),morning.groups)
        assertEquals(2,morning.events(d).size)
        assertEquals(custom,morning.copy(rotations=morning.rotations.take(1),active=0))
        val restored=Plan.decode(morning.encode())
        assertEquals(morning,restored)
        assertEquals(p.upcoming(d.atStartOfDay()),restored.copy(active=-1).upcoming(d.atStartOfDay()))
    }
    @Test fun sparseAndAllRestRotations(){
        val custom=p.withRotation(0,Rotation("长周期",List(14){REST}+PM,d))
        val skip=custom.events(d.plusDays(14)).single()
        val adjusted=custom.copy(skips=setOf(skip.key),overrides=mapOf(d.plusDays(29) to REST))
        assertEquals(d.plusDays(44),adjusted.next(d.atStartOfDay())!!.date)
        assertEquals(d.plusDays(44).atTime(14,0),adjusted.boundary(d.plusDays(15).atStartOfDay())!!.second)
        val off=p.withRotation(0,Rotation("假期",listOf(REST),d))
        assertTrue(off.groups.isEmpty())
        assertTrue(off.upcoming(d.atStartOfDay()).isEmpty())
        assertNull(off.boundary(d.atStartOfDay()))
        assertEquals("暂无上班安排",off.countdown(d.atStartOfDay()))
        assertEquals(d.plusDays(50).atTime(7,0),off.copy(overrides=mapOf(d.plusDays(50) to AM)).boundary(d.atStartOfDay())!!.second)
    }
    @Test fun legacyBackupAndInvalidRotations(){
        val old=org.json.JSONObject(p.encode()).apply{put("version",1);remove("rotations");remove("active")}
        assertEquals(p,Plan.decode(old.toString()))
        assertTrue(runCatching{Plan.decode(org.json.JSONObject(p.encode()).put("active",3).toString())}.isFailure)
        assertTrue(runCatching{Rotation("空",emptyList(),d)}.isFailure)
        val a=Rotation("早班",listOf(AM,REST),d)
        assertTrue(runCatching{p.withRotation(0,a).withRotation(1,a)}.isFailure)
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
