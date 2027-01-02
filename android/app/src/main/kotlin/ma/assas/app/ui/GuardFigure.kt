package ma.assas.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics

/** The guard's LED face changes with what he has to say. */
enum class GuardMood { STERN, ASKING, HAPPY, NO, LAUGH, SLEEPY }

/**
 * The guard himself: a robot in a striped djellaba with a pointed hood and an LED face, the same one as
 * on the website. His paths are SVG data on a plan whose origin lies between his feet, so he stays sharp
 * at any size and adds no image files.
 */
@Composable
fun GuardFigure(mood: GuardMood, modifier: Modifier = Modifier) {
    val pose = rememberGuardPose(mood)
    Canvas(
        modifier
            .aspectRatio(GUARD_WIDTH / GUARD_HEIGHT)
            .clearAndSetSemantics { },
    ) {
        val u = size.width / GUARD_WIDTH
        withTransform({
            scale(u, u, Offset.Zero)
            translate(GUARD_WIDTH / 2, GUARD_HEIGHT - 14f)
        }) { drawGuard(mood, pose.value) }
    }
}

internal const val GUARD_WIDTH = 330f
internal const val GUARD_HEIGHT = 424f

/** How far he leans, in degrees, and how high the hand is that says stop, from 0 to 1. */
internal data class GuardPose(val lean: Float = 0f, val hand: Float = 0f)

