package app.hanzi.writing.data

import android.content.res.AssetManager
import android.util.LruCache
import app.hanzi.core.HanziCharacter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class HskLevel(val level: Int, val chars: String) {
    /** Characters as a list of single-character strings. */
    val list: List<String> get() = chars.codePoints().toArray().map { String(Character.toChars(it)) }
}

@Serializable
private data class HskFile(val levels: List<HskLevel>)

/** Reads character data that the build expands into assets/hanzi/. */
class CharacterRepository(private val assets: AssetManager) {
    private val cache = LruCache<String, HanziCharacter>(300)
    private val json = Json { ignoreUnknownKeys = true }

    private val supported: Set<String> by lazy {
        val text = assets.open("hanzi/index.txt").bufferedReader(Charsets.UTF_8).use { it.readText() }
        text.codePoints().toArray().mapTo(HashSet()) { String(Character.toChars(it)) }
    }

    val hskLevels: List<HskLevel> by lazy {
        val text = assets.open("hsk.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        json.decodeFromString(HskFile.serializer(), text).levels
    }

    /** Call off the main thread the first time; the index is loaded lazily. */
    fun isSupported(char: String): Boolean = char in supported

    suspend fun get(char: String): HanziCharacter? = withContext(Dispatchers.IO) {
        cache.get(char) ?: run {
            if (char.isEmpty()) return@run null
            val name = Integer.toHexString(char.codePointAt(0))
            runCatching {
                assets.open("hanzi/$name.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            }.getOrNull()?.let { HanziCharacter.fromJson(it) }?.also { cache.put(char, it) }
        }
    }

    /** Warm up the lazy indexes. */
    suspend fun preload() = withContext(Dispatchers.IO) {
        supported.size
        hskLevels.size
    }
}
