package nl.silkepilon.windesheim.data.ns

import nl.silkepilon.windesheim.domain.travel.Trip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class TravelRepository(private val client: NsClient, private val clock: () -> Long = System::currentTimeMillis) {
    private data class Key(val from: String, val to: String, val minute: Long, val arrival: Boolean)
    private var cache: Pair<Key, Pair<Long, List<Trip>>>? = null
    private val iso = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

    suspend fun trips(from: String, to: String, dateTimeMillis: Long, searchForArrival: Boolean): Result<List<Trip>> {
        val key = Key(from, to, dateTimeMillis / 60_000L, searchForArrival)
        cache?.let { (k, v) -> if (k == key && clock() - v.first < 2 * 60_000L) return Result.success(v.second) }
        return runCatching {
            client.trips(from, to, Instant.ofEpochMilli(dateTimeMillis).atZone(ZoneId.of("Europe/Amsterdam")).format(iso), searchForArrival)
        }.onSuccess { cache = key to (clock() to it) }
    }
}
