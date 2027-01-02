package ma.assas.core

import ma.assas.core.rules.Gate
import ma.assas.core.rules.GateDecision
import ma.assas.core.security.Pin
import ma.assas.core.state.AssasState
import ma.assas.core.state.Bedtime
import ma.assas.core.state.PinResult
import ma.assas.core.state.Rules
import ma.assas.core.state.grantExtra
import ma.assas.core.state.grantUnlock
import ma.assas.core.state.tryPin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BedtimeTest {

    private val now = 1_000_000L
    private val night = Bedtime(enabled = true, fromMinute = 21 * 60, toMinute = 7 * 60)
    private val ready = AssasState(onboarded = true, lockedPackages = setOf("game"), rules = Rules(bedtime = night))

    private fun at(hour: Int, minute: Int = 0) = hour * 60 + minute

    private fun decide(state: AssasState, minute: Int, pkg: String = "game") =
        Gate.decide(state, pkg, now, "2026-12-30", minute, "ma.assas.app", setOf("settings"), setOf("phone"))

    @Test
    fun `the night goes over midnight and ends in the morning`() {
        assertFalse(night.covers(at(20, 59)))
        assertTrue(night.covers(at(21)))
        assertTrue(night.covers(at(0)))
        assertTrue(night.covers(at(6, 59)))
        assertFalse(night.covers(at(7)))
    }

    @Test
    fun `a rest in the afternoon stays inside one day`() {
        val nap = Bedtime(enabled = true, fromMinute = at(13), toMinute = at(15))
        assertFalse(nap.covers(at(12, 59)))
        assertTrue(nap.covers(at(14)))
        assertFalse(nap.covers(at(15)))
        assertFalse(nap.covers(at(2)))
    }

    @Test
    fun `no bedtime when it is off or has no length`() {
        assertFalse(night.copy(enabled = false).covers(at(23)))
        assertFalse(night.copy(toMinute = night.fromMinute).covers(night.fromMinute))
    }

    @Test
    fun `at night a locked app stays closed, also with earned minutes left`() {
        val earned = ready.grantUnlock("2026-12-30", now)
        assertEquals(GateDecision.BEDTIME, decide(ready, at(22)))
        assertEquals(GateDecision.BEDTIME, decide(earned, at(22)))
        assertEquals(GateDecision.ALLOW, decide(earned, at(19)))
        assertEquals(GateDecision.ASK_QUESTIONS, decide(ready, at(7)))
    }

    @Test
    fun `other apps and the settings do not know the night`() {
        assertEquals(GateDecision.ALLOW, decide(ready, at(23), "phone"))
        assertEquals(GateDecision.REQUIRE_PIN, decide(ready, at(23), "settings"))
    }

    @Test
    fun `the guard wakes up when the night begins or the minutes end, whichever is first`() {
        val minute = 60_000L
        assertEquals(30 * minute, Gate.msUntilChange(ready, now, at(20, 30) * minute))
        assertEquals(15 * minute, Gate.msUntilChange(ready.grantUnlock("2026-12-30", now), now, at(20, 30) * minute))
        assertEquals(5 * minute, Gate.msUntilChange(ready.grantUnlock("2026-12-30", now), now, at(20, 55) * minute))
        assertEquals(23 * 60 * minute, Gate.msUntilChange(ready, now, at(22) * minute))
        assertNull(Gate.msUntilChange(ready.copy(rules = Rules()), now, at(20) * minute))
    }

    @Test
    fun `minutes from a parent open the door at night and after the limit, and count apart`() {
        val minute = 60_000L
        val spent = ready.copy(rules = ready.rules.copy(minutesPerUnlock = 15, dailyCapMinutes = 15)).grantUnlock("2026-12-30", now - 20 * minute)
        assertEquals(GateDecision.DAILY_CAP_REACHED, decide(spent, at(19)))
        val given = spent.grantExtra("2026-12-30", 30, now)
        assertEquals(GateDecision.ALLOW, decide(given, at(19)))
        assertEquals(GateDecision.ALLOW, decide(given, at(22)))
        assertEquals(15, given.today.earnedMinutes)
        assertEquals(30, given.today.extraMinutes)
        assertEquals(30 * minute, Gate.msUntilChange(given, now, at(12) * minute))
    }

    @Test
    fun `the code typed at a door does not open the settings`() {
        val (atDoor, ok) = ready.copy(pin = Pin.create("4821")).tryPin("4821", now, openSession = false)
        assertEquals(PinResult.Ok, ok)
        assertEquals(GateDecision.REQUIRE_PIN, decide(atDoor, at(12), "settings"))
    }

    @Test
    fun `hours outside the clock are brought back into it`() {
        val odd = Rules(bedtime = Bedtime(true, fromMinute = 25 * 60, toMinute = -30)).normalized().bedtime
        assertEquals(at(1), odd.fromMinute)
        assertEquals(at(23, 30), odd.toMinute)
    }
}
