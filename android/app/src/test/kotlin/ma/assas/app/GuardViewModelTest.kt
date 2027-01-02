package ma.assas.app

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ma.assas.app.guard.GuardUi
import ma.assas.app.guard.GuardViewModel
import ma.assas.core.rules.GateDecision
import ma.assas.core.security.Pin
import ma.assas.core.state.AssasState
import ma.assas.core.state.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the guard remembers between two visits, and what he must forget. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class GuardViewModelTest {

    private val container = AppContainer(ApplicationProvider.getApplicationContext())
    private val guard = GuardViewModel(container)

    private fun given(state: AssasState) {
        runBlocking(Dispatchers.Default) { launch { container.store.update { state } } }
    }

    private val ready = AssasState(onboarded = true, pin = Pin.create("4821"), lockedPackages = setOf("game"))

    /** Lets the main thread and the disk work until [condition] holds. */
    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        fail("Never saw $what, the guard shows ${guard.ui.value}")
    }

    @Test
    fun `minutes a parent did not hand out are not left for the child`() {
        given(ready)
        guard.show(GateDecision.ASK_QUESTIONS)
        guard.askParent()
        guard.submitPin("4821")
        waitFor("the choice of minutes") { guard.ui.value is GuardUi.ExtraTime }

        // The parent leaves with the Home button, and the child opens the game again.
        guard.backToDoor()
        guard.show(GateDecision.ASK_QUESTIONS)
        waitFor("the door") { guard.ui.value is GuardUi.Intro }

        guard.giveExtra(60)
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(0L, container.store.state.value.extraUntilMs)
    }

    @Test
    fun `a quiz goes on where the child left it`() {
        given(ready)
        guard.show(GateDecision.ASK_QUESTIONS)
        guard.startQuiz()
        waitFor("a question") { guard.ui.value is GuardUi.Asking }
        val question = (guard.ui.value as GuardUi.Asking).quiz.current

        guard.backToDoor()
        guard.show(GateDecision.ASK_QUESTIONS)
        assertTrue(guard.ui.value is GuardUi.Asking)
        assertEquals(question, (guard.ui.value as GuardUi.Asking).quiz.current)
    }

    @Test
    fun `rules changed in the meantime show at the door`() {
        given(ready)
        guard.show(GateDecision.ASK_QUESTIONS)
        waitFor("three questions") { (guard.ui.value as? GuardUi.Intro)?.questions == 3 }

        guard.backToDoor()
        given(ready.copy(rules = Rules(questionsPerUnlock = 5, minutesPerUnlock = 30)))
        guard.show(GateDecision.ASK_QUESTIONS)
        waitFor("five questions") { guard.ui.value == GuardUi.Intro(questions = 5, minutes = 30) }
    }
}
