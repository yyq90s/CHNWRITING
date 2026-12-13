package app.hanzi.writing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanzi.core.Grade
import app.hanzi.core.HanziCharacter
import app.hanzi.core.PracticeMode
import app.hanzi.core.StrokeError
import app.hanzi.core.StrokeFeedback
import app.hanzi.core.WritingSession
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.CharacterResult
import app.hanzi.writing.LearnItem
import app.hanzi.writing.data.Settings
import kotlinx.coroutines.delay

@Composable
fun LearnScreen(vm: AppViewModel, settings: Settings) {
    val items = vm.learnItems
    var index by rememberSaveable { mutableIntStateOf(0) }
    val results = remember { mutableStateListOf<CharacterResult>() }
    if (items.isEmpty()) return
    val item = items[index.coerceIn(0, items.lastIndex)]

    var character by remember(item.char) { mutableStateOf<HanziCharacter?>(null) }
    var missing by remember(item.char) { mutableStateOf(false) }
    LaunchedEffect(item.char) {
        val c = vm.repository.get(item.char)
        character = c
        missing = c == null
    }

    fun next() {
        if (index < items.lastIndex) index++ else vm.finishSession(results.toList())
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("← Back") }
            Text(vm.learnTitle, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            Spacer(Modifier.weight(1f))
            Text("${index + 1} / ${items.size}", style = MaterialTheme.typography.titleMedium)
        }
        LinearProgressIndicator(
            progress = { (index + 1f) / items.size },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        val c = character
        when {
            missing -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No stroke data for ${item.char} yet.", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { next() }) { Text("Skip") }
            }
            c == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else -> CharacterPractice(
                vm = vm,
                item = item,
                character = c,
                settings = settings,
                isLast = index == items.lastIndex,
                onRecorded = { grade, mistakes -> results.add(CharacterResult(item.char, grade, mistakes)) },
                onNext = { next() },
            )
        }
    }
}

