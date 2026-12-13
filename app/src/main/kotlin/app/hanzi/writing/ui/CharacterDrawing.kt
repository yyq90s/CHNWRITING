package app.hanzi.writing.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import app.hanzi.core.CharacterFrame
import app.hanzi.core.HanziCharacter

/** Compose paths for one character, in data space (see [CharacterFrame]). */
class CharacterPaths(character: HanziCharacter) {
    val outlines: List<Path> = character.strokeOutlines.map { PathParser().parsePathString(it).toPath() }
    val medians: List<Path> = character.medians.map { m ->
        Path().apply {
            moveTo(m.first().x.toFloat(), m.first().y.toFloat())
            m.drop(1).forEach { lineTo(it.x.toFloat(), it.y.toFloat()) }
        }
    }
    val medianLengths: List<Float> = medians.map { PathMeasure().apply { setPath(it, false) }.length }
}

@Composable
fun rememberCharacterPaths(character: HanziCharacter): CharacterPaths = remember(character.char) { CharacterPaths(character) }

/** Run [block] in data space: x 0..1024 right, y 900..-124 down the square canvas. */
inline fun DrawScope.inDataSpace(crossinline block: DrawScope.() -> Unit) {
    val s = size.minDimension / CharacterFrame.DATA_SIZE
    withTransform({
        translate(top = CharacterFrame.DATA_TOP.toFloat() * s)
        scale(scaleX = s, scaleY = -s, pivot = Offset.Zero)
    }) { block() }
}

/** The square practice grid (田字格): border, centre cross and diagonals, dashed. */
fun DrawScope.drawPracticeGrid(color: Color = GridColor) {
    val w = size.minDimension
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
    drawRect(color, size = androidx.compose.ui.geometry.Size(w, w), style = Stroke(width = 3f))
    drawLine(color, Offset(w / 2, 0f), Offset(w / 2, w), strokeWidth = 2f, pathEffect = dash)
    drawLine(color, Offset(0f, w / 2), Offset(w, w / 2), strokeWidth = 2f, pathEffect = dash)
    drawLine(color.copy(alpha = 0.5f), Offset(0f, 0f), Offset(w, w), strokeWidth = 1.5f, pathEffect = dash)
    drawLine(color.copy(alpha = 0.5f), Offset(w, 0f), Offset(0f, w), strokeWidth = 1.5f, pathEffect = dash)
}

/** Draw stroke [index] filled. Call inside [inDataSpace]. */
fun DrawScope.drawStrokeFill(paths: CharacterPaths, index: Int, color: Color) {
    drawPath(paths.outlines[index], color)
}

/**
 * Draw the first [fraction] of stroke [index], revealing its outline along the median
 * the way a brush would. Call inside [inDataSpace].
 */
fun DrawScope.drawPartialStroke(paths: CharacterPaths, index: Int, fraction: Float, color: Color) {
    if (fraction <= 0f) return
    if (fraction >= 1f) {
        drawStrokeFill(paths, index, color)
        return
    }
    val segment = Path()
    PathMeasure().apply {
        setPath(paths.medians[index], false)
        getSegment(0f, length * fraction, segment, true)
    }
    clipPath(paths.outlines[index]) {
        drawPath(segment, color, style = Stroke(width = 220f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
