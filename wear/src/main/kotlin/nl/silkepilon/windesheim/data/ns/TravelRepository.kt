package nl.silkepilon.windesheim.data.ns

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.silkepilon.windesheim.domain.travel.Trip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TravelRepository(private val client: NsClient, private val clock: () -> Long = System::currentTimeMillis) {
    private data class Key(val from: String, val to: String, val minute: Long, val arrival: Boolean)
    private val mutex = Mutex()
    private val cache = mutableMapOf<Key, Pair<Long, List<Trip>>>()
    private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

    private companion object { const val TTL_MILLIS = 2 * 60_000L }

    suspend fun trips(from: String, to: String, dateTimeMillis: Long, searchForArrival: Boolean): Result<List<Trip>> {
        val key = Key(from, to, dateTimeMillis / 60_000L, searchForArrival)
        val now = clock()
        mutex.withLock {
            cache.keys.removeAll { cache.getValue(it).first.let { ts -> now - ts >= TTL_MILLIS } }
            cache[key]?.let { return Result.success(it.second) }
        }
        return runCatching {
            client.trips(from, to, Instant.ofEpochMilli(dateTimeMillis).atZone(ZoneId.of("Europe/Amsterdam")).format(iso), searchForArrival)
        }.onSuccess { trips -> mutex.withLock { cache[key] = clock() to trips } }
    }
}
