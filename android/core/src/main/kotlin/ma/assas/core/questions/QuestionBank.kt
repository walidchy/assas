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
 * Chooses the next question for a child: about half arithmetic, half from the bank,
 * skipping what was asked recently so the same card does not come back at once.
 */
class QuestionPicker(
    private val bank: QuestionBank,
    private val random: Random = Random.Default,
    private val math: MathGenerator = MathGenerator(random),
) {
    fun next(grade: Grade, recentIds: Collection<String> = emptyList()): Question {
        val fresh = bank.itemsFor(grade).filter { it.id !in recentIds }
        val useBank = fresh.isNotEmpty() && random.nextBoolean()
        if (useBank) return fresh.random(random).toQuestion(random)

        // Arithmetic is generated, so a repeat is unlikely but possible: retry a few times.
        repeat(5) {
            val q = math.next(grade)
            if (q.id !in recentIds) return q
        }
        return math.next(grade)
    }
}
