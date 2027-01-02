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
    val missesInARow: Int = 0,
) {
    val finished: Boolean get() = correct >= needed

    /**
     * How long the right answer stays on the screen after a miss before the child may go on.
     * It grows while the answers are only guessed: reading has to be quicker than tapping around.
     */
    val readingMs: Long get() = if (outcome is Outcome.Wrong) (missesInARow * READING_STEP_MS).coerceAtMost(MAX_READING_MS) else 0

    val remaining: Int get() = (needed - correct).coerceAtLeast(0)

    private companion object {
        const val READING_STEP_MS = 3_000L
        const val MAX_READING_MS = 12_000L
    }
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
            state.copy(correct = state.correct + 1, outcome = Outcome.Correct, missesInARow = 0)
        } else {
            state.copy(
                outcome = Outcome.Wrong(pickedIndex),
                retry = state.retry + state.current,
                missesInARow = state.missesInARow + 1,
            )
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
