package cn.banxu

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class AlarmGuardTest {
    private val day=LocalDate.of(2026,12,18)
    private val bell=Bell(Shift.AM,720)
    private val plan=Plan(anchor=day.minusDays(5),bells=listOf(bell))
    private val event=plan.events(day).single()
    private val work=Deadline(FIRE,event.key,100_000L)
    private val check=Deadline(PROBE,"50000",50_000L)
    private val retry=Deadline(RETRY,event.key,90_000L)

    @Test fun noServiceWhenDisabledEmptyOrPermissionLost(){
        assertNull(guardDeadline(false,true,listOf(work),0))
        assertNull(guardDeadline(true,false,listOf(work),0))
        assertNull(guardDeadline(true,true,emptyList(),0))
    }
    @Test fun cancelledProbeAndRetryLeaveNextWorkAlarm(){
        assertEquals(check,guardDeadline(true,true,listOf(work,check,retry),0))
        assertEquals(retry,guardDeadline(true,true,listOf(work,retry),0))
        assertEquals(work,guardDeadline(true,true,listOf(work),0))
    }
    @Test fun systemReceivesFirstChanceThenGuardChecks(){
        assertEquals(1000L,work.waitMs(work.at))
        assertEquals(1L,work.waitMs(work.at+999))
        assertEquals(0L,work.waitMs(work.at+1000))
        assertFalse(check.expired(check.at+29999))
        assertTrue(check.expired(check.at+30000))
        assertFalse(retry.expired(retry.at+59999))
        assertTrue(work.expired(work.at+60000))
    }
    @Test fun afterSleepDoNotLoseNewAlarmToExpiredProbe(){
        assertEquals(work,guardDeadline(true,true,listOf(check,work),104739))
        assertEquals(work,guardDeadline(true,true,listOf(retry,work),104739))
    }
    @Test fun overdueWorkIsDiagnosedWithoutPlaybackBeforeAdvancing(){
        val tomorrow=work.copy(at=work.at+86_400_000L)
        val expired=guardDeadline(true,true,listOf(tomorrow,work),work.at+99_702L)!!
        assertEquals(work,expired)
        assertTrue(expired.expired(work.at+99_702L))
        assertNull(dueWork(plan.events(day),expired.key,null,event.time.plusSeconds(99)))
    }
    @Test fun colorOsDelayStillRingsOnceRegardlessOfDeliveryOrder(){
        val late=event.time.plusNanos(4_739_000_000L)
        assertEquals(event,dueWork(plan.events(day),event.key,null,late))
        assertNull(dueWork(plan.events(day),event.key,event.key,late.plusSeconds(1)))
        assertNull(dueWork(plan.events(day),event.key,null,event.time.minusSeconds(1)))
        assertNull(dueWork(plan.events(day),event.key,null,event.time.plusMinutes(1)))
    }
    @Test fun staleFallbackRespectsChangedSchedule(){
        listOf(plan.copy(overrides=mapOf(day to Shift.REST)),plan.copy(overrides=mapOf(day to Shift.PM)),
            plan.copy(skips=setOf(event.key)),plan.copy(bells=listOf(bell.copy(enabled=false))),
            plan.copy(bells=emptyList()),plan.copy(bells=listOf(bell.copy(minute=725)))).forEach{
            assertNull(dueWork(it.events(day),event.key,null,event.time.plusSeconds(2)))
        }
    }
}
