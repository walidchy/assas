package ma.assas.app.guard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ma.assas.app.AppContainer
import ma.assas.app.data.checkPin
import ma.assas.app.util.Clock
import ma.assas.core.questions.QuestionPicker
import ma.assas.core.quiz.Outcome
import ma.assas.core.quiz.Quiz
import ma.assas.core.quiz.QuizState
import ma.assas.core.rules.GateDecision
import ma.assas.core.state.PinResult
import ma.assas.core.state.grantExtra
import ma.assas.core.state.grantUnlock
import ma.assas.core.state.recordAnswer

/** What the guard screen shows. */
sealed interface GuardUi {
    data object Loading : GuardUi
    data class Intro(val questions: Int, val minutes: Int, val timeUp: Boolean = false) : GuardUi
    /** After a miss the right answer stays on the screen until [nextAtMs]. */
    data class Asking(val quiz: QuizState, val nextAtMs: Long = 0) : GuardUi
    data class Passed(val minutes: Int, val fromParent: Boolean = false) : GuardUi
    data class CapReached(val earnedMinutes: Int) : GuardUi
    data class Night(val untilMinute: Int) : GuardUi
    data class ParentPin(val error: PinError? = null, val accepted: Boolean = false, val atDoor: Boolean = false) : GuardUi

    /** The parent typed the code at the door of an app and chooses how many minutes to give. */
    data object ExtraTime : GuardUi
}

sealed interface PinError {
    data object Wrong : PinError
    data class Locked(val untilMs: Long) : PinError
}

class GuardViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow<GuardUi>(GuardUi.Loading)
    val ui: StateFlow<GuardUi> = _ui.asStateFlow()

    /** Set to true when the screen should close and let the app underneath show. */
    private val _release = MutableStateFlow(false)
    val release: StateFlow<Boolean> = _release.asStateFlow()

    private var picker: QuestionPicker? = null
    private var mode: GateDecision? = null

    fun show(decision: GateDecision) {
        // The service may call again for the same reason while someone is busy here: keep their screen.
        if (decision == mode && isBusy(_ui.value) && !_release.value) return
        mode = decision
        _release.value = false
        standAt(decision)
    }

    /** A child in a quiz or a parent at the pad. At the door itself the guard reads the rules again each time. */
    private fun isBusy(ui: GuardUi): Boolean = when (ui) {
        is GuardUi.Asking, is GuardUi.Passed, is GuardUi.ParentPin, GuardUi.ExtraTime -> true
        GuardUi.Loading, is GuardUi.Intro, is GuardUi.CapReached, is GuardUi.Night -> false
    }

    private fun standAt(decision: GateDecision) {
        val state = container.store.state.value
        _ui.value = when (decision) {
            GateDecision.ASK_QUESTIONS -> GuardUi.Intro(
                questions = state.rules.questionsPerUnlock,
                minutes = state.rules.minutesPerUnlock,
                // A child who was playing until now did not just arrive.
                timeUp = Clock.nowMs() - state.unlockedUntilMs in 0..JUST_NOW_MS,
            )
            GateDecision.DAILY_CAP_REACHED -> GuardUi.CapReached(state.today.earnedMinutes)
            GateDecision.BEDTIME -> GuardUi.Night(state.rules.bedtime.toMinute)
            GateDecision.REQUIRE_PIN -> GuardUi.ParentPin()
            GateDecision.ALLOW -> GuardUi.Loading.also { _release.value = true }
        }
    }

    /** A parent next to the child wants to give more time: ask for the code first. */
    fun askParent() {
        _ui.value = GuardUi.ParentPin(atDoor = true)
    }

    /**
     * Leaves the parents' pad and stands at the door again. False when the guard was there already.
     * Called too when the guard goes off the screen: what the code opened must not wait for the child.
     */
    fun backToDoor(): Boolean {
        val ui = _ui.value
        val withParent = ui is GuardUi.ExtraTime || (ui is GuardUi.ParentPin && ui.atDoor)
        if (withParent) mode?.let(::standAt)
        return withParent
    }

    fun giveExtra(minutes: Int) {
        if (_ui.value !is GuardUi.ExtraTime) return
        viewModelScope.launch {
            container.store.update { it.grantExtra(Clock.today(), minutes, Clock.nowMs()) }
            _ui.value = GuardUi.Passed(minutes, fromParent = true)
            delay(PASS_MS)
            _release.value = true
        }
    }

    fun startQuiz() {
        viewModelScope.launch {
            val p = container.questions.picker().also { picker = it }
            if (_ui.value !is GuardUi.Intro) return@launch // a second tap, while the bank was being read
            val state = container.store.state.value
            val first = p.next(state.grade, state.recentQuestionIds)
            _ui.value = GuardUi.Asking(Quiz.start(state.rules.questionsPerUnlock, first))
        }
    }

    fun answer(index: Int) {
        val asking = _ui.value as? GuardUi.Asking ?: return
        if (asking.quiz.outcome != null) return
        val answered = Quiz.answer(asking.quiz, index)
        _ui.value = GuardUi.Asking(answered, nextAtMs = Clock.nowMs() + answered.readingMs)

        viewModelScope.launch {
            val correct = answered.outcome is Outcome.Correct
            container.store.update { it.recordAnswer(Clock.today(), asking.quiz.current, correct, Clock.nowMs()) }
            if (!correct) return@launch // the child reads the right answer, then taps "next"

            delay(PRAISE_MS)
            if (answered.finished) pass() else nextQuestion()
        }
    }

    fun nextQuestion() {
        val asking = _ui.value as? GuardUi.Asking ?: return
        if (Clock.nowMs() < asking.nextAtMs) return
        val p = picker ?: return
        val state = container.store.state.value
        _ui.value = GuardUi.Asking(Quiz.next(asking.quiz) { p.next(state.grade, state.recentQuestionIds) })
    }

    private suspend fun pass() {
        val after = container.store.update { it.grantUnlock(Clock.today(), Clock.nowMs()) }
        _ui.value = GuardUi.Passed(after.rules.minutesPerUnlock)
        delay(PASS_MS)
        _release.value = true
    }

    fun submitPin(pin: String) {
        val atDoor = (_ui.value as? GuardUi.ParentPin ?: return).atDoor
        viewModelScope.launch {
            val verdict = container.store.checkPin(pin, Clock.nowMs(), openSession = !atDoor)
            if (_ui.value !is GuardUi.ParentPin) return@launch // the parent walked away while the code was checked
            when (verdict) {
                PinResult.Ok, PinResult.NoPinSet -> if (atDoor) {
                    _ui.value = GuardUi.ExtraTime
                } else {
                    _ui.value = GuardUi.ParentPin(accepted = true)
                    delay(PIN_OK_MS)
                    _release.value = true
                }
                PinResult.Wrong -> _ui.update { GuardUi.ParentPin(PinError.Wrong, atDoor = atDoor) }
                is PinResult.Locked -> _ui.update { GuardUi.ParentPin(PinError.Locked(verdict.untilMs), atDoor = atDoor) }
            }
        }
    }

    private companion object {
        const val PRAISE_MS = 900L
        const val PASS_MS = 1_800L
        const val PIN_OK_MS = 700L
        const val JUST_NOW_MS = 30_000L
    }
}
