package ma.assas.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The door behind the guard: one bolt for each question, and how many are off. */
data class Door(val bolts: Int, val off: Int = 0, val open: Boolean = false)

/**
 * The alley at night where the guard stands: sky, wall, lantern, and the door with its bolts. Each right
 * answer pulls one bolt away, so a child sees how far the door is from opening.
 *
 * The plan is [PLAN_HEIGHT] units high and as wide as the screen, with the door and the guard round its middle.
 * It begins under the [statusBar], where only the sky goes on, so the moon does not hide behind the battery.
 */
@Composable
fun Alley(mood: GuardMood, door: Door, modifier: Modifier = Modifier, statusBar: Dp = 0.dp) {
    val pose = rememberGuardPose(mood)
    val off by animateFloatAsState(door.off.toFloat(), spring(stiffness = Spring.StiffnessMediumLow), label = "bolts")
    val opening by animateFloatAsState(if (door.open) 1f else 0f, tween(900), label = "door")
    val flicker by rememberInfiniteTransition(label = "lantern").animateFloat(
        initialValue = .82f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_300), RepeatMode.Reverse),
        label = "flicker",
    )

    Canvas(modifier.clearAndSetSemantics { }) {
        val above = statusBar.toPx()
        val u = (size.height - above) / PLAN_HEIGHT
        withTransform({
            scale(u, u, Offset.Zero)
            translate(size.width / u / 2, above / u)
        }) {
            val half = size.width / u / 2
            drawSky(half, above / u)
            drawWall(half)
            drawLantern(Offset(-206f, 176f), flicker)
            translate(left = -152f, top = 128f) { drawDoor(door.bolts, off, opening) }
            withTransform({
                translate(74f, GROUND + 26f)
                scale(.68f, .68f, Offset.Zero)
            }) { drawGuard(mood, pose.value) }
        }
    }
}

private const val PLAN_HEIGHT = 420f
private const val WALL_TOP = 118f
private const val GROUND = 372f

private fun svg(data: String): Path = PathParser().parsePathString(data).toPath()

private val MOON = svg("M104-84A24 24 0 1 0 126-50 19 19 0 0 1 104-84Z")
private val ARCH = svg("M0 252V110C0 40 40 10 75 0c35 10 75 40 75 110v142Z")
private val TILES = svg("M7 252V112C7 48 44 18 75 9c31 9 68 39 68 103v140")
private val LEAVES = svg("M14 252V114C14 56 48 28 75 20c27 8 61 36 61 94v138Z")
private val LAMP = svg("M-17 0 0-16 17 0Z")
private val GLASS = svg("M-12 2H12L8 36H-8Z")

private fun DrawScope.drawSky(half: Float, above: Float) {
    drawRect(AssasColors.Night, Offset(-half, -above), Size(half * 2, PLAN_HEIGHT + above))
    // The same stars every night: two irrational steps spread them without rows.
    for (i in 1..46) {
        val x = (i * .7548777f % 1f) * 2 * half - half
        val y = 6f - above + (i * .5698403f % 1f) * (108f + above)
        drawCircle(AssasColors.Cream, radius = .9f + i % 3 * .5f, center = Offset(x, y), alpha = .25f + i % 4 * .18f)
    }
    translate(left = 84f, top = 112f) { drawPath(MOON, AssasColors.Cream) }
}

private fun DrawScope.drawWall(half: Float) {
    // Merlons, each in three steps, like the top of an old city wall.
    var x = -half - 56f
    while (x < half) {
        drawRect(AssasColors.Wall, Offset(x + 6, WALL_TOP - 14), Size(44f, 15f))
        drawRect(AssasColors.Wall, Offset(x + 14, WALL_TOP - 24), Size(28f, 11f))
        drawRect(AssasColors.Wall, Offset(x + 22, WALL_TOP - 34), Size(12f, 11f))
        x += 56f
    }
    drawRect(AssasColors.Wall, Offset(-half, WALL_TOP), Size(half * 2, GROUND - WALL_TOP))
    drawRect(AssasColors.WallLow, Offset(-half, GROUND - 62f), Size(half * 2, 62f))
    drawRect(AssasColors.Street, Offset(-half, GROUND), Size(half * 2, PLAN_HEIGHT - GROUND))
}

private fun DrawScope.drawLantern(at: Offset, flicker: Float) {
    drawCircle(
        Brush.radialGradient(listOf(AssasColors.Gold.copy(alpha = .5f * flicker), Color.Transparent), center = at, radius = 92f),
        radius = 92f,
        center = at,
        blendMode = BlendMode.Plus,
    )
    translate(at.x, at.y - 18f) {
        drawLine(AssasColors.Ink, Offset(0f, -34f), Offset(0f, -14f), strokeWidth = 3f)
        drawPath(GLASS, AssasColors.Lamplight)
        drawPath(LAMP, AssasColors.Ink)
        drawRect(AssasColors.Ink, Offset(-9f, 35f), Size(18f, 5f))
    }
}

/** Two leaves in an arch of tiles. [off] bolts are pulled; [opening] goes from shut to wide open. */
private fun DrawScope.drawDoor(bolts: Int, off: Float, opening: Float) {
    drawPath(ARCH, AssasColors.Cream)
    drawPath(TILES, AssasColors.Green, style = Stroke(11f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 9f))))

    clipPath(LEAVES) {
        drawRect(Brush.verticalGradient(listOf(AssasColors.Led, AssasColors.Gold), 20f, 252f), Offset(14f, 14f), Size(122f, 240f))
        val leaf = 61f * (1f - .82f * opening)
        for (left in listOf(14f, 136f - leaf)) {
            drawRect(AssasColors.Green, Offset(left, 14f), Size(leaf, 240f))
            for (row in 0..2) for (stud in 0..2) {
                drawCircle(
                    AssasColors.Cream,
                    radius = 2.2f,
                    center = Offset(left + leaf * (.25f + stud * .25f), 72f + row * 12f),
                    alpha = .45f * (1f - opening),
                )
            }
        }
        drawLine(AssasColors.Ink, Offset(75f, 20f), Offset(75f, 252f), strokeWidth = 3f, alpha = .55f * (1f - opening))
    }

    val step = (132f / bolts).coerceAtMost(32f)
    val thick = (step * .5f).coerceAtMost(15f)
    repeat(bolts) { i ->
        val gone = (off - i).coerceIn(0f, 1f)
        if (gone >= 1f) return@repeat
        val at = Offset(46f + 62f * gone, 118f + i * step)
        drawRoundRect(AssasColors.Gold, at, Size(58f, thick), CornerRadius(thick / 2), alpha = 1f - gone)
        drawRoundRect(AssasColors.Ink, at, Size(58f, thick), CornerRadius(thick / 2), alpha = 1f - gone, style = Stroke(2f))
    }
}
