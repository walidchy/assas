package ma.assas.core

import ma.assas.core.model.Grade
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import ma.assas.core.questions.QuestionBank
import ma.assas.core.questions.QuestionPicker
import ma.assas.core.questions.toQuestion
import ma.assas.core.quiz.Outcome
import ma.assas.core.quiz.Quiz
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class QuizAndBankTest {

    private fun q(id: String) = Question(id, Subject.MATH, id, listOf("a", "b", "c", "d"), 0)

    @Test
    fun `three right answers finish the quiz`() {
        var s = Quiz.start(3, q("1"))
        var n = 1
        while (!s.finished) {
            s = Quiz.answer(s, 0)
            assertEquals(Outcome.Correct, s.outcome)
            s = Quiz.next(s) { q("${++n}") }
        }
        assertEquals(3, s.correct)
        assertEquals(0, s.remaining)
    }

    @Test
    fun `a miss does not count and the question comes back after the next one`() {
        val first = q("first")
        var s = Quiz.start(2, first)
        s = Quiz.answer(s, 2)
        assertIs<Outcome.Wrong>(s.outcome)
        assertEquals(0, s.correct)

        s = Quiz.next(s) { q("second") }
        assertEquals("second", s.current.id)
        s = Quiz.answer(s, 0)

        s = Quiz.next(s) { error("the missed question must come back before a fresh one") }
        assertSame(first, s.current)
        s = Quiz.answer(s, 0)
        assertTrue(s.finished)
    }

    @Test
    fun `guessing takes longer and longer, and a right answer starts afresh`() {
        var s = Quiz.start(3, q("1"))
        assertEquals(0, s.readingMs)
        val waits = (1..6).map {
            s = Quiz.answer(s, 2)
            s.readingMs.also { s = Quiz.next(s) { q("more $it") } }
        }
        assertEquals(listOf(3_000L, 6_000L, 9_000L, 12_000L, 12_000L, 12_000L), waits)

        s = Quiz.answer(s, 0)
        assertEquals(0, s.readingMs)
        s = Quiz.answer(Quiz.next(s) { q("fresh") }, 2)
        assertEquals(3_000L, s.readingMs)
    }

    @Test
    fun `answering twice or moving on early changes nothing`() {
        val start = Quiz.start(2, q("1"))
        assertSame(start, Quiz.next(start) { q("2") })
        val answered = Quiz.answer(start, 0)
        assertSame(answered, Quiz.answer(answered, 1))
    }

    private fun loadBank(): Pair<QuestionBank, List<File>> {
        val dir = File(assertNotNull(System.getProperty("assas.content.dir"), "assas.content.dir is not set"))
        val files = dir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }
        assertTrue(files.isNotEmpty(), "no question files in $dir")
        return QuestionBank.of(files.map { it.readText() }) to files
    }

    @Test
    fun `the bundled question bank is valid for every grade`() {
        val (bank, files) = loadBank()
        assertEquals(Grade.entries.size, files.size, "one file per grade expected")
        val ids = HashSet<String>()
        for (grade in Grade.entries) {
            val items = bank.itemsFor(grade)
            assertTrue(items.size >= 20, "$grade has only ${items.size} questions")
            assertEquals(items.size, items.map { it.q }.toSet().size, "$grade asks the same thing twice")
            for (item in items) {
                assertTrue(ids.add(item.id), "duplicate id ${item.id}")
                assertTrue(item.id.startsWith(grade.name.lowercase() + "-"), "id ${item.id} should start with ${grade.name.lowercase()}-")
                assertTrue(item.q.isNotBlank(), item.id)
                assertFalse(item.subject == Subject.MATH, "${item.id}: arithmetic is generated, keep the bank for the rest")
                assertEquals(4, item.choices.size, item.id)
                assertEquals(4, item.choices.map { it.trim() }.toSet().size, "${item.id} has duplicate choices")
                // Shuffling must keep pointing at the first choice in the file.
                val shown = item.toQuestion(Random(1))
                assertEquals(item.choices.first(), shown.answer, item.id)
            }
        }
    }

    @Test
    fun `the picker mixes sources and avoids recent questions`() {
        val (bank, _) = loadBank()
        val picker = QuestionPicker(bank, Random(5))
        val seen = (1..200).map { picker.next(Grade.P4) }
        for (source in listOf("math:", "conj:", "p4-")) assertTrue(seen.count { it.id.startsWith(source) } > 20, source)
        assertTrue((1..200).none { picker.next(Grade.P1).id.startsWith("conj:") })

        val allBankIds = bank.itemsFor(Grade.P4).map { it.id }
        repeat(100) {
            assertTrue(picker.next(Grade.P4, recentIds = allBankIds).id !in allBankIds)
        }
    }
}
