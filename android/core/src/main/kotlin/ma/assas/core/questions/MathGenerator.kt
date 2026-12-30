package ma.assas.core.questions

import ma.assas.core.model.Grade
import ma.assas.core.model.Question
import ma.assas.core.model.Subject
import kotlin.random.Random

/**
 * Makes arithmetic questions on the fly, so the child never runs out and never
 * learns the answers by heart. Difficulty follows the school year.
 *
 * Prompts use digits and symbols only, which read the same in Arabic and French classes.
 */
class MathGenerator(private val random: Random = Random.Default) {

    fun next(grade: Grade): Question {
        val item = when (grade) {
            Grade.P1 -> addSub(maxSum = 20, minTerm = 1)
            Grade.P2 -> addSub(maxSum = 100, minTerm = 5)
            Grade.P3 -> if (random.nextBoolean()) times(2..5) else addSub(maxSum = 1000, minTerm = 50)
            Grade.P4 -> if (random.nextBoolean()) times(3..9) else divide(2..9)
            Grade.P5 -> when (random.nextInt(3)) {
                0 -> timesTwoDigits()
                1 -> divide(3..12)
                else -> percent(listOf(10, 50))
            }
            Grade.P6 -> if (random.nextBoolean()) percent(listOf(10, 20, 25, 50, 75)) else decimals()
            Grade.C1 -> if (random.nextBoolean()) relativeSum() else equationPlus()
            Grade.C2 -> if (random.nextBoolean()) equationTimes() else power()
            Grade.C3 -> if (random.nextBoolean()) equationLinear() else squareRoot()
        }
        return item.toQuestion()
    }

    private class Item(val prompt: String, val answer: String, val wrong: List<String>)

    private fun Item.toQuestion(): Question {
        val choices = (wrong.filter { it != answer }.distinct().take(3) + answer).shuffled(random)
        return Question(
            id = "math:$prompt",
            subject = Subject.MATH,
            prompt = prompt,
            choices = choices,
            answerIndex = choices.indexOf(answer),
            explanation = "$prompt  →  $answer",
        )
    }

    /** Builds three wrong answers near [right], topping up with neighbours if candidates collide. */
    private fun near(right: Int, candidates: List<Int>, allowNegative: Boolean = false): List<String> {
        val picked = LinkedHashSet<Int>()
        for (c in candidates.shuffled(random)) {
            if (picked.size == 3) break
            if (c != right && (allowNegative || c >= 0)) picked += c
        }
        var step = 1
        while (picked.size < 3) {
            val c = right + step
            if (c != right) picked += c
            step++
        }
        return picked.map(::show)
    }

    private fun show(n: Int): String = if (n < 0) "$MINUS${-n}" else n.toString()

    private fun addSub(maxSum: Int, minTerm: Int): Item {
        val a = random.nextInt(minTerm, maxSum - minTerm)
        val b = random.nextInt(minTerm, maxSum - a + 1).coerceAtLeast(1)
        val sum = a + b
        return if (random.nextBoolean()) {
            Item("$a + $b = ?", show(sum), near(sum, listOf(sum + 1, sum - 1, sum + 10, sum - 10, sum + 2)))
        } else {
            Item("$sum $MINUS $b = ?", show(a), near(a, listOf(a + 1, a - 1, a + 10, a - 10, a + 2)))
        }
    }

    private fun times(range: IntRange): Item {
        val a = random.nextInt(range.first, range.last + 1)
        val b = random.nextInt(2, 10)
        val r = a * b
        return Item("$a × $b = ?", show(r), near(r, listOf(a * (b + 1), a * (b - 1), (a + 1) * b, (a - 1) * b, r + 2)))
    }

    private fun divide(range: IntRange): Item {
        val divisor = random.nextInt(range.first, range.last + 1)
        val quotient = random.nextInt(2, 13)
        return Item(
            "${divisor * quotient} ÷ $divisor = ?",
            show(quotient),
            near(quotient, listOf(quotient + 1, quotient - 1, quotient + 2, divisor, quotient * 2)),
        )
    }

    private fun timesTwoDigits(): Item {
        val a = random.nextInt(11, 60)
        val b = random.nextInt(3, 10)
        val r = a * b
        return Item("$a × $b = ?", show(r), near(r, listOf(r + b, r - b, r + 10, r - 10, a * (b + 1))))
    }

    private fun percent(rates: List<Int>): Item {
        val p = rates.random(random)
        // Keep the result a whole number: quarters need a multiple of 4.
        val n = if (p == 25 || p == 75) 4 * random.nextInt(5, 51) else 10 * random.nextInt(2, 31)
        val r = p * n / 100
        return Item("$p% × $n = ?", show(r), near(r, listOf(r * 2, r + p, r + 5, r - 5, n - r, r + 10)))
    }

    private fun decimals(): Item {
        // Work in tenths so floating point never shows up: 2,5 + 1,7 = 4,2
        val a = random.nextInt(11, 100)
        val b = random.nextInt(11, 100)
        val r = a + b
        fun tenths(n: Int) = "${n / 10},${n % 10}"
        val wrong = listOf(r + 10, r - 10, r + 1, r - 1, r + 9).filter { it > 0 && it != r }.shuffled(random).take(3)
        return Item("${tenths(a)} + ${tenths(b)} = ?", tenths(r), wrong.map(::tenths))
    }

    private fun relativeSum(): Item {
        val a = random.nextInt(2, 15)
        val b = random.nextInt(2, 15)
        val r = b - a
        return Item("($MINUS$a) + $b = ?", show(r), near(r, listOf(-r, a + b, -(a + b), r + 1, r - 1), allowNegative = true))
    }

    private fun equationPlus(): Item {
        val a = random.nextInt(2, 12)
        val b = random.nextInt(-3, 12)
        val x = b - a
        return Item("x + $a = ${show(b)}", "x = ${show(x)}", near(x, listOf(-x, a + b, x + 1, x - 1, x - 2), true).map { "x = $it" })
    }

    private fun equationTimes(): Item {
        val a = random.nextInt(2, 10)
        val x = random.nextInt(-9, 10).let { if (it == 0) 4 else it }
        return Item("${a}x = ${show(a * x)}", "x = ${show(x)}", near(x, listOf(-x, x + 1, x - 1, a * x, x + a), true).map { "x = $it" })
    }

    private fun power(): Item {
        val base = random.nextInt(2, 6)
        val exp = random.nextInt(2, if (base <= 3) 6 else 4)
        var r = 1
        repeat(exp) { r *= base }
        return Item("$base${SUPERSCRIPT[exp]} = ?", show(r), near(r, listOf(base * exp, r - base, r + base, r * base, r / base)))
    }

    private fun equationLinear(): Item {
        val a = random.nextInt(2, 8)
        val x = random.nextInt(-6, 9).let { if (it == 0) 3 else it }
        val b = random.nextInt(1, 12)
        val c = a * x + b
        return Item("${a}x + $b = ${show(c)}", "x = ${show(x)}", near(x, listOf(-x, x + 1, x - 1, x + 2, c - b), true).map { "x = $it" })
    }

    private fun squareRoot(): Item {
        val r = random.nextInt(2, 16)
        return Item("√${r * r} = ?", show(r), near(r, listOf(r + 1, r - 1, r * 2, r + 2, r * r / 2)))
    }

    private companion object {
        const val MINUS = "−"
        val SUPERSCRIPT = mapOf(2 to "²", 3 to "³", 4 to "⁴", 5 to "⁵")
    }
}
