package ma.assas.core

import ma.assas.core.model.Grade
import ma.assas.core.model.Subject
import ma.assas.core.questions.ConjugationGenerator
import ma.assas.core.questions.Tense
import ma.assas.core.questions.Verb
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ConjugationGeneratorTest {

    private val conjugating = Grade.entries.filter { it >= Grade.P3 }

    @Test
    fun `the first two years have no conjugation`() {
        val generator = ConjugationGenerator(Random(1))
        assertNull(generator.next(Grade.P1))
        assertNull(generator.next(Grade.P2))
    }

    @Test
    fun `every question has four different choices and the right one stands in its table`() {
        for (grade in conjugating) for (seed in 0 until 600) {
            val q = assertNotNull(ConjugationGenerator(Random(seed)).next(grade))
            assertEquals(Subject.FRENCH, q.subject)
            assertEquals(4, q.choices.toSet().size, q.toString())
            assertTrue(q.explanation!!.split(", ").any { it.substringAfter(' ') == q.answer }, q.toString())
            assertFalse(q.prompt.startsWith("Je ") || q.prompt.contains(" je "), q.prompt)
        }
    }

    @Test
    fun `no wrong choice is right for the subject`() {
        // "Tu" and "il" share forms in many tables, so the same word must never stand there twice.
        for (grade in conjugating) for (seed in 0 until 600) {
            val q = ConjugationGenerator(Random(seed)).next(grade)!!
            assertEquals(1, q.choices.count { it == q.answer })
        }
    }

    @Test
    fun `g and c stay soft`() {
        val manger = Verb("manger", "")
        assertEquals("mange manges mange mangeons mangez mangent", manger.forms(Tense.PRESENT).joinToString(" "))
        assertEquals("mangeais mangeais mangeait mangions mangiez mangeaient", manger.forms(Tense.IMPARFAIT).joinToString(" "))
        val lancer = Verb("lancer", "")
        assertEquals("lançons", lancer.forms(Tense.PRESENT)[3])
        assertEquals("lançait", lancer.forms(Tense.IMPARFAIT)[2])
        assertEquals("lancions", lancer.forms(Tense.IMPARFAIT)[3])
        assertEquals("lancerez", lancer.forms(Tense.FUTUR)[4])
    }

    @Test
    fun `the second group takes iss`() {
        val finir = Verb("finir", "")
        assertEquals("finis finis finit finissons finissez finissent", finir.forms(Tense.PRESENT).joinToString(" "))
        assertEquals("finissait", finir.forms(Tense.IMPARFAIT)[2])
        assertEquals("finirait", finir.forms(Tense.CONDITIONNEL)[2])
        assertEquals("a fini", finir.forms(Tense.PASSE_COMPOSE)[2])
    }

    @Test
    fun `verbs of the first group are regular in every other tense`() {
        val parler = Verb("parler", "")
        assertEquals("parlerai parleras parlera parlerons parlerez parleront", parler.forms(Tense.FUTUR).joinToString(" "))
        assertEquals("avons parlé", parler.forms(Tense.PASSE_COMPOSE)[3])
    }
}
