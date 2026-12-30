package ma.assas.core

import ma.assas.core.model.Grade
import ma.assas.core.model.Subject
import ma.assas.core.questions.MathGenerator
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MathGeneratorTest {

    @Test
    fun `every grade yields well-formed questions`() {
        val generator = MathGenerator(Random(42))
        for (grade in Grade.entries) {
            repeat(500) {
                val q = generator.next(grade)
                assertEquals(Subject.MATH, q.subject)
                assertEquals(4, q.choices.size, "$grade: ${q.prompt} -> ${q.choices}")
                assertEquals(4, q.choices.toSet().size, "$grade: duplicate choices in ${q.choices}")
                assertTrue(q.answerIndex in q.choices.indices)
            }
        }
    }

    @Test
    fun `additions and subtractions are right`() {
        val generator = MathGenerator(Random(7))
        val sum = Regex("""(\d+) \+ (\d+) = \?""")
        val diff = Regex("""(\d+) − (\d+) = \?""")
        repeat(2000) {
            val q = generator.next(if (it % 2 == 0) Grade.P1 else Grade.P2)
            sum.matchEntire(q.prompt)?.let { m ->
                assertEquals(m.groupValues[1].toInt() + m.groupValues[2].toInt(), q.answer.toInt(), q.prompt)
            }
            diff.matchEntire(q.prompt)?.let { m ->
                val expected = m.groupValues[1].toInt() - m.groupValues[2].toInt()
                assertTrue(expected >= 0, "negative result in primary school: ${q.prompt}")
                assertEquals(expected, q.answer.toInt(), q.prompt)
            }
        }
    }

    @Test
    fun `multiplications divisions and percentages are right`() {
        val generator = MathGenerator(Random(11))
        val times = Regex("""(\d+) × (\d+) = \?""")
        val div = Regex("""(\d+) ÷ (\d+) = \?""")
        val pct = Regex("""(\d+)% × (\d+) = \?""")
        repeat(3000) {
            val q = generator.next(listOf(Grade.P3, Grade.P4, Grade.P5, Grade.P6)[it % 4])
            times.matchEntire(q.prompt)?.let { m ->
                assertEquals(m.groupValues[1].toInt() * m.groupValues[2].toInt(), q.answer.toInt(), q.prompt)
            }
            div.matchEntire(q.prompt)?.let { m ->
                val (a, b) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
                assertEquals(0, a % b, "not an exact division: ${q.prompt}")
                assertEquals(a / b, q.answer.toInt(), q.prompt)
            }
            pct.matchEntire(q.prompt)?.let { m ->
                val (p, n) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
                assertEquals(0, (p * n) % 100, "percentage is not whole: ${q.prompt}")
                assertEquals(p * n / 100, q.answer.toInt(), q.prompt)
            }
        }
    }

    @Test
    fun `equations are solved correctly`() {
        val generator = MathGenerator(Random(3))
        fun num(s: String) = s.replace("−", "-").toInt()
        val linear = Regex("""(\d+)x \+ (\d+) = (−?\d+)""")
        val scaled = Regex("""(\d+)x = (−?\d+)""")
        val shifted = Regex("""x \+ (\d+) = (−?\d+)""")
        repeat(3000) {
            val q = generator.next(listOf(Grade.C1, Grade.C2, Grade.C3)[it % 3])
            if (!q.answer.startsWith("x = ")) return@repeat
            val x = num(q.answer.removePrefix("x = "))
            linear.matchEntire(q.prompt)?.let { m ->
                assertEquals(num(m.groupValues[3]), m.groupValues[1].toInt() * x + m.groupValues[2].toInt(), q.prompt)
            }
            scaled.matchEntire(q.prompt)?.let { m ->
                assertEquals(num(m.groupValues[2]), m.groupValues[1].toInt() * x, q.prompt)
            }
            shifted.matchEntire(q.prompt)?.let { m ->
                assertEquals(num(m.groupValues[2]), x + m.groupValues[1].toInt(), q.prompt)
            }
        }
    }
}
