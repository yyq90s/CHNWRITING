package app.hanzi.writing.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.hanzi.core.Grade
import app.hanzi.writing.AppViewModel
import app.hanzi.writing.CharacterResult
import app.hanzi.writing.Screen

@Composable
fun ResultScreen(vm: AppViewModel, results: List<CharacterResult>) {
    val weak = results.filter { it.grade == Grade.AGAIN || it.grade == Grade.HARD }.map { it.char }
    Column(Modifier.fillMaxSize().padding(32.dp)) {
        Text("Session complete", style = MaterialTheme.typography.displaySmall)
        Text("${results.size} characters written from memory", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(results) { r ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(r.char, fontSize = 36.sp, modifier = Modifier.width(64.dp))
                    Text(gradeLabel(r.grade), modifier = Modifier.width(140.dp))
                    Text("${r.mistakes} mistake(s)")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (weak.isNotEmpty()) {
                OutlinedButton(onClick = { vm.startChars("Practise again", weak) }) { Text("Practise the ${weak.size} hard ones again") }
            }
            Button(onClick = { vm.open(Screen.Home) }) { Text("Home") }
        }
    }
}

private fun gradeLabel(g: Grade) = when (g) {
    Grade.EASY -> "Perfect"
    Grade.GOOD -> "Good"
    Grade.HARD -> "Hard"
    Grade.AGAIN -> "Try again soon"
}
