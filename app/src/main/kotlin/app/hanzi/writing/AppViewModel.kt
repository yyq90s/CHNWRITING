package app.hanzi.writing

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.hanzi.core.CustomTextResult
import app.hanzi.core.DailyPlanner
import app.hanzi.core.Grade
import app.hanzi.core.PassageProgress
import app.hanzi.core.Scheduler
import app.hanzi.writing.data.CharacterRepository
import app.hanzi.writing.data.CustomList
import app.hanzi.writing.data.Progress
import app.hanzi.writing.data.ProgressStore
import app.hanzi.writing.data.Settings
import app.hanzi.writing.data.Speaker
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Loading : Screen
    data object Home : Screen
    data object Lists : Screen
    data object CustomText : Screen
    data object Learn : Screen
    data object Progress : Screen
    data object Passage : Screen
    data class Result(val results: List<CharacterResult>) : Screen
}

/** One character queued for practice. */
data class LearnItem(
    val char: String,
    /** Sentence from the learner's own text, if the character came from a custom list. */
    val context: String? = null,
    /** New characters get a traced round before the quiz round. */
    val isNew: Boolean,
)

data class CharacterResult(val char: String, val grade: Grade, val mistakes: Int)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repository = CharacterRepository(app.assets)
    private val store = ProgressStore(app.filesDir)
    val speaker = Speaker(app)

    val progress: StateFlow<Progress> = store.state

    var screen by mutableStateOf<Screen>(Screen.Loading)
        private set
    var learnTitle by mutableStateOf("")
        private set
    var learnItems by mutableStateOf<List<LearnItem>>(emptyList())
        private set
    /** The custom list being practised as a whole text. */
    var passageList by mutableStateOf<CustomList?>(null)
        private set

    init {
        viewModelScope.launch {
            repository.preload()
            store.load()
            screen = Screen.Home
        }
    }

    fun today(): Long = LocalDate.now().toEpochDay()

    fun todayPlan(p: Progress = progress.value): DailyPlanner.Plan {
        val curriculum = repository.hskLevels
            .filter { it.level >= p.settings.level }
            .sortedBy { it.level }
            .flatMap { it.list }
        return DailyPlanner.plan(p.reviews.values, curriculum, today(), newPerDay = p.settings.newPerDay)
    }

    fun open(target: Screen) {
        screen = target
    }

    fun back() {
        screen = when (screen) {
            Screen.CustomText -> Screen.Lists
            Screen.Passage -> Screen.Lists
            else -> Screen.Home
        }
    }

    fun startToday() {
        val plan = todayPlan()
        val items = plan.reviews.map { LearnItem(it, isNew = false) } + plan.newChars.map { LearnItem(it, isNew = true) }
        start("Today", items)
    }

    fun startChars(title: String, chars: List<String>, contexts: Map<String, String> = emptyMap()) {
        val known = progress.value.reviews.keys
        start(title, chars.map { LearnItem(it, contexts[it], isNew = it !in known) })
    }

    fun startCustomList(list: CustomList) = startChars(list.name, list.chars, list.contexts)

    private fun start(title: String, items: List<LearnItem>) {
        if (items.isEmpty()) return
        learnTitle = title
        learnItems = items
        screen = Screen.Learn
    }

    /** Records one finished quiz round in the review schedule. */
    fun recordResult(char: String, grade: Grade) = recordResults(mapOf(char to grade))

    /** Records several characters at once, e.g. after writing a whole text from memory. */
    fun recordResults(grades: Map<String, Grade>) {
        if (grades.isEmpty()) return
        val today = today()
        viewModelScope.launch {
            store.update { p ->
                val streak = when (p.lastStudyDay) {
                    today -> p.streakDays
                    today - 1 -> p.streakDays + 1
                    else -> 1
                }
                val updated = grades.mapValues { (c, g) -> Scheduler.review(p.reviews[c], c, g, today) }
                p.copy(
                    reviews = p.reviews + updated,
                    streakDays = streak,
                    lastStudyDay = today,
                    doneToday = (if (p.doneDay == today) p.doneToday else 0) + grades.size,
                    doneDay = today,
                )
            }
        }
    }

    fun finishSession(results: List<CharacterResult>) {
        screen = Screen.Result(results)
    }

    fun startPassage(list: CustomList) {
        passageList = list
        screen = Screen.Passage
    }

    fun savePassageProgress(listId: String, passage: PassageProgress) {
        viewModelScope.launch {
            store.update { p ->
                p.copy(customLists = p.customLists.map { if (it.id == listId) it.copy(passage = passage) else it })
            }
        }
    }

    /**
     * Saves the text as a list, then opens character practice or, with [wholeText],
     * whole-text practice.
     */
    fun saveCustomList(name: String, text: String, result: CustomTextResult, chars: List<String>, wholeText: Boolean = false) {
        val contexts = result.items.filter { it.char in chars }.associate { it.char to it.context }
        val list = CustomList(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { text.take(12) },
            sourceText = text,
            chars = chars,
            contexts = contexts,
        )
        viewModelScope.launch { store.update { it.copy(customLists = listOf(list) + it.customLists) } }
        if (wholeText) startPassage(list) else startCustomList(list)
    }

    fun deleteCustomList(id: String) {
        viewModelScope.launch { store.update { p -> p.copy(customLists = p.customLists.filterNot { it.id == id }) } }
    }

    fun updateSettings(transform: (Settings) -> Settings) {
        viewModelScope.launch { store.update { it.copy(settings = transform(it.settings)) } }
    }

    override fun onCleared() {
        speaker.shutdown()
    }
}
