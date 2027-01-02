package ma.assas.core.questions

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ma.assas.core.model.Grade
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import kotlin.random.Random

/** One hand-written question as stored in `content/assets/questions/<grade>.json`. */
@Serializable
data class BankItem(
    val id: String,
    val subject: Subject,
    val q: String,
    /** The right answer is always written first in the file; the app shuffles before showing. */
    val choices: List<String>,
    val why: String? = null,
)

@Serializable
data class BankFile(
    val version: Int,
    val grade: Grade,
    val items: List<BankItem>,
)

/** The hand-written questions (French, Arabic, science), indexed by school year. */
class QuestionBank(files: List<BankFile>) {

    private val byGrade: Map<Grade, List<BankItem>> =
        files.groupBy { it.grade }.mapValues { (_, list) -> list.flatMap { it.items } }

    val size: Int get() = byGrade.values.sumOf { it.size }

    fun itemsFor(grade: Grade): List<BankItem> = byGrade[grade].orEmpty()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parseFile(text: String): BankFile = json.decodeFromString(BankFile.serializer(), text)

        fun of(texts: List<String>): QuestionBank = QuestionBank(texts.map(::parseFile))

        val EMPTY = QuestionBank(emptyList())
    }
}

fun BankItem.toQuestion(random: Random): Question {
    val right = choices.first()
    val shuffled = choices.shuffled(random)
    return Question(
        id = id,
        subject = subject,
        prompt = q,
        choices = shuffled,
        answerIndex = shuffled.indexOf(right),
        explanation = why,
    )
}

/**
 * Chooses the next question for a child: four in ten are arithmetic, two are conjugation once the school
 * has begun with it, and the rest comes from the bank. What was asked recently is skipped, so the same
 * card does not come back at once.
 */
class QuestionPicker(
    private val bank: QuestionBank,
    private val random: Random = Random.Default,
    private val math: MathGenerator = MathGenerator(random),
    private val conjugation: ConjugationGenerator = ConjugationGenerator(random),
) {
    fun next(grade: Grade, recentIds: Collection<String> = emptyList()): Question {
        val draw = random.nextInt(10)
        val fresh = bank.itemsFor(grade).filter { it.id !in recentIds }
        if (draw >= 6 || (draw >= 4 && grade < Grade.P3)) {
            if (fresh.isNotEmpty()) return fresh.random(random).toQuestion(random)
        } else if (draw >= 4) {
            made(recentIds) { conjugation.next(grade) }?.let { return it }
        }
        return made(recentIds) { math.next(grade) } ?: math.next(grade)
    }

    /** Generated questions rarely repeat, but they can: try a few times for one that is new. */
    private fun made(recentIds: Collection<String>, make: () -> Question?): Question? {
        repeat(5) {
            val question = make() ?: return null
            if (question.id !in recentIds) return question
        }
        return null
    }
}
