package nl.silkepilon.windesheim.data.ical

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nl.silkepilon.windesheim.domain.ical.IcalParser
import nl.silkepilon.windesheim.domain.model.Lesson
import java.io.File

@Serializable private data class Cache(val updatedAt: Long, val lessons: List<Lesson>)

class LessonRepository(
    private val client: IcalClient,
    private val cacheFile: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _lessons = MutableStateFlow<List<Lesson>>(emptyList())
    private val _lastUpdated = MutableStateFlow<Long?>(null)
    val lessons: StateFlow<List<Lesson>> = _lessons
    val lastUpdated: StateFlow<Long?> = _lastUpdated

    suspend fun loadCache() = withContext(Dispatchers.IO) {
        if (!cacheFile.exists() || cacheFile.length() == 0L) return@withContext
        runCatching { json.decodeFromString<Cache>(cacheFile.readText()) }.getOrNull()?.let {
            _lessons.value = it.lessons; _lastUpdated.value = it.updatedAt
        }
    }

    suspend fun refresh(key: String, force: Boolean = false): Result<Int> {
        val last = _lastUpdated.value
        if (!force && last != null && clock() - last < FRESH_MS && _lessons.value.isNotEmpty()) {
            return Result.success(_lessons.value.size)
        }
        return runCatching {
            val parsed = IcalParser.parse(client.fetch(key))
            if (parsed.isEmpty()) throw InvalidKeyException("Feed contains no events")
            val now = clock()
            withContext(Dispatchers.IO) { cacheFile.writeText(json.encodeToString(Cache(now, parsed))) }
            _lessons.value = parsed; _lastUpdated.value = now
            parsed.size
        }
    }

    companion object { const val FRESH_MS = 30 * 60 * 1000L }
}
