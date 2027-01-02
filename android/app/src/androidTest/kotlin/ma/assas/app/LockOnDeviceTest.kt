package ma.assas.app

import android.app.UiAutomation
import android.content.pm.PackageManager
import android.os.SystemClock
import android.telecom.TelecomManager
import android.view.accessibility.AccessibilityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Configurator
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlinx.coroutines.runBlocking
import ma.assas.app.util.Clock
import ma.assas.core.model.Grade
import ma.assas.core.questions.QuestionBank
import ma.assas.core.security.Pin
import ma.assas.core.security.PinRecord
import ma.assas.core.security.RescueCode
import ma.assas.core.state.AssasState
import ma.assas.core.state.Bedtime
import ma.assas.core.state.DayLog
import ma.assas.core.state.Rules
import org.junit.After
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File
import java.util.regex.Pattern

/**
 * The lock, tried on a running Android: the real accessibility service, the real guard screen
 * and another app standing in for a game.
 *
 * Run it on an emulator or a plugged-in phone with `./gradlew :app:connectedDebugAndroidTest`.
 * It resets the Assas installed on that device.
 */
@RunWith(AndroidJUnit4::class)
class LockOnDeviceTest {

    @get:Rule
    val testName = TestName()

    private val store get() = app.container.store

    // ---------- the parents' side ----------

    @Test
    fun theFirstSetup_endsWithTheGuardAtWork() {
        given { AssasState() }
        openParents()
        tap(text(R.string.action_next))
        typeCode(CODE)
        typeCode(CODE)

        waitToSee("the rescue code", R.string.rescue_title)
        assertTrue("the digits are there to write down", device.wait(Until.hasObject(By.text(RESCUE_DIGITS)), 5_000))
        shot("8-rescue-code")
        tap(text(R.string.rescue_written))

        tap(app.resources.getStringArray(R.array.grade_names).first())
        tap(text(R.string.action_next))

        val game = Until.findObject(By.text("Fake game"))
        val list = device.wait(Until.findObject(By.scrollable(true)), 10_000)
        (device.findObject(By.text("Fake game")) ?: list.scrollUntil(Direction.DOWN, game)).click()
        tap(text(R.string.action_next))

        waitToSee("the service at work", R.string.ob_access_enabled)
        tap(text(R.string.ob_finish))
        waitToSee("the parents' page", R.string.status_on)
        SystemClock.sleep(500) // the text is known before it is drawn
        shot("9-parents")

        openGame()
        waitForFront("the guard", ::isGuard)
    }

    @Test
    fun theParentsPage_closesBehindTheParent() {
        given()
        openParents()
        typeCode(CODE)
        waitToSee("the parents' page", R.string.status_on)
        device.pressHome()
        openParents(fresh = false)
        waitToSee("the gate, closed again", R.string.pin_prompt)
    }

    @Test
    fun aParentWhoForgotTheCode_choosesANewOne() {
        val digits = RescueCode.create()
        given { copy(rescue = PinRecord.of(digits)) }
        openParents()
        typeRescue(digits)

        // Called away before choosing one: the next to open Assas is asked for the code again.
        device.pressHome()
        waitForFront("the home screen", ::isHome)
        openParents(fresh = false)
        waitToSee("the gate, closed again", R.string.pin_prompt)

        typeRescue(digits)
        typeCode("2468")
        waitToSee("the second round", R.string.ob_pin_confirm)
        typeCode("2468")
        waitToSee("the parents' page", R.string.status_on)
        assertTrue("the new code counts", waitUntil(5) { Pin.matches("2468", store.state.value.pin!!) })
    }

    // ---------- the lock ----------

    @Test
    fun aLockedApp_meetsTheGuard_andBackLeadsHome() {
        given()
        openGame()
        waitForFront("the guard", ::isGuard)
        shot("1-guard")
        device.pressBack()
        waitForFront("the home screen", ::isHome)
    }

    @Test
    fun anAppThatOpensWithAQuestion_meetsTheGuardToo() {
        given()
        openGame("--ez asks true")
        waitForFront("the guard", ::isGuard)
    }

