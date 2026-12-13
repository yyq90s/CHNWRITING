package app.hanzi.writing.data

import app.hanzi.core.PassageProgress
import app.hanzi.core.ReviewState
import app.hanzi.core.Strictness
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A practice list made from text the learner typed or pasted. */
@Serializable
data class CustomList(
    val id: String,
    val name: String,
    val sourceText: String,
    val chars: List<String>,
    /** Sentence each character came from. */
    val contexts: Map<String, String> = emptyMap(),
    /** Progress through whole-text practice, once started. */
    val passage: PassageProgress? = null,
)

@Serializable
data class Settings(
    val strictness: Strictness = Strictness.STANDARD,
    /** Only accept writing from a stylus, so a resting palm does not draw. */
    val stylusOnly: Boolean = false,
    val newPerDay: Int = 5,
    val level: Int = 1,
)

@Serializable
data class Progress(
    val reviews: Map<String, ReviewState> = emptyMap(),
    val customLists: List<CustomList> = emptyList(),
    val settings: Settings = Settings(),
    val streakDays: Int = 0,
    val lastStudyDay: Long = -1,
    val doneToday: Int = 0,
    val doneDay: Long = -1,
)

/**
 * Keeps all learner data in one JSON file in app storage.
 * Simple on purpose for the prototype; can move to Room when the data grows.
 */
class ProgressStore(dir: File) {
    private val file = File(dir, "progress.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()
    private val _state = MutableStateFlow(Progress())
    val state: StateFlow<Progress> = _state.asStateFlow()

    suspend fun load() = withContext(Dispatchers.IO) {
        if (file.exists()) {
            runCatching { json.decodeFromString(Progress.serializer(), file.readText()) }
                .onSuccess { _state.value = it }
        }
    }

    suspend fun update(transform: (Progress) -> Progress) = mutex.withLock {
        val next = transform(_state.value)
        _state.value = next
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, "progress.json.tmp")
            tmp.writeText(json.encodeToString(Progress.serializer(), next))
            tmp.renameTo(file)
        }
    }
}
