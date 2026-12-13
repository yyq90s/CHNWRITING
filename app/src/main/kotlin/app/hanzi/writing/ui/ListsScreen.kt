package app.hanzi.writing.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanzi.core.PassageRules
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.Screen
import app.hanzi.writing.data.Progress

@Composable
fun ListsScreen(vm: AppViewModel, progress: Progress) {
    var level by rememberSaveable { mutableIntStateOf(progress.settings.level) }
    val chars = vm.repository.hskLevels.firstOrNull { it.level == level }?.list.orEmpty()
    val learned = progress.reviews.keys
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("← Back") }
            Text("Characters", style = MaterialTheme.typography.titleLarge)
        }
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
            Column(Modifier.weight(0.62f).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    vm.repository.hskLevels.forEach { l ->
                        FilterChip(selected = level == l.level, onClick = { level = l.level }, label = { Text("HSK ${l.level}") })
                    }
                    Spacer(Modifier.weight(1f))
                    val next = chars.filter { it !in learned }.take(10)
                    Button(onClick = { vm.startChars("HSK $level", next) }, enabled = next.isNotEmpty()) {
                        Text("Practise next ${next.size} new")
                    }
                }
                Text(
                    "${chars.count { it in learned }} of ${chars.size} learned. Tap a character to practise it.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                LazyVerticalGrid(columns = GridCells.Adaptive(64.dp), modifier = Modifier.fillMaxSize()) {
                    items(chars) { c ->
                        val known = c in learned
                        Box(
                            Modifier
                                .padding(4.dp)
                                .aspectRatio(1f)
                                .background(
                                    if (known) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(8.dp),
                                )
                                .clickable { vm.startChars("HSK $level", listOf(c)) },
                            contentAlignment = Alignment.Center,
                        ) { Text(c, fontSize = 30.sp) }
                    }
                }
            }
            Column(Modifier.weight(0.38f).fillMaxHeight()) {
                Text("My lists", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { vm.open(Screen.CustomText) }, modifier = Modifier.fillMaxWidth()) {
                    Text("+ New list from my own text")
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(progress.customLists, key = { it.id }) { list ->
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(list.name, style = MaterialTheme.typography.titleSmall)
                                Text(list.chars.joinToString(""), fontSize = 20.sp, maxLines = 2)
                                list.passage?.let { pp ->
                                    Text(
                                        "Whole text: ${(PassageRules.completion(pp) * 100).toInt()}%" + if (pp.finalPassed) " ✓" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { vm.startPassage(list) }) { Text("Whole text") }
                                    OutlinedButton(onClick = { vm.startCustomList(list) }) { Text("Characters") }
                                    OutlinedButton(onClick = { vm.deleteCustomList(list.id) }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