@Composable
private fun CharacterPractice(
    vm: AppViewModel,
    item: LearnItem,
    character: HanziCharacter,
    settings: Settings,
    isLast: Boolean,
    onRecorded: (Grade, Int) -> Unit,
    onNext: () -> Unit,
) {
    // New characters: trace first, then write from memory. Reviews: memory only.
    val steps = remember(item) { if (item.isNew) listOf(PracticeMode.TRACE, PracticeMode.QUIZ) else listOf(PracticeMode.QUIZ) }
    var stepIndex by remember(item.char) { mutableIntStateOf(0) }
    var mode by remember(item.char, stepIndex) { mutableStateOf(steps[stepIndex]) }
    var attempt by remember(item.char) { mutableIntStateOf(0) }
    val session = remember(item.char, mode, attempt, settings.strictness) {
        WritingSession(character, mode, settings.strictness)
    }
    var completed by remember(session) { mutableIntStateOf(0) }
    var hint by remember(session) { mutableStateOf<Int?>(null) }
    var message by remember(session) { mutableStateOf<String?>(null) }
    var recorded by remember(item.char) { mutableStateOf(false) }
    var playKey by remember(item.char) { mutableIntStateOf(0) }

    LaunchedEffect(hint) {
        if (hint != null && mode != PracticeMode.TRACE) {
            delay(1200)
            hint = null
        }
    }
    LaunchedEffect(item.char) { vm.speaker.speak(item.char) }

    val isFinalStep = stepIndex == steps.lastIndex
    val done = session.isComplete && completed == character.strokeCount

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        // Left: character card and stroke order.
        Column(Modifier.weight(0.42f).fillMaxHeight()) {
            CharacterCard(
                character = character,
                context = item.context,
                hideCharacter = mode == PracticeMode.QUIZ && !done,
                onSpeak = { vm.speaker.speak(item.char) },
            )
            Spacer(Modifier.height(16.dp))
            if (mode != PracticeMode.QUIZ || done) {
                StrokeOrderAnimation(
                    character = character,
                    playKey = playKey,
                    modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth(),
                )
                TextButton(onClick = { playKey++ }) { Text("Replay stroke order") }
            } else {
                Text(
                    "Write it from memory. After ${WritingSession.HINT_AFTER_MISTAKES} misses on a stroke you get a hint.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        // Right: writing area.
        Column(Modifier.weight(0.58f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PracticeMode.entries.forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(modeLabel(m)) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            WritingPad(
                character = character,
                completedStrokes = completed,
                showOutline = mode == PracticeMode.TRACE,
                hintStroke = hint,
                stylusOnly = settings.stylusOnly,
                enabled = !done,
                onStroke = { points ->
                    when (val f = session.submit(points)) {
                        is StrokeFeedback.Accepted -> {
                            completed = session.currentStroke
                            hint = null
                            message = if (f.characterComplete) "Well done!" else null
                            if (f.characterComplete && mode == PracticeMode.QUIZ && !recorded) {
                                recorded = true
                                val grade = session.grade()
                                vm.recordResult(item.char, grade)
                                onRecorded(grade, session.totalMistakes)
                            }
                        }
                        is StrokeFeedback.Rejected -> {
                            message = errorText(f.error, f.strokeIndex)
                            hint = if (f.showHint) f.strokeIndex else null
                        }
                    }
                },
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                message ?: "Stroke ${(completed + 1).coerceAtMost(character.strokeCount)} of ${character.strokeCount}",
                style = MaterialTheme.typography.titleMedium,
                color = if (message != null && !done) HintColor else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { attempt++ }) { Text("Restart") }
                if (!done) {
                    OutlinedButton(onClick = { hint = session.currentStroke }) { Text("Show next stroke") }
                }
                if (done && !isFinalStep && mode == steps[stepIndex]) {
                    Button(onClick = { stepIndex++ }) { Text("Now write it from memory") }
                } else if (done || recorded) {
                    Button(onClick = onNext) { Text(if (isLast) "Finish" else "Next character") }
                } else {
                    TextButton(onClick = onNext) { Text("Skip") }
                }
            }
        }
    }
}

@Composable
private fun CharacterCard(character: HanziCharacter, context: String?, hideCharacter: Boolean, onSpeak: () -> Unit) {
    val r = character.record
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (hideCharacter) "?" else r.c,
                    fontSize = 64.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.padding(8.dp))
                Column {
                    Text(r.pinyin.joinToString(" / "), fontSize = 28.sp, fontWeight = FontWeight.Medium)
                    Text("${character.strokeCount} strokes · radical ${r.radical}", style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSpeak) { Text("🔊 Listen") }
            }
            if (r.def.isNotBlank()) Text(r.def, style = MaterialTheme.typography.bodyLarge)
            if (context != null) {
                Spacer(Modifier.height(8.dp))
                Text("From your text:", style = MaterialTheme.typography.labelMedium)
                Text(if (hideCharacter) context.replace(r.c, "＿") else context, fontSize = 22.sp)
            } else if (r.examples.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Words:", style = MaterialTheme.typography.labelMedium)
                Text(
                    r.examples.joinToString("   ") { if (hideCharacter) it.replace(r.c, "＿") else it },
                    fontSize = 22.sp,
                )
            }
            if (r.hsk != null) {
                Text(if (r.hsk!! <= 6) "HSK ${r.hsk}" else "HSK 7–9", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun modeLabel(m: PracticeMode) = when (m) {
    PracticeMode.TRACE -> "Trace"
    PracticeMode.HINTED -> "With hints"
    PracticeMode.QUIZ -> "From memory"
}

private fun errorText(e: StrokeError, stroke: Int): String {
    val n = stroke + 1
    return when (e) {
        StrokeError.WRONG_DIRECTION -> "Stroke $n goes the other way."
        StrokeError.WRONG_ORDER -> "That's a later stroke. Write stroke $n first."
        StrokeError.TOO_SHORT -> "Stroke $n is too short."
        StrokeError.WRONG_POSITION -> "Stroke $n is in the wrong place."
        StrokeError.WRONG_SHAPE -> "Stroke $n has the wrong shape."
    }
}
