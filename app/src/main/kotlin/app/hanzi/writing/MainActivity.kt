package app.hanzi.writing

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hanzi.writing.ui.CustomTextScreen
import app.hanzi.writing.ui.HanziTheme
import app.hanzi.writing.ui.HomeScreen
import app.hanzi.writing.ui.LearnScreen
import app.hanzi.writing.ui.ListsScreen
import app.hanzi.writing.ui.PassageScreen
import app.hanzi.writing.ui.ProgressScreen
import app.hanzi.writing.ui.ResultScreen

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HanziTheme {
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding()) { App(viewModel) }
                }
            }
        }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val progress by vm.progress.collectAsStateWithLifecycle()
    val screen = vm.screen
    BackHandler(enabled = screen != Screen.Home && screen != Screen.Loading) { vm.back() }
    when (screen) {
        Screen.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        Screen.Home -> HomeScreen(vm, progress)
        Screen.Lists -> ListsScreen(vm, progress)
        Screen.CustomText -> CustomTextScreen(vm)
        Screen.Learn -> LearnScreen(vm, progress.settings)
        Screen.Progress -> ProgressScreen(vm, progress)
        Screen.Passage -> PassageScreen(vm, progress)
        is Screen.Result -> ResultScreen(vm, screen.results)
    }
}
