package ma.assas.core

import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import ma.assas.core.rules.Gate
import ma.assas.core.rules.GateDecision
import ma.assas.core.security.Pin
import ma.assas.core.security.PinLockout
import ma.assas.core.security.PinRecord
import ma.assas.core.security.RescueCode
import ma.assas.core.state.AssasState
import ma.assas.core.state.DayLog
import ma.assas.core.state.PinResult
import ma.assas.core.state.Rules
import ma.assas.core.state.grantUnlock
import ma.assas.core.state.onDay
import ma.assas.core.state.onInstalled
import ma.assas.core.state.onRemoved
import ma.assas.core.state.recordAnswer
import ma.assas.core.state.settleNew
import ma.assas.core.state.tryPin
import ma.assas.core.state.tryRescue
import ma.assas.core.state.week
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GateAndStateTest {

    private val own = "ma.assas.app"
    private val settings = setOf("com.android.settings")
    private val neverLocked = setOf("com.google.android.dialer", "com.android.launcher3")
    private val tiktok = "com.zhiliaoapp.musically"
    private val day = "2026-12-30"
    private val now = 1_000_000L

    private val ready = AssasState(onboarded = true, lockedPackages = setOf(tiktok))

    private val noon = 12 * 60

    private fun decide(state: AssasState, pkg: String, at: Long = now, date: String = day, minute: Int = noon) =
        Gate.decide(state, pkg, at, date, minute, own, settings, neverLocked)

    @Test
    fun `nothing is locked before setup or when switched off`() {
        assertEquals(GateDecision.ALLOW, decide(AssasState(lockedPackages = setOf(tiktok)), tiktok))
        assertEquals(GateDecision.ALLOW, decide(ready.copy(enabled = false), tiktok))
        assertEquals(GateDecision.ALLOW, decide(ready.copy(enabled = false), "com.android.settings"))
    }

    @Test
    fun `a locked app asks questions and other apps stay free`() {
        assertEquals(GateDecision.ASK_QUESTIONS, decide(ready, tiktok))
        assertEquals(GateDecision.ALLOW, decide(ready, "com.whatsapp"))
        assertEquals(GateDecision.ALLOW, decide(ready, own))
    }

    @Test
    fun `an app installed later is locked until a parent decides`() {
        val game = "new.game"
        val installed = ready.onInstalled(game)
        assertEquals(GateDecision.ASK_QUESTIONS, decide(installed, game))
        assertEquals(listOf(game), installed.newPackages)

        val kept = installed.settleNew(game, locked = true)
        assertEquals(GateDecision.ASK_QUESTIONS, decide(kept, game))
        val freed = installed.settleNew(game, locked = false)
        assertEquals(GateDecision.ALLOW, decide(freed, game))
        assertTrue(kept.newPackages.isEmpty() && freed.newPackages.isEmpty())
        assertEquals(ready, installed.onRemoved(game))
    }

    @Test
    fun `new apps pass before the setup is done and when the parent wants it so`() {
        val setup = AssasState(lockedPackages = setOf(tiktok))
        assertEquals(setup, setup.onInstalled("new.game"))
        val open = ready.copy(lockNewApps = false)
        assertEquals(open, open.onInstalled("new.game"))
        assertEquals(ready, ready.onInstalled(tiktok))
    }

    @Test
    fun `the week has seven days, also the ones without play`() {
        val played = ready.copy(today = DayLog("2026-12-28", earnedMinutes = 30)).onDay("2026-12-31").copy(
            today = DayLog("2026-12-31", earnedMinutes = 15, extraMinutes = 15),
        )
        val week = played.week("2027-01-02")
        assertEquals("2026-12-27", week.first().date)
        assertEquals("2027-01-02", week.last().date)
        assertEquals(listOf(0, 30, 0, 0, 15, 0, 0), week.map { it.earnedMinutes })
        assertEquals(15, week[4].extraMinutes)
    }

    @Test
    fun `the phone and the home screen stay open even when they are on the list`() {
        val careless = ready.copy(lockedPackages = setOf(tiktok) + neverLocked)
        for (pkg in neverLocked) assertEquals(GateDecision.ALLOW, decide(careless, pkg))
        assertEquals(GateDecision.ASK_QUESTIONS, decide(careless, tiktok))
    }

    @Test
    fun `passing the quiz opens the app for the agreed minutes only`() {
        val opened = ready.grantUnlock(day, now)
        assertEquals(GateDecision.ALLOW, decide(opened, tiktok, at = now + 14 * 60_000L))
        assertEquals(GateDecision.ASK_QUESTIONS, decide(opened, tiktok, at = now + 15 * 60_000L))
        assertEquals(15, opened.today.earnedMinutes)
        assertEquals(1, opened.today.unlocks)
    }

    @Test
    fun `the daily cap stops new quizzes until the next day`() {
        var s = ready.copy(rules = Rules(minutesPerUnlock = 15, dailyCapMinutes = 30))
        s = s.grantUnlock(day, now).grantUnlock(day, now + 20 * 60_000L)
        val later = now + 60 * 60_000L
        assertEquals(GateDecision.DAILY_CAP_REACHED, decide(s, tiktok, at = later))
        assertEquals(GateDecision.ASK_QUESTIONS, decide(s, tiktok, at = later, date = "2026-12-31"))
    }

    @Test
    fun `a cap that is not a multiple of the unlock never goes over`() {
        var s = ready.copy(rules = Rules(minutesPerUnlock = 20, dailyCapMinutes = 50))
        s = s.grantUnlock(day, now).grantUnlock(day, now)
        assertEquals(40, s.today.earnedMinutes)
        assertFalse(s.canEarnMore())
    }

    @Test
    fun `settings need the parent PIN unless a parent just typed it`() {
        assertEquals(GateDecision.REQUIRE_PIN, decide(ready, "com.android.settings"))
        assertEquals(GateDecision.ALLOW, decide(ready.copy(protectSettings = false), "com.android.settings"))
        val withPin = ready.copy(pin = Pin.create("4821"))
        val (afterPin, result) = withPin.tryPin("4821", now)
        assertEquals(PinResult.Ok, result)
        assertEquals(GateDecision.ALLOW, decide(afterPin, "com.android.settings", at = now + 60_000L))
        assertEquals(
            GateDecision.REQUIRE_PIN,
            decide(afterPin, "com.android.settings", at = now + AssasState.PARENT_SESSION_MS),
        )
    }

    @Test
    fun `wrong PINs lock the pad and the wait grows`() {
        var s = ready.copy(pin = Pin.create("4821"))
        repeat(PinLockout.FREE_TRIES - 1) {
            val (next, r) = s.tryPin("0000", now)
            assertEquals(PinResult.Wrong, r)
            s = next
        }
        val (locked, r) = s.tryPin("0000", now)
        assertIs<PinResult.Locked>(r)
        assertEquals(now + PinLockout.BASE_LOCK_MS, r.untilMs)

        // Even the right PIN is refused while locked.
        assertIs<PinResult.Locked>(locked.tryPin("4821", now + 1_000).second)

        val (again, r2) = locked.tryPin("0000", r.untilMs)
        assertIs<PinResult.Locked>(r2)
        assertEquals(r.untilMs + 2 * PinLockout.BASE_LOCK_MS, r2.untilMs)

        val (ok, r3) = again.tryPin("4821", r2.untilMs)
        assertEquals(PinResult.Ok, r3)
        assertEquals(0, ok.pinFailures)
    }

    @Test
    fun `a rescue code is good for choosing a new PIN and opens nothing else`() {
        val digits = RescueCode.create()
        assertEquals(RescueCode.LENGTH, digits.length)
        val s = ready.copy(pin = Pin.create("4821"), rescue = PinRecord.of(digits))

        val (after, result) = s.tryRescue(digits, now)
        assertEquals(PinResult.Ok, result)
        assertFalse(after.isParentSession(now + 1))
        assertEquals(s.pin, after.pin, "the forgotten PIN stays until a new one is chosen")

        assertEquals(PinResult.Wrong, s.tryRescue("4821", now).second, "the PIN is not a rescue code")
        assertEquals(PinResult.Wrong, s.tryPin(digits, now).second, "and the other way round")
        assertEquals(PinResult.Wrong, s.copy(rescue = null).tryRescue(digits, now).second)
        assertFalse(digits in s.rescue.toString(), "only a hash is kept")
    }

    @Test
    fun `the rescue code is no way around the wait`() {
        val digits = RescueCode.create()
        var s = ready.copy(pin = Pin.create("4821"), rescue = PinRecord.of(digits))
        repeat(PinLockout.FREE_TRIES - 1) { s = s.tryPin("0000", now).first }
        val (locked, r) = s.tryRescue("00000000", now)
        assertIs<PinResult.Locked>(r)
        assertIs<PinResult.Locked>(locked.tryRescue(digits, now + 1_000).second)
        assertEquals(PinResult.Ok, locked.tryRescue(digits, r.untilMs).second)
    }

    @Test
    fun `PIN format and hashing`() {
        assertTrue(Pin.isValidFormat("1234"))
        assertTrue(Pin.isValidFormat("123456"))
        assertFalse(Pin.isValidFormat("123"))
        assertFalse(Pin.isValidFormat("1234567"))
        assertFalse(Pin.isValidFormat("12a4"))
        val record = Pin.create("9753")
        assertTrue(Pin.matches("9753", record))
        assertFalse(Pin.matches("9754", record))
        assertFalse(record.hash.contains("9753"))
        assertTrue(Pin.create("9753").hash != record.hash, "two records of one PIN must differ (salt)")
    }

    @Test
    fun `answers feed the report and mistakes are kept once`() {
        val q = Question("fr-1", Subject.FRENCH, "chien", listOf("كلب", "قط"), 0)
        var s = ready.recordAnswer(day, q, correct = false, nowMs = now)
        s = s.recordAnswer(day, q, correct = false, nowMs = now + 1)
        s = s.recordAnswer(day, q, correct = true, nowMs = now + 2)
        assertEquals(3, s.today.asked)
        assertEquals(1, s.today.right)
        assertEquals(1, s.mistakes.size)
        assertEquals("كلب", s.mistakes.single().answer)
        assertEquals(listOf("fr-1"), s.recentQuestionIds)
    }

    @Test
    fun `a new day files the old one and history is bounded`() {
        var s = ready.grantUnlock("2026-12-01", now)
        for (d in 2..25) s = s.onDay("2026-12-%02d".format(d))
        assertEquals("2026-12-25", s.today.date)
        assertEquals(0, s.today.earnedMinutes)
        assertEquals(AssasState.HISTORY_DAYS, s.history.size)
        assertEquals("2026-12-24", s.history.first().date)
    }

    @Test
    fun `rules are clamped`() {
        val r = Rules(questionsPerUnlock = 0, minutesPerUnlock = 500, dailyCapMinutes = 1).normalized()
        assertEquals(1, r.questionsPerUnlock)
        assertEquals(60, r.minutesPerUnlock)
        assertEquals(15, r.dailyCapMinutes)
    }

    @Test
    fun `right after a restart the guard starts from the home screen, and only when he has something to keep`() {
        val minute = 60_000L
        val guarded = AssasState(onboarded = true, lockedPackages = setOf("game"))
        assertTrue(Gate.startsFromHome(guarded, nowMs = 1_000, sinceStartMs = minute))
        assertFalse(Gate.startsFromHome(guarded, nowMs = 1_000, sinceStartMs = 60 * minute))
        assertFalse(Gate.startsFromHome(guarded.copy(enabled = false), 1_000, minute))
        assertFalse(Gate.startsFromHome(guarded.copy(lockedPackages = emptySet()), 1_000, minute))
        assertFalse(Gate.startsFromHome(guarded.copy(onboarded = false), 1_000, minute))
        assertFalse(Gate.startsFromHome(guarded.copy(parentUntilMs = 5_000), 1_000, minute))
    }
}
