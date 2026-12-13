package app.hanzi.writing.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hanzi.core.CustomTextParser
import app.hanzi.writing.AppViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomTextScreen(vm: AppViewModel) {
    var text by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    // Characters the learner chose to leave out.
    var skipped by remember { mutableStateOf(setOf<String>()) }
    val progress by vm.progress.collectAsStateWithLifecycle()
    val learned = progress.reviews.keys
    val result = remember(text) { CustomTextParser.parse(text, vm.repository::isSupported) }
    val chosen = result.practisable.map { it.char }.filter { it !in skipped }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("← Back") }
            Text("Practise your own text", style = MaterialTheme.typography.titleLarge)
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(0.5f).fillMaxHeight()) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Type or paste Chinese text") },
                    placeholder = { Text("e.g. a lesson, a menu, your colleagues' names") },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 22.sp),
                )
                Text(
                    "${text.codePointCount(0, text.length)} / ${CustomTextParser.MAX_INPUT_CHARS} characters" +
                        if (result.truncated) " (only the first ${CustomTextParser.MAX_INPUT_CHARS} are used)" else "",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("List name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(Modifier.weight(0.5f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                Text(
                    "${chosen.size} characters to practise",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    "Tap a character to include or skip it in character practice. Learned characters are marked ✓. " +
                        "Whole-text practice always uses every character, in order.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    result.practisable.forEach { item ->
                        val c = item.char
                        FilterChip(
                            selected = c !in skipped,
                            onClick = { skipped = if (c in skipped) skipped - c else skipped + c },
                            label = { Text(if (c in learned) "$c ✓" else c, fontSize = 24.sp) },
                        )
                    }
                }
                if (result.unsupported.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Not supported yet: ${result.unsupported.joinToString(" ") { it.char }}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { skipped = skipped + result.practisable.map { it.char }.filter { it in learned } },
                        enabled = result.practisable.any { it.char in learned },
                    ) { Text("Skip learned") }
                    OutlinedButton(
                        onClick = { vm.saveCustomList(name, text, result, chosen) },
                        enabled = chosen.isNotEmpty(),
                    ) { Text("Practise characters") }
                    Button(
                        onClick = { vm.saveCustomList(name, text, result, result.practisable.map { it.char }, wholeText = true) },
                        enabled = result.practisable.isNotEmpty(),
                    ) { Text("Learn to write the whole text") }
                }
            }
        }
    }
}
