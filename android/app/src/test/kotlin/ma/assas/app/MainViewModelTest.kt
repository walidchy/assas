package ma.assas.app

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import ma.assas.app.guard.PinError
import ma.assas.core.security.Pin
import ma.assas.core.security.PinRecord
import ma.assas.core.state.AssasState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The gate of the parents' side: what opens it, and that it closes behind a parent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MainViewModelTest {

    private val container = AppContainer(ApplicationProvider.getApplicationContext())
    private val parents = MainViewModel(container)

    @Before
    fun setUp() {
        runBlocking(Dispatchers.Default) {
            container.store.update { AssasState(onboarded = true, pin = Pin.create("4821"), rescue = PinRecord.of("12345678")) }
        }
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(10)
        }
        fail("Never saw $what, the gate is at ${parents.gate.value}")
    }

    @Test
    fun `the code opens the gate and leaving closes it`() {
        parents.submitAtGate("1111")
        waitFor("a wrong code") { parents.pinError.value == PinError.Wrong }
        assertEquals(GateStep.CODE, parents.gate.value)

        parents.submitAtGate("4821")
        waitFor("the open gate") { parents.gate.value == GateStep.OPEN }
        parents.closeGate()
        assertEquals(GateStep.CODE, parents.gate.value)
    }

    @Test
    fun `a code that is right after the parent left opens nothing`() {
        parents.submitAtGate("4821")
        parents.closeGate()
        repeat(60) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertEquals(GateStep.CODE, parents.gate.value)
    }

    @Test
    fun `a parent who forgot chooses a new code, but not after leaving`() {
        parents.goTo(GateStep.RESCUE)
        parents.submitAtGate("12345678")
        waitFor("the choice of a new code") { parents.gate.value == GateStep.NEW_CODE }
        parents.closeGate()
        assertEquals(GateStep.CODE, parents.gate.value)

        parents.goTo(GateStep.RESCUE)
        parents.submitAtGate("12345678")
        waitFor("the choice again") { parents.gate.value == GateStep.NEW_CODE }
        parents.submitAtGate("2468")
        assertEquals(GateStep.OPEN, parents.gate.value)
        waitFor("the new code") { Pin.matches("2468", container.store.state.value.pin!!) }
        assertFalse(Pin.matches("4821", container.store.state.value.pin!!))
        assertTrue("the rescue code is still good", container.store.state.value.rescue != null)
    }
}
