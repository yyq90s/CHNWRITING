package app.hanzi.writing.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.hanzi.core.HanziCharacter
import kotlinx.coroutines.delay
import kotlin.math.floor

/**
 * Plays the stroke order once each time [playKey] changes.
 * [speed] multiplies the default speed (1 = about 0.6 s per stroke).
 */
@Composable
fun StrokeOrderAnimation(
    character: HanziCharacter,
    playKey: Int,
    modifier: Modifier = Modifier,
    speed: Float = 1f,
    onStrokeChanged: (Int) -> Unit = {},
) {
    val paths = rememberCharacterPaths(character)
    val n = character.strokeCount
    val progress = remember(character.char, playKey) { Animatable(0f) }
    LaunchedEffect(character.char, playKey) {
        delay(300)
        for (i in 0 until n) {
            onStrokeChanged(i)
            val ms = (300 + paths.medianLengths[i] * 0.6f) / speed
            progress.animateTo(i + 1f, tween(durationMillis = ms.toInt(), easing = LinearEasing))
            delay((250 / speed).toLong())
        }
    }
    Canvas(modifier.aspectRatio(1f)) {
        drawPracticeGrid()
        val p = progress.value
        val done = floor(p).toInt()
        inDataSpace {
            for (i in 0 until n) {
                when {
                    i < done -> drawStrokeFill(paths, i, InkColor)
                    i == done -> {
                        drawStrokeFill(paths, i, GuideColor)
                        drawPartialStroke(paths, i, p - done, AnimColor)
                    }
                    else -> drawStrokeFill(paths, i, GuideColor)
                }
            }
        }
    }
}
