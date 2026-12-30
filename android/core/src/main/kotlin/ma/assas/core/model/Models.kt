package ma.assas.core.model

import kotlinx.serialization.Serializable

/** School cycle in the Moroccan system. */
enum class Cycle { PRIMARY, MIDDLE }

/** The child's class: six years of primaire, three of collège. */
@Serializable
enum class Grade(val cycle: Cycle, val year: Int) {
    P1(Cycle.PRIMARY, 1),
    P2(Cycle.PRIMARY, 2),
    P3(Cycle.PRIMARY, 3),
    P4(Cycle.PRIMARY, 4),
    P5(Cycle.PRIMARY, 5),
    P6(Cycle.PRIMARY, 6),
    C1(Cycle.MIDDLE, 1),
    C2(Cycle.MIDDLE, 2),
    C3(Cycle.MIDDLE, 3),
}

@Serializable
enum class Subject { MATH, FRENCH, ARABIC, SCIENCE }

/**
 * One multiple-choice question as the child sees it.
 *
 * [prompt] and [choices] are written in the language the subject is taught in
 * (Arabic, French, or plain numbers), so they are shown as-is whatever the app language.
 */
data class Question(
    val id: String,
    val subject: Subject,
    val prompt: String,
    val choices: List<String>,
    val answerIndex: Int,
    val explanation: String? = null,
) {
    init {
        require(choices.size in 2..4) { "A question needs 2 to 4 choices, got ${choices.size} ($id)" }
        require(answerIndex in choices.indices) { "answerIndex out of range ($id)" }
        require(choices.toSet().size == choices.size) { "Duplicate choices ($id)" }
    }

    val answer: String get() = choices[answerIndex]
}
