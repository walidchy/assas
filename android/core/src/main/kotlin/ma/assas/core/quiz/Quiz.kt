package ma.assas.core.quiz

import ma.assas.core.model.Question

/** What happened to the last answer, so the screen can show it before moving on. */
sealed interface Outcome {
    data object Correct : Outcome
    data class Wrong(val pickedIndex: Int) : Outcome
}

/**
 * The guard's quiz as a plain value: [needed] right answers open the door.
 * A wrong answer does not count and the same question comes back later.
 */
data class QuizState(
    val needed: Int,
    val correct: Int,
    val current: Question,
    val outcome: Outcome? = null,
    val retry: List<Question> = emptyList(),
) {
    val finished: Boolean get() = correct >= needed
    val remaining: Int get() = (needed - correct).coerceAtLeast(0)
}

object Quiz {

    fun start(needed: Int, first: Question): QuizState {
        require(needed > 0) { "needed must be positive" }
        return QuizState(needed = needed, correct = 0, current = first)
    }

    /** Records the child's pick. Ignored if this question was already answered. */
    fun answer(state: QuizState, pickedIndex: Int): QuizState {
        if (state.outcome != null || state.finished) return state
        return if (pickedIndex == state.current.answerIndex) {
            state.copy(correct = state.correct + 1, outcome = Outcome.Correct)
        } else {
            state.copy(outcome = Outcome.Wrong(pickedIndex), retry = state.retry + state.current)
        }
    }

    /**
     * Moves to the next question once the current one is answered.
     * A fresh question comes first; a missed one returns right after it.
     */
    fun next(state: QuizState, fresh: () -> Question): QuizState {
        if (state.outcome == null || state.finished) return state
        val missedJustNow = state.outcome is Outcome.Wrong
        val due = if (missedJustNow) null else state.retry.firstOrNull()
        return if (due != null) {
            state.copy(current = due, outcome = null, retry = state.retry.drop(1))
        } else {
            state.copy(current = fresh(), outcome = null)
        }
    }
}
