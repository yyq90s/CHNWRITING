package app.hanzi.writing.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.data.Progress

@Composable
fun ProgressScreen(vm: AppViewModel, progress: Progress) {
    val today = vm.today()
    val learned = progress.reviews.keys
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { vm.back() }) { Text("← Back") }
            Text("Progress", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(16.dp))
        Text("${learned.size} characters learned · streak ${progress.streakDays} day(s)", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(24.dp))
        vm.repository.hskLevels.forEach { level ->
            val list = level.list
            val done = list.count { it in learned }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                Text("HSK ${level.level}", modifier = Modifier.width(80.dp))
                LinearProgressIndicator(progress = { done.toFloat() / list.size }, modifier = Modifier.width(400.dp))
                Text("  $done / ${list.size}")
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("Reviews due", style = MaterialTheme.typography.titleMedium)
        (0..6).forEach { d ->
            val count = progress.reviews.values.count { if (d == 0) it.dueDay <= today else it.dueDay == today + d }
            Text(if (d == 0) "Today: $count" else "In $d day(s): $count", modifier = Modifier.fillMaxWidth())
        }
    }
}
