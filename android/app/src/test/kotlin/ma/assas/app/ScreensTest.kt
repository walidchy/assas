package ma.assas.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import java.time.LocalDate
import ma.assas.app.data.AppEntry
import ma.assas.app.guard.GuardScreen
import ma.assas.app.guard.GuardUi
import ma.assas.app.guard.PinError
import ma.assas.app.onboarding.OnboardingFlow
import ma.assas.app.onboarding.RestrictedHelp
import ma.assas.app.parent.GateStep
import ma.assas.app.parent.HomeScreen
import ma.assas.app.parent.PinGate
import ma.assas.app.parent.ReportScreen
import ma.assas.app.parent.RulesScreen
import ma.assas.app.ui.GuardTheme
import ma.assas.app.ui.ParentTheme
import ma.assas.app.util.Clock
import ma.assas.app.util.PhoneMaker
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import ma.assas.core.quiz.Quiz
import ma.assas.core.state.AssasState
import ma.assas.core.state.Bedtime
import ma.assas.core.state.DayLog
import ma.assas.core.state.Mistake
import ma.assas.core.state.Rules
import ma.assas.core.state.Tally
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val PHONE = "w360dp-h760dp-xhdpi"

/**
 * Renders every screen on the JVM and saves a picture of it under build/screens.
 * A screen that crashes while composing fails the test, in each of the three languages used here.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rMA-$PHONE")
class ScreensTest {

    @get:Rule
    val compose = createComposeRule()

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent(content)
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    private fun guard(name: String, ui: GuardUi) = shoot(name) {
        GuardTheme { GuardScreen(ui, onStart = {}, onAnswer = {}, onNext = {}, onPin = {}, onParent = {}, onExtra = {}, onLeave = {}) }
    }

    @Composable
    private fun Home(state: AssasState, maker: PhoneMaker = PhoneMaker.OTHER) = ParentTheme {
        val apps = listOf(AppEntry("game", "Bubble Racer", icon = null))
        HomeScreen(state, apps, { _, _ -> }, {}, {}, {}, {}, {}, maker, service = true)
    }

    private val french = Question(
        id = "p4-fr-02",
        subject = Subject.FRENCH,
        prompt = "Quel est le pluriel de « un cheval » ?",
        choices = listOf("des chevals", "des chevaux", "des chevaus", "des cheval"),
        answerIndex = 1,
        explanation = "-al devient souvent -aux.",
    )
    private val maths = Question("math:7 × 8 = ?", Subject.MATH, "7 × 8 = ?", listOf("54", "56", "63", "48"), 1, "7 × 8 = ?  →  56")
    private val arabic = Question(
        id = "p4-ar-01",
        subject = Subject.ARABIC,
        prompt = "في جملة «كتب التلميذ الدرس»، ما هو الفاعل؟",
        choices = listOf("كتب", "الدرس", "التلميذ", "لا يوجد فاعل"),
        answerIndex = 2,
    )

    private val today = LocalDate.now().toString()
    private fun daysAgo(days: Long) = LocalDate.now().minusDays(days).toString()
    private val busy = AssasState(
        onboarded = true,
        keptAwake = true,
        lockedPackages = setOf("a", "b", "c"),
        today = DayLog(
            date = today,
            earnedMinutes = 30,
            unlocks = 2,
            bySubject = mapOf(Subject.MATH to Tally(5, 4), Subject.FRENCH to Tally(3, 1), Subject.ARABIC to Tally(2, 2)),
        ),
        history = listOf(
            DayLog(daysAgo(1), 45, 3, mapOf(Subject.MATH to Tally(9, 7))),
            DayLog(daysAgo(2), 60, 4, mapOf(Subject.SCIENCE to Tally(12, 10)), extraMinutes = 15),
            DayLog(daysAgo(4), 15, 1, mapOf(Subject.ARABIC to Tally(4, 3))),
            DayLog(daysAgo(5), 30, 2, mapOf(Subject.FRENCH to Tally(7, 6))),
        ),
        mistakes = listOf(
            Mistake(Subject.FRENCH, french.prompt, french.answer, 0),
            Mistake(Subject.MATH, maths.prompt, maths.answer, 0),
            Mistake(Subject.ARABIC, arabic.prompt, arabic.answer, 0),
        ),
    )

    @Test fun guardIntro() = guard("guard-1-intro", GuardUi.Intro(questions = 3, minutes = 15))

    @Test fun guardTimeIsUp() = guard("guard-12-time-up", GuardUi.Intro(questions = 3, minutes = 15, timeUp = true))

    @Test fun guardQuestionMaths() = guard("guard-2-maths", GuardUi.Asking(Quiz.start(3, maths)))

    @Test fun guardQuestionArabic() = guard("guard-3-arabic", GuardUi.Asking(Quiz.start(3, arabic).copy(correct = 1)))

    @Test fun guardWrongAnswer() = guard("guard-4-wrong", GuardUi.Asking(Quiz.answer(Quiz.start(3, french), 0)))

    @Test fun guardWaitsWhileTheAnswerIsRead() = guard(
        "guard-4-wrong-wait",
        GuardUi.Asking(Quiz.answer(Quiz.start(3, french), 0), nextAtMs = Clock.nowMs() + 6_000),
    )

    @Test fun guardRightAnswer() = guard("guard-5-right", GuardUi.Asking(Quiz.answer(Quiz.start(3, maths), 1)))

    @Test fun guardManyQuestions() = guard("guard-11-ten-bolts", GuardUi.Asking(Quiz.start(10, maths).copy(correct = 3)))

    @Test fun guardPassed() = guard("guard-6-passed", GuardUi.Passed(minutes = 15))

    @Test fun guardCap() = guard("guard-7-cap", GuardUi.CapReached(earnedMinutes = 60))

    @Test fun guardAtNight() = guard("guard-9-night", GuardUi.Night(untilMinute = 7 * 60))

    @Test fun guardExtraTime() = guard("guard-10-extra", GuardUi.ExtraTime)

    @Test fun guardPin() = guard("guard-8-pin", GuardUi.ParentPin(PinError.Wrong))

    @Test
    @Config(qualifiers = "fr-$PHONE")
    fun guardQuestionInFrench() = guard("guard-fr-question", GuardUi.Asking(Quiz.start(3, french)))

    @Test
    @Config(qualifiers = "en-$PHONE")
    fun guardIntroInEnglish() = guard("guard-en-intro", GuardUi.Intro(questions = 3, minutes = 15))

    @Test fun onboardingWelcome() = shoot("parent-1-welcome") {
        ParentTheme { OnboardingFlow(AssasState(), apps = emptyList(), rescueCode = null, {}, {}, {}, {}, {}, {}) }
    }

    private fun gate(name: String, step: GateStep) = shoot(name) {
        ParentTheme { PinGate(step, error = null, canRescue = true, onStep = {}, onCode = {}) }
    }

    @Test fun pinGate() = gate("parent-2-pin", GateStep.CODE)

    @Test fun pinForgotten() = gate("parent-8-rescue", GateStep.RESCUE)

    @Test fun restrictedSwitch() = shoot("parent-9-restricted") { ParentTheme { RestrictedHelp(onOpen = {}) } }

    @Test fun home() = shoot("parent-3-home") { Home(busy) }

    @Test fun homeOnAPhoneThatPutsAppsToSleep() = shoot("parent-7-awake") { Home(busy.copy(keptAwake = false), PhoneMaker.XIAOMI) }

    @Test fun homeWithNewApp() = shoot("parent-6-new-app") { Home(busy.copy(newPackages = listOf("game"))) }

    @Test fun rules() = shoot("parent-4-rules") {
        val withNight = busy.copy(rules = Rules(bedtime = Bedtime(enabled = true)))
        ParentTheme { RulesScreen(withNight, {}, {}, {}, {}, {}, rescueCode = null, {}, {}, {}) }
    }

    @Test
    fun rescueCodeInTheRules() {
        compose.setContent { ParentTheme { RulesScreen(busy, {}, {}, {}, {}, {}, rescueCode = "48210937", {}, {}, {}) } }
        compose.onNodeWithText("4821  0937").performScrollTo().assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/parent-10-rescue-code.png")
    }

    @Test fun report() = shoot("parent-5-report") { ParentTheme { ReportScreen(busy, onBack = {}) } }

    @Test
    @Config(qualifiers = "fr-$PHONE")
    fun homeInFrench() = shoot("parent-fr-home") { Home(busy) }

    @Test
    @Config(qualifiers = "en-$PHONE")
    fun reportInEnglish() = shoot("parent-en-report") { ParentTheme { ReportScreen(busy, onBack = {}) } }
}