/** He sways a little, as somebody does who has been standing there all night. Phones without animations keep him still. */
@Composable
internal fun rememberGuardPose(mood: GuardMood): State<GuardPose> {
    val sway by rememberInfiniteTransition(label = "sway").animateFloat(
        initialValue = -1.1f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(tween(3_400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "lean",
    )
    val hand by animateFloatAsState(if (mood == GuardMood.STERN) 1f else 0f, tween(420), label = "hand")
    return remember { derivedStateOf { GuardPose(sway, hand) } }
}

private fun svg(data: String): Path = PathParser().parsePathString(data).toPath()

private object GuardPaths {
    val shoes = svg("M-86-2c-4-20 22-26 60-18v20c-20 12-50 10-60-2ZM86-2c4-20-22-26-60-18v20c20 12 50 10 60-2Z")
    val robe = svg("M-125-14C-120-120-106-190-80-235-100-300-60-372 8-398 30-405 46-392 36-378 78-350 98-290 80-235 106-190 120-120 125-14 70 6-70 6-125-14Z")
    val stripes = svg(
        "M-66-240-112 0M-53-236-90 0M-40-232-67 0M-27-230-44 0M27-230 44 0M40-232 67 0M53-236 90 0M66-240 112 0" +
            "M20-396C-50-370-84-310-74-236M22-396C-24-374-60-330-60-290M24-394C60-370 88-310 74-236M23-396C44-376 62-330 60-290",
    )
    val leftSleeve = svg("M-78-214C-120-190-134-140-128-92l38 6c0-40 8-66 26-84Z")
    val rightSleeve = svg("M78-214c42 24 56 74 50 122l-38 6c0-40-8-66-26-84Z")
}

/** Draws him on his plan; the caller has placed the origin between his feet. */
internal fun DrawScope.drawGuard(mood: GuardMood, pose: GuardPose) {
    val outline = Stroke(width = 5f, join = StrokeJoin.Round)
    drawOval(Color(0x73070312), topLeft = Offset(-150f, -12f), size = Size(300f, 26f))

    rotate(pose.lean, pivot = Offset.Zero) {
        drawPath(GuardPaths.shoes, AssasColors.Slipper)
        drawPath(GuardPaths.shoes, AssasColors.Ink, style = Stroke(3f))

        drawPath(GuardPaths.robe, AssasColors.Robe)
        clipPath(GuardPaths.robe) { drawPath(GuardPaths.stripes, AssasColors.Stripe, style = Stroke(4f)) }
        drawPath(GuardPaths.robe, AssasColors.Ink, style = outline)

        drawRect(AssasColors.Hood, topLeft = Offset(-8f, -214f), size = Size(16f, 210f))
        drawLine(
            AssasColors.Gold,
            Offset(0f, -200f),
            Offset(0f, -10f),
            strokeWidth = 7f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(.1f, 19f)),
        )

        drawOval(AssasColors.Hood, topLeft = Offset(-66f, -344f), size = Size(132f, 128f))
        drawRoundRect(AssasColors.Face, topLeft = Offset(-52f, -326f), size = Size(104f, 92f), cornerRadius = CornerRadius(34f))
        drawEyes(mood)
        drawMouth(open = mood == GuardMood.HAPPY || mood == GuardMood.LAUGH)

        drawPath(GuardPaths.leftSleeve, AssasColors.Robe)
        drawPath(GuardPaths.leftSleeve, AssasColors.Ink, style = outline)
        drawHand(Offset(-130f, -98f), Size(42f, 34f))

        // The other arm hangs, or goes up with an open hand: stop.
        rotate(-146f * pose.hand, pivot = Offset(92f, -205f)) {
            drawPath(GuardPaths.rightSleeve, AssasColors.Robe)
            drawPath(GuardPaths.rightSleeve, AssasColors.Ink, style = outline)
            for ((x, y, h) in FINGERS) drawHand(Offset(x, y), Size(12f, h), corner = 6f)
            drawHand(Offset(84f, -98f), Size(48f, 46f))
        }
    }
}

private val FINGERS = listOf(Triple(84f, -62f, 28f), Triple(96f, -60f, 32f), Triple(108f, -60f, 32f), Triple(120f, -62f, 28f))

private fun DrawScope.drawHand(at: Offset, size: Size, corner: Float = 14f) {
    drawRoundRect(AssasColors.Steel, at, size, CornerRadius(corner))
    drawRoundRect(AssasColors.Ink, at, size, CornerRadius(corner), style = Stroke(4f))
}

/** Five LED bars, taller when he is pleased. */
private fun DrawScope.drawMouth(open: Boolean) {
    val heights = if (open) listOf(8f, 12f, 14f, 12f, 8f) else listOf(4f, 5f, 6f, 5f, 4f)
    heights.forEachIndexed { i, h ->
        drawRoundRect(AssasColors.Led, Offset(-21f + i * 9f, -254f - h / 2), Size(6f, h), CornerRadius(3f))
    }
}

private fun DrawScope.drawEyes(mood: GuardMood) {
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 7f) =
        drawLine(AssasColors.Led, Offset(x1, y1 - 289f), Offset(x2, y2 - 289f), width, StrokeCap.Round)

    /** An arch like a closed smiling eye, or hanging like a tired one. */
    fun arch(centre: Float, up: Boolean) = drawArc(
        color = AssasColors.Led,
        startAngle = if (up) 200f else 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(centre - 11f, if (up) -296f else -302f),
        size = Size(22f, 20f),
        style = Stroke(width = 6.5f, cap = StrokeCap.Round),
    )

    when (mood) {
        GuardMood.STERN -> {
            line(-32f, -6f, -12f, 3f)
            line(32f, -6f, 12f, 3f)
        }
        GuardMood.ASKING -> {
            line(-22f, -7f, -22f, 6f, width = 10f)
            line(22f, -7f, 22f, 6f, width = 10f)
        }
        GuardMood.HAPPY -> {
            arch(-22f, up = true)
            arch(22f, up = true)
        }
        GuardMood.NO -> {
            line(-32f, 0f, -12f, 0f)
            line(12f, 0f, 32f, 0f)
        }
        GuardMood.SLEEPY -> {
            arch(-22f, up = false)
            arch(22f, up = false)
        }
        GuardMood.LAUGH -> {
            line(-31f, -8f, -14f, 0f, width = 6f)
            line(-14f, 0f, -31f, 8f, width = 6f)
            line(31f, -8f, 14f, 0f, width = 6f)
            line(14f, 0f, 31f, 8f, width = 6f)
        }
    }
}