    @Test
    fun rightAnswers_openTheApp_andItStaysOpen() {
        given()
        openGame()
        waitForFront("the guard", ::isGuard)
        tap(text(R.string.guard_start))
        answerRight(questions = 2)
        waitForFront("the game", ::isGame)
        shot("2-game-open")

        device.pressHome()
        waitForFront("the home screen", ::isHome)
        openGame()
        waitForFront("the game", ::isGame)
        staysInFront("the game", seconds = 3, ::isGame)
        assertEquals(15, store.state.value.today.earnedMinutes)
    }

    @Test
    fun aWrongAnswer_doesNotOpenTheApp() {
        given()
        openGame()
        waitForFront("the guard", ::isGuard)
        tap(text(R.string.guard_start))
        val prompt = waitForPrompt()
        tap(wrongAnswerTo(prompt))
        assertTrue("the child has to read first", !device.hasObject(By.text(text(R.string.guard_continue))))
        assertTrue("the guard moves on after a miss", device.wait(Until.hasObject(By.text(text(R.string.guard_continue))), 8_000))
        shot("3-wrong")
        staysInFront("the guard", seconds = 2, ::isGuard)
        assertEquals(0, store.state.value.today.earnedMinutes)
    }

    @Test
    fun whenTimeRunsOut_theGuardComesBackByItself() {
        given { copy(unlockedUntilMs = Clock.nowMs() + 6_000) }
        openGame()
        waitForFront("the game", ::isGame)
        // Nothing is touched: a child watching a long video makes no window event at all.
        waitForFront("the guard", ::isGuard, seconds = 20)
    }

    @Test
    fun afterRightAnswers_theGuardComesBackWhenTheMinutesEnd() {
        given()
        openGame()
        waitForFront("the guard", ::isGuard)
        tap(text(R.string.guard_start))
        answerRight(questions = 2)
        waitForFront("the game", ::isGame)
        // The child stays in the game from the moment the door opens. Fifteen minutes are cut to a few seconds.
        runBlocking { store.update { it.copy(unlockedUntilMs = Clock.nowMs() + 5_000) } }
        waitForFront("the guard", ::isGuard, seconds = 20)
    }

    @Test
    fun whenTimeRunsOutOnTheHomeScreen_nothingPopsUp() {
        given { copy(unlockedUntilMs = Clock.nowMs() + 9_000) }
        openGame()
        waitForFront("the game", ::isGame)
        SystemClock.sleep(1_500) // leaving an app before it has drawn anything reports the two in the wrong order
        device.pressHome()
        waitForFront("the home screen", ::isHome)
        staysInFront("the home screen", seconds = 12, ::isHome)
    }

    @Test
    fun aParentsSessionThatEndsFirst_doesNotHideTheEndOfPlayTime() {
        given { copy(parentUntilMs = Clock.nowMs() + 4_000, unlockedUntilMs = Clock.nowMs() + 9_000) }
        openGame()
        waitForFront("the game", ::isGame)
        waitForFront("the guard", ::isGuard, seconds = 22)
    }

    @Test
    fun timeThatRanOutWhileTheScreenWasOff_isNoticedOnWakeUp() {
        given { copy(unlockedUntilMs = Clock.nowMs() + 7_000) }
        openGame()
        waitForFront("the game", ::isGame)
        device.sleep()
        SystemClock.sleep(9_000)
        device.wakeUp()
        shell("wm dismiss-keyguard")
        waitForFront("the guard", ::isGuard)
    }

    @Test
    fun aVideoCannotEscapeIntoAFloatingWindow() {
        assumeTrue(app.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))
        given { copy(unlockedUntilMs = Clock.nowMs() + 60_000) }
        val before = timesFloated()
        openGame("--ez pip true")
        waitForFront("the game", ::isGame)
        SystemClock.sleep(1_500) // an app that is still opening does not float
        device.pressHome()
        assertTrue("the fake game knows how to float", waitUntil(15) { timesFloated() == before + 1 })
        shell("am force-stop $GAME")

