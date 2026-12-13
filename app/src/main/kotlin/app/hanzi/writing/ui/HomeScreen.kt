package app.hanzi.writing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.hanzi.core.Strictness
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.Screen
import app.hanzi.writing.data.Progress

@Composable
fun HomeScreen(vm: AppViewModel, progress: Progress) {
    val plan = vm.todayPlan(progress)
    val today = vm.today()
    val doneToday = if (progress.doneDay == today) progress.doneToday else 0
    Row(Modifier.fillMaxSize().padding(32.dp), horizontalArrangement = Arrangement.spacedBy(32.dp)) {
        Column(Modifier.weight(0.55f)) {
            Text("Hanzi Writing", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(24.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp)) {
                    Text("Today", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    Text("${plan.reviews.size} to review · ${plan.newChars.size} new", style = MaterialTheme.typography.titleMedium)
                    if (plan.newChars.isNotEmpty()) {
                        Text("New: ${plan.newChars.joinToString(" ")}", style = MaterialTheme.typography.headlineMedium)
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { vm.startToday() }, enabled = plan.all.isNotEmpty()) {
                        Text(if (plan.all.isEmpty()) "All done for today" else "Start today's practice")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Done today: $doneToday · Streak: ${progress.streakDays} day(s)", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                NavCard("HSK characters", "Browse levels 1–3", Modifier.weight(1f)) { vm.open(Screen.Lists) }
                NavCard("My own text", "Practise any Chinese text", Modifier.weight(1f)) { vm.open(Screen.CustomText) }
                NavCard("Progress", "${progress.reviews.size} learned", Modifier.weight(1f)) { vm.open(Screen.Progress) }
            }
        }
        Column(Modifier.weight(0.45f).verticalScroll(rememberScrollState())) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(16.dp))
            Text("Checking", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Strictness.entries.forEach { s ->
                    FilterChip(
                        selected = progress.settings.strictness == s,
                        onClick = { vm.updateSettings { it.copy(strictness = s) } },
                        label = { Text(s.name.lowercase().replaceFirstChar { c -> c.uppercase() }) },
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("Start new characters from", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..3).forEach { lv ->
                    FilterChip(
                        selected = progress.settings.level == lv,
                        onClick = { vm.updateSettings { it.copy(level = lv) } },
                        label = { Text("HSK $lv") },
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text("New characters per day", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 5, 10, 15).forEach { n ->
                    FilterChip(
                        selected = progress.settings.newPerDay == n,
                        onClick = { vm.updateSettings { it.copy(newPerDay = n) } },
                        label = { Text("$n") },
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Stylus only", style = MaterialTheme.typography.titleSmall)
                    Text("Ignore fingers and palm while writing", style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = progress.settings.stylusOnly,
                    onCheckedChange = { v -> vm.updateSettings { it.copy(stylusOnly = v) } },
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(
                "Stroke data: Make Me a Hanzi (Arphic Public License) via hanzi-writer-data. " +
                    "Dictionary: Make Me a Hanzi (LGPL). HSK 3.0 list: ivankra/hsk30 (MIT).",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun NavCard(title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
    }
}
