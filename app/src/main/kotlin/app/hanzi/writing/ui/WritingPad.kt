package app.hanzi.writing.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import app.hanzi.core.CharacterFrame
import app.hanzi.core.HanziCharacter
import app.hanzi.core.Point

/**
 * Square writing area. Draws the grid, the optional trace outline, the strokes already
 * accepted and the learner's live ink, and reports each finished stroke in data space.
 *
 * @param completedStrokes number of strokes already accepted (drawn as clean strokes)
 * @param showOutline true in trace mode: all strokes shown in light grey
 * @param hintStroke stroke to flash as a hint, or null
 * @param stylusOnly ignore finger and palm input
 */
@Composable
fun WritingPad(
    character: HanziCharacter,
    completedStrokes: Int,
    showOutline: Boolean,
    hintStroke: Int?,
    stylusOnly: Boolean,
    enabled: Boolean,
    onStroke: (List<Point>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val paths = rememberCharacterPaths(character)
    val ink = remember { mutableStateListOf<Offset>() }
    val currentOnStroke by rememberUpdatedState(onStroke)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentStylusOnly by rememberUpdatedState(stylusOnly)

    Canvas(
        modifier
            .aspectRatio(1f)
            .pointerInput(character.char) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (!currentEnabled) return@awaitEachGesture
                    if (currentStylusOnly && down.type != PointerType.Stylus && down.type != PointerType.Eraser) {
                        return@awaitEachGesture
                    }
                    ink.clear()
                    ink.add(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        change.historical.forEach { ink.add(it.position) }
                        ink.add(change.position)
                        change.consume()
                        if (!change.pressed) break
                    }
                    val frame = CharacterFrame(size.width.coerceAtMost(size.height).toFloat())
                    val points = ink.map { frame.toData(it.x, it.y) }
                    ink.clear()
                    currentOnStroke(points)
                }
            },
    ) {
        drawPracticeGrid()
        inDataSpace {
            if (showOutline) {
                for (i in 0 until character.strokeCount) drawStrokeFill(paths, i, GuideColor)
            }
            for (i in 0 until completedStrokes.coerceAtMost(character.strokeCount)) drawStrokeFill(paths, i, InkColor)
            if (hintStroke != null && hintStroke < character.strokeCount) {
                drawStrokeFill(paths, hintStroke, HintColor.copy(alpha = 0.55f))
            }
        }
        if (ink.size > 1) {
            val path = Path().apply {
                moveTo(ink.first().x, ink.first().y)
                ink.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path,
                InkColor,
                style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