        given { copy(unlockedUntilMs = Clock.nowMs() + 6_000) }
        openGame("--ez pip true")
        waitForFront("the game", ::isGame)
        waitForFront("the guard", ::isGuard, seconds = 20)
        SystemClock.sleep(1_500)
        shot("4-no-floating-window")
        assertEquals("the video kept playing in a floating window over the guard", before + 1, timesFloated())
    }

    @Test
    fun theDailyLimit_isShown() {
        given { copy(rules = Rules(minutesPerUnlock = 15, dailyCapMinutes = 15), today = DayLog(Clock.today(), earnedMinutes = 15, unlocks = 1)) }
        openGame()
        waitForFront("the guard", ::isGuard)
        assertTrue(device.wait(Until.hasObject(By.text(app.getString(R.string.guard_cap, 15))), 5_000))
        shot("5-cap")
    }

    @Test
    fun atNight_onlyAParentOpensTheDoor_andNotTheSettings() {
        given { copy(rules = Rules(bedtime = nightNow())) }
        openGame()
        waitForFront("the guard", ::isGuard)
        assertTrue("no questions at night", device.findObject(By.text(text(R.string.guard_start))) == null)
        shot("7-night")
        tap(text(R.string.guard_parent))
        typeCode(CODE)
        tap(app.getString(R.string.guard_extra_minutes, 15))
        waitForFront("the game", ::isGame)
        staysInFront("the game", seconds = 2, ::isGame)
        assertEquals(15, store.state.value.today.extraMinutes)

        shell("am start -a android.settings.SETTINGS")
        waitForFront("the guard", ::isGuard)
    }

    @Test
    fun minutesAParentDidNotHandOut_areNotLeftForTheChild() {
        given()
        openGame()
        waitForFront("the guard", ::isGuard)
        tap(text(R.string.guard_parent))
        typeCode(CODE)
        val minutes = By.text(app.getString(R.string.guard_extra_minutes, 60))
        assertTrue("the parent can choose", device.wait(Until.hasObject(minutes), 5_000))

        // The parent is called away and leaves with the Home button.
        device.pressHome()
        waitForFront("the home screen", ::isHome)
        openGame()
        waitForFront("the guard", ::isGuard)
        assertTrue("the guard asks again", device.wait(Until.hasObject(By.text(text(R.string.guard_start))), 5_000))
        assertTrue("the child cannot choose", !device.hasObject(minutes))
    }

    @Test
    fun theSettings_openWithTheParentsCodeOnly() {
        given()
        shell("am start -a android.settings.SETTINGS")
        waitForFront("the guard", ::isGuard)
        typeCode("1111")
        assertTrue(device.wait(Until.hasObject(By.text(text(R.string.pin_wrong))), 5_000))
        shot("6-code")
        typeCode(CODE)
        waitForFront("the settings", { it.startsWith("com.android.settings/") })
        staysInFront("the settings", seconds = 2) { it.startsWith("com.android.settings/") }
    }

    @Test
    fun uninstalling_needsTheParentsCode() {
        given()
        shell("am start -a android.intent.action.DELETE -d package:$GAME")
        waitForFront("the guard", ::isGuard)
        assertTrue(device.wait(Until.hasObject(By.text(text(R.string.guard_pin_title))), 5_000))
    }

    @Test
    fun thePhoneAndTheHomeScreen_areNeverLocked() {
        val phone = app.getSystemService(TelecomManager::class.java)?.defaultDialerPackage
        assumeTrue(phone != null)
        // Even if they got on the list, at night, with no minutes left.
        given { copy(lockedPackages = setOf(phone!!, device.launcherPackageName), rules = rules.copy(bedtime = nightNow())) }
        shell("am start -a android.intent.action.DIAL")
        waitForFront("the phone", { it.startsWith("$phone/") })
        staysInFront("the phone", seconds = 2) { it.startsWith("$phone/") }
        device.pressHome()
        waitForFront("the home screen", ::isHome)
        staysInFront("the home screen", seconds = 2, ::isHome)
    }

    @Test
    fun otherApps_stayFree() {
        given { copy(lockedPackages = setOf("some.other.app")) }
        openGame()
        waitForFront("the game", ::isGame)
        staysInFront("the game", seconds = 3, ::isGame)
    }

    // ---------- setting up ----------

    @Before
    fun startFromHome() {
        device.wakeUp()
        shell("am force-stop $GAME")
        shell("logcat -c")
        device.pressHome()
        waitForFront("the home screen", ::isHome)
    }

    @After
    fun letGo() {
        given { copy(enabled = false) }
        device.pressHome()
    }

    /** A finished setup for a first-grader with the fake game locked, plus whatever the test adds. */
    private fun given(change: AssasState.() -> AssasState = { this }) {
        runBlocking {
            store.update {
                AssasState(
                    onboarded = true,
                    pin = code,
                    grade = Grade.P1,
                    lockedPackages = setOf(GAME),
                    rules = Rules(questionsPerUnlock = 2),
                ).change()
            }
        }
    }

    /** A bedtime that began an hour ago, whatever the clock of this phone says. */
    private fun nightNow(): Bedtime {
        val now = Clock.minuteOfDay()
        return Bedtime(enabled = true, fromMinute = now - 60, toMinute = now + 60).normalized()
    }

    private fun openParents(fresh: Boolean = true) {
        shell("am start ${if (fresh) "--activity-clear-task" else ""} -n ${app.packageName}/.MainActivity")
        waitForFront("the parents' side", { it.endsWith(".MainActivity") })
    }

    private fun typeRescue(digits: String) {
        tap(text(R.string.rescue_forgot))
        waitToSee("the pad for the rescue code", R.string.rescue_prompt)
        typeCode(digits)
        waitToSee("the choice of a new code", R.string.ob_pin_title)
    }

    private fun openGame(extras: String = "") {
        shell("am start -n $GAME/ma.assas.app.fake.FakeGameActivity $extras")
    }

    // ---------- looking at the phone ----------

    private fun isGuard(front: String) = front.endsWith(".guard.GuardActivity")
    private fun isGame(front: String) = front.startsWith("$GAME/")
    private fun isHome(front: String) = front.startsWith("$home/")

    /** Counted rather than cleared between two looks: Android 10 does not always clear its log. */
    private fun timesFloated() = shell("logcat -d -s FakeGame:I").lines().count { "entered-pip" in it }

    /** The activity in front as the system reports it, for example "com.android.settings/.Settings". */
    private fun front(): String =
        FRONT.find(shell("dumpsys activity activities"))?.groupValues?.get(1).orEmpty()

    private fun waitForFront(what: String, wanted: (String) -> Boolean, seconds: Int = 10) {
        if (waitUntil(seconds) { wanted(front()) }) return
        shot("FAILED")
        fail("Expected $what in front within $seconds s, but it was: ${front()}")
    }

    private fun staysInFront(what: String, seconds: Int, wanted: (String) -> Boolean) {
        val gone = waitUntil(seconds) { !wanted(front()) }
        if (!gone) return
        shot("FAILED")
        fail("Expected $what to stay in front for $seconds s, but then it was: ${front()}")
    }

    private fun waitUntil(seconds: Int, condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + seconds * 1_000L
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            SystemClock.sleep(200)
        }
        return condition()
    }

    // ---------- using the guard screen like a child ----------

    private fun text(id: Int) = app.getString(id)

    private fun tap(label: String) {
        repeat(3) {
            val target = device.wait(Until.findObject(By.pkg(app.packageName).text(label)), 5_000)
            if (target == null) {
                shot("FAILED")
                fail("“$label” is not on the screen")
            }
            try {
                return target.click()
            } catch (_: StaleObjectException) {
                // The screen changed between looking and tapping, which only a machine is fast enough to see.
            }
        }
        fail("“$label” never stood still")
    }

    private fun waitToSee(what: String, id: Int) {
        if (device.wait(Until.hasObject(By.pkg(app.packageName).text(text(id))), 5_000)) return
        shot("FAILED")
        fail("Expected $what on the screen, which shows: ${texts()}")
    }

    private fun typeCode(digits: String) {
        for (digit in digits) tap(digit.toString())
        tap(text(R.string.action_ok))
    }

    private fun texts(): List<String> =
        device.findObjects(By.pkg(app.packageName)).mapNotNull { runCatching { it.text }.getOrNull() }

    private fun waitForPrompt(previous: String? = null): String {
        var prompt: String? = null
        val found = waitUntil(8) {
            prompt = texts().firstOrNull { it != previous && answerTo(it) != null }
            prompt != null
        }
        if (!found) {
            shot("FAILED")
            fail("No question on the screen, only: ${texts()}")
        }
        return prompt!!
    }

    /** One of the answers on the screen that is not the right one. */
    private fun wrongAnswerTo(prompt: String): String {
        val offered = bank[prompt]?.drop(1) ?: (texts().filter(NUMBER::matches) - answerTo(prompt)!!)
        return offered.first()
    }

    private fun answerRight(questions: Int) {
        var previous: String? = null
        repeat(questions) {
            val prompt = waitForPrompt(previous)
            tap(answerTo(prompt)!!)
            previous = prompt
        }
    }

    /** Solves a first-grade question, or returns null when [prompt] is not one. */
    private fun answerTo(prompt: String): String? {
        SUM.matchEntire(prompt)?.let { m ->
            val (a, sign, b) = m.destructured
            return (if (sign == "+") a.toInt() + b.toInt() else a.toInt() - b.toInt()).toString()
        }
        return bank[prompt]?.first()
    }

    private fun shot(name: String) {
        val dir = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") ?: return
        device.takeScreenshot(File(dir, "${testName.methodName}-$name.png"))
    }

    companion object {
        private const val GAME = "ma.assas.app.test"
        private const val CODE = "4821"
        private const val SERVICE = "ma.assas.app/ma.assas.app.guard.GuardAccessibilityService"
        private val FRONT = Regex("""ResumedActivity[=:]\s*ActivityRecord\{\S+ u\d+ ([^\s}]+)""")
        private val RESCUE_DIGITS = Pattern.compile("""\d{4}\s+\d{4}""")
        private val SUM = Regex("""(\d+) ([+−]) (\d+) = \?""")
        private val NUMBER = Regex("""\d+""")

        private lateinit var app: AssasApp
        private lateinit var device: UiDevice
        private lateinit var servicesBefore: String

        private val code by lazy { Pin.create(CODE) }
        private val bank by lazy {
            val text = app.assets.open("questions/p1.json").bufferedReader().use { it.readText() }
            QuestionBank.parseFile(text).items.associate { it.q to it.choices }
        }

        /** The package of the home screen, asked of the system: an app only sees the ones it declares. */
        private val home by lazy {
            shell("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
                .lines().last().substringBefore('/')
        }

        private fun shell(command: String): String = device.executeShellCommand(command).trim()

        @BeforeClass
        @JvmStatic
        fun switchTheServiceOn() {
            // By default UI Automator silences every accessibility service, the guard's included.
            Configurator.getInstance().uiAutomationFlags = UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            app = instrumentation.targetContext.applicationContext as AssasApp
            device = UiDevice.getInstance(instrumentation)

            servicesBefore = shell("settings get secure enabled_accessibility_services").takeIf { it != "null" }.orEmpty()
            val others = servicesBefore.split(':').filter { it.isNotBlank() && it != SERVICE }
            shell("settings put secure enabled_accessibility_services ${(others + SERVICE).joinToString(":")}")
            shell("settings put secure accessibility_enabled 1")

            val manager = app.getSystemService(AccessibilityManager::class.java)
            val end = SystemClock.uptimeMillis() + 20_000
            while (manager.getEnabledAccessibilityServiceList(-1).none { it.id.startsWith("ma.assas.app/") }) {
                check(SystemClock.uptimeMillis() < end) { "The guard's accessibility service did not start" }
                SystemClock.sleep(200)
            }
        }

        @AfterClass
        @JvmStatic
        fun putTheServicesBack() {
            if (servicesBefore.isEmpty()) {
                shell("settings delete secure enabled_accessibility_services")
            } else {
                shell("settings put secure enabled_accessibility_services $servicesBefore")
            }
        }
    }
}
