package ma.assas.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics

/** The guard's LED face changes with what he has to say. */
enum class GuardMood { STERN, ASKING, HAPPY, NO, LAUGH, SLEEPY }

/**
 * The guard himself: a robot in a striped djellaba with a hood and an LED face.
 * Drawn in code on a 200 x 240 grid so it stays sharp at any size and adds no image files.
 */
@Composable
fun GuardFigure(mood: GuardMood, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .aspectRatio(200f / 240f)
            .clearAndSetSemantics { },
    ) {
        val u = size.width / 200f
        fun p(x: Float, y: Float) = Offset(x * u, y * u)

        // Djellaba
        val robe = Path().apply {
            moveTo(60 * u, 100 * u)
            cubicTo(30 * u, 140 * u, 22 * u, 190 * u, 20 * u, 232 * u)
            lineTo(180 * u, 232 * u)
            cubicTo(178 * u, 190 * u, 170 * u, 140 * u, 140 * u, 100 * u)
            close()
        }
        drawPath(robe, AssasColors.Robe)
        clipPath(robe) {
            for (x in listOf(48f, 64f, 80f, 120f, 136f, 152f)) {
                val lean = (x - 100f) * 0.45f
                drawLine(AssasColors.Stripe, p(x, 100f), p(x + lean, 236f), strokeWidth = 2.5f * u)
            }
        }
        drawPath(robe, AssasColors.Ink, style = Stroke(width = 3f * u))
        drawRect(AssasColors.Hood, topLeft = p(95f, 112f), size = Size(10 * u, 120 * u))
        for (y in 0..6) drawCircle(AssasColors.Gold, radius = 2.4f * u, center = p(100f, 124f + y * 16f))

        // Hood and face
        drawOval(AssasColors.Hood, topLeft = p(52f, 14f), size = Size(96 * u, 100 * u))
        drawRoundRect(
            AssasColors.Face,
            topLeft = p(62f, 36f),
            size = Size(76 * u, 64 * u),
            cornerRadius = CornerRadius(24 * u, 24 * u),
        )
        drawEyes(mood, u)

        // Mouth: five LED bars, taller when he is pleased
        val tall = if (mood == GuardMood.HAPPY || mood == GuardMood.LAUGH) 1f else 0.35f
        listOf(8f, 12f, 14f, 12f, 8f).forEachIndexed { i, h ->
            val x = 86f + i * 7f
            drawLine(
                AssasColors.Led,
                p(x, 86f - h * tall / 2),
                p(x, 86f + h * tall / 2),
                strokeWidth = 4f * u,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawEyes(mood: GuardMood, u: Float) {
    val led = AssasColors.Led
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float) =
        drawLine(led, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), strokeWidth = w * u, cap = StrokeCap.Round)

    fun arc(left: Float, top: Float, smile: Boolean) = drawArc(
        color = led,
        startAngle = if (smile) 180f else 0f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(left * u, top * u),
        size = Size(16 * u, 14 * u),
        style = Stroke(width = 5f * u, cap = StrokeCap.Round),
    )

    when (mood) {
        GuardMood.STERN -> {
            line(74f, 56f, 90f, 64f, 6f)
            line(126f, 56f, 110f, 64f, 6f)
        }
        GuardMood.ASKING -> {
            line(82f, 54f, 82f, 66f, 9f)
            line(118f, 54f, 118f, 66f, 9f)
        }
        GuardMood.HAPPY -> {
            arc(74f, 56f, smile = true)
            arc(110f, 56f, smile = true)
        }
        GuardMood.NO -> {
            line(74f, 60f, 90f, 60f, 6f)
            line(110f, 60f, 126f, 60f, 6f)
        }
        GuardMood.SLEEPY -> {
            arc(74f, 50f, smile = false)
            arc(110f, 50f, smile = false)
        }
        GuardMood.LAUGH -> {
            line(74f, 54f, 88f, 60f, 5f)
            line(88f, 60f, 74f, 66f, 5f)
            line(126f, 54f, 112f, 60f, 5f)
            line(112f, 60f, 126f, 66f, 5f)
        }
    }
}
