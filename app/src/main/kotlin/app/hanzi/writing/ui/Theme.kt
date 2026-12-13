package app.hanzi.writing.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val InkColor = Color(0xFF1F1F1F)
val GuideColor = Color(0xFFE0D6CC)
val GridColor = Color(0xFFD9A79A)
val HintColor = Color(0xFFD94B3B)
val AnimColor = Color(0xFFB3261E)

@Composable
fun HanziTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFFB3261E),
            secondary = Color(0xFF6D5E0F),
            background = Color(0xFFFFFBF7),
            surface = Color(0xFFFFFBF7),
        ),
        content = content,
    )
}
