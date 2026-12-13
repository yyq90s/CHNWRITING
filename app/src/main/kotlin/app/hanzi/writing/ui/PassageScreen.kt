package app.hanzi.writing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanzi.core.Grade
import app.hanzi.core.HanziCharacter
import app.hanzi.core.PassageLevel
import app.hanzi.core.PassageParser
import app.hanzi.core.PassageProgress
import app.hanzi.core.PassageRules
import app.hanzi.core.PassageTarget
import app.hanzi.core.PassageToken
import app.hanzi.core.PracticeMode
import app.hanzi.core.StrokeError
import app.hanzi.core.StrokeFeedback
import app.hanzi.core.WritingSession
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.data.Progress
import kotlinx.coroutines.delay

/**
 * Whole-text practice: the learner writes every character of their text in order,
 * segment by segment, with hints shrinking over four levels, then the whole text from memory.
 */
@Composable
fun PassageScreen(vm: AppViewModel, progress: Progress) {
    val list = vm.passageList ?: return
    val passage = remember(list.id) { PassageParser.parse(list.sourceText, vm.repository::isSupported) }
    var pp by remember(list.id) {
        val saved = progress.customLists.firstOrNull { it.id == list.id }?.passage
        mutableStateOf(saved?.takeIf { it.levels.size == passage.segments.size } ?: PassageProgress.start(passage))
    }
    var characters by remember(list.id) { mutableStateOf<Map<String, HanziCharacter>?>(null) }
    LaunchedEffect(list.id) {
        characters = passage.uniqueChars.mapNotNull { c -> vm.repository.get(c)?.let { c to it } }.toMap()
    }
    val known = remember(progress.reviews) { progress.reviews.filterValues { it.reps >= 2 }.keys }
    var runCount by remember(list.id) { mutableIntStateOf(0) }
    // Message shown between runs; null while writing.
    var outcome by remember(list.id) { mutableStateOf<String?>(null) }

    val target = PassageRules.target(pp)

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("← Back") }
            Text(list.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
            Spacer(Modifier.weight(1f))
            Text(targetLabel(target, passage.segments.size), style = MaterialTheme.typography.titleMedium)
        }
        LinearProgressIndicator(
            progress = { PassageRules.completion(pp) },
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        )
        val chars = characters
        when {
            chars == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            target == PassageTarget.Done -> PassageDone(
                text = passage.text,
                onAgain = {
                    pp = pp.copy(finalPassed = false)
                    vm.savePassageProgress(list.id, pp)
                },
                onBack = { vm.back() },
            )
            outcome != null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(80.dp))
                Text(outcome!!, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(24.dp))
                Button(onClick = { outcome = null; runCount++ }) { Text("Continue") }
            }
            else -> {
                val (tokens, level) = when (target) {
                    is PassageTarget.Segment -> passage.segments[target.index].tokens to target.level
                    else -> passage.tokens to PassageLevel.RECALL
                }
                key(runCount, target) {
                    PassageRun(
                        vm = vm,
                        tokens = tokens,
                        level = level,
                        characters = chars,
                        known = known,
                        stylusOnly = progress.settings.stylusOnly,
                        strictness = progress.settings.strictness,
                        onFinished = { written, mistakes, usedHint, grades ->
                            when (target) {
                                is PassageTarget.Segment -> {
                                    val (next, result) = PassageRules.afterSegment(pp, target.index, written, mistakes, usedHint)
                                    pp = next
                                    outcome = when {
                                        result.passed && result.newLevel > PassageProgress.MASTERED - 1 ->
                                            "Section ${target.index + 1} mastered!"
                                        result.passed -> "Well done! Next: level ${result.newLevel}, ${PassageLevel.of(result.newLevel).label.lowercase()}."
                                        usedHint -> "You needed a hint. Let's write this section once more at the same level."
                                        else -> "$mistakes mistakes. Let's write this section once more at the same level."
                                    }
                                }
                                else -> {
                                    val (next, ok) = PassageRules.afterWholePassage(pp, written, mistakes, usedHint)
                                    pp = next
                                    if (ok) vm.recordResults(grades)
                                    outcome = if (ok) "You wrote the whole text from memory!" else "Almost there. Try the whole text once more."
                                }
                            }
                            vm.savePassageProgress(list.id, pp)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassageRun(
    vm: AppViewModel,
    tokens: List<PassageToken>,
    level: PassageLevel,
    characters: Map<String, HanziCharacter>,
    known: Set<String>,
    stylusOnly: Boolean,
    strictness: app.hanzi.core.Strictness,
    onFinished: (written: Int, mistakes: Int, usedHint: Boolean, grades: Map<String, Grade>) -> Unit,
) {
    val written = remember(tokens) { tokens.filterIsInstance<PassageToken.Write>() }
    var pos by remember { mutableIntStateOf(0) }
    var mistakes by remember { mutableIntStateOf(0) }
    var usedHint by remember { mutableStateOf(false) }
    val grades = remember { mutableStateMapOf<String, Grade>() }
    val runText = remember(tokens) { tokens.joinToString("") { it.text } }

    LaunchedEffect(Unit) { vm.speaker.speak(runText) }

    val current = written.getOrNull(pos)
    val character = current?.let { characters[it.text] }
    val mode = if (current == null) PracticeMode.QUIZ else level.modeFor(current.text in known)

    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        // Left: the text, with help that depends on the level.
        Column(Modifier.weight(0.45f).fillMaxHeight().verticalScroll(rememberScrollState())) {
            Text("Level ${level.number}: ${level.label}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            FlowRow(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                tokens.forEach { t ->
                    when (t) {
                        is PassageToken.Fixed ->
                            if (t.text == "\n") Box(Modifier.fillMaxWidth()) else FixedCell(t.text)
                        is PassageToken.Write -> {
                            val k = written.indexOf(t)
                            val pinyin = characters[t.text]?.record?.pinyin?.firstOrNull().orEmpty()
                            WriteCell(
                                char = t.text,
                                pinyin = pinyin,
                                state = when {
                                    k < pos -> CellState.DONE
                                    k == pos -> CellState.CURRENT
                                    else -> CellState.UPCOMING
                                },
                                level = level,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = { vm.speaker.speak(runText) }) { Text("🔊 Listen to this part") }
            if (character != null && level != PassageLevel.RECALL) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(character.record.pinyin.joinToString(" / "), fontSize = 24.sp)
                        if (character.record.def.isNotBlank()) Text(character.record.def, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Right: write the current character.
        Column(Modifier.weight(0.55f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${pos.coerceAtMost(written.size)} / ${written.size} written · $mistakes mistakes", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            if (current != null && character != null) {
                key(pos) {
                    CharacterWriter(
                        character = character,
                        mode = mode,
                        strictness = strictness,
                        stylusOnly = stylusOnly,
                        onMistake = { mistakes++ },
                        onHint = { usedHint = true },
                        onDone = { grade ->
                            val prev = grades[current.text]
                            if (prev == null || grade.ordinal < prev.ordinal) grades[current.text] = grade
                            pos++
                            if (pos >= written.size) onFinished(written.size, mistakes, usedHint, grades.toMap())
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else if (current != null) {
                // No stroke data (should not happen: unsupported characters are filled in). Skip it.
                LaunchedEffect(pos) {
                    pos++
                    if (pos >= written.size) onFinished(written.size, mistakes, usedHint, grades.toMap())
                }
            }
        }
    }
}

/** Writing pad for one character inside a passage run. */
@Composable
private fun CharacterWriter(
    character: HanziCharacter,
    mode: PracticeMode,
    strictness: app.hanzi.core.Strictness,
    stylusOnly: Boolean,
    onMistake: () -> Unit,
    onHint: () -> Unit,
    onDone: (Grade) -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = remember { WritingSession(character, mode, strictness) }
    var completed by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf<Int?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(hint) {
        if (hint != null && mode != PracticeMode.TRACE) {
            delay(1200)
            hint = null
        }
    }
    LaunchedEffect(finished) {
        if (finished) {
            delay(350)
            onDone(session.grade())
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        WritingPad(
            character = character,
            completedStrokes = completed,
            showOutline = mode == PracticeMode.TRACE,
            hintStroke = hint,
            stylusOnly = stylusOnly,
            enabled = !finished,
            onStroke = { points ->
                when (val f = session.submit(points)) {
                    is StrokeFeedback.Accepted -> {
                        completed = session.currentStroke
                        hint = null
                        message = null
                        if (f.characterComplete) finished = true
                    }
                    is StrokeFeedback.Rejected -> {
                        onMistake()
                        message = strokeErrorText(f.error, f.strokeIndex)
                        if (f.showHint) {
                            hint = f.strokeIndex
                            // In trace and hinted modes the hint is part of the level, not extra help.
                            if (mode == PracticeMode.QUIZ) onHint()
                        }
                    }
                }
            },
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.height(8.dp))
        Text(message ?: " ", color = HintColor, style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = { hint = session.currentStroke; onHint() }, enabled = !finished) { Text("Show next stroke") }
    }
}

private enum class CellState { DONE, CURRENT, UPCOMING }

@Composable
private fun WriteCell(char: String, pinyin: String, state: CellState, level: PassageLevel) {
    val showPinyin = level.upcoming != PassageLevel.Upcoming.BLANK
    val shown = when (state) {
        CellState.DONE -> char
        CellState.CURRENT, CellState.UPCOMING -> if (level.upcoming == PassageLevel.Upcoming.CHARACTER) char else ""
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(if (showPinyin) pinyin else " ", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier
                .size(44.dp)
                .background(
                    if (state == CellState.CURRENT) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    RoundedCornerShape(6.dp),
                )
                .border(1.dp, if (state == CellState.CURRENT) MaterialTheme.colorScheme.primary else GridColor, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                shown,
                fontSize = 26.sp,
                color = if (state == CellState.DONE) InkColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FixedCell(text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(" ", fontSize = 12.sp)
        Box(Modifier.height(44.dp), contentAlignment = Alignment.Center) { Text(text, fontSize = 26.sp) }
    }
}

@Composable
private fun PassageDone(text: String, onAgain: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text("You can write this whole text from memory.", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text(text, fontSize = 26.sp, lineHeight = 40.sp)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onAgain) { Text("Write it again from memory") }
            OutlinedButton(onClick = onBack) { Text("Back to my lists") }
        }
    }
}

private fun targetLabel(target: PassageTarget, segments: Int): String = when (target) {
    is PassageTarget.Segment -> "Section ${target.index + 1} of $segments"
    PassageTarget.WholePassage -> "Final: the whole text"
    PassageTarget.Done -> "Mastered"
}

internal fun strokeErrorText(e: StrokeError, stroke: Int): String {
    val n = stroke + 1
    return when (e) {
        StrokeError.WRONG_DIRECTION -> "Stroke $n goes the other way."
        StrokeError.WRONG_ORDER -> "That's a later stroke. Write stroke $n first."
        StrokeError.TOO_SHORT -> "Stroke $n is too short."
        StrokeError.WRONG_POSITION -> "Stroke $n is in the wrong place."
        StrokeError.WRONG_SHAPE -> "Stroke $n has the wrong shape."
    }
}
