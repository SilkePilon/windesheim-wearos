package nl.silkepilon.windesheim.data.ns

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import nl.silkepilon.windesheim.domain.travel.Trip
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class TravelRepositoryTest {
    private fun countingClient(calls: AtomicInteger, fail: Boolean = false): NsClient =
        NsClient { _, _, _, _ ->
            calls.incrementAndGet()
            if (fail) throw IllegalStateException("boom")
            emptyList<Trip>()
        }

    @Test fun `same key twice within 2 minutes hits network once`() = runTest {
        val calls = AtomicInteger(0)
        var now = 0L
        val repo = TravelRepository(countingClient(calls), clock = { now })

        repo.trips("Ams", "Zl", 0L, false)
        now += 30_000L
        repo.trips("Ams", "Zl", 0L, false)

        assertThat(calls.get()).isEqualTo(1)
    }

    @Test fun `alternating two different keys hits network for each key once`() = runTest {
        val calls = AtomicInteger(0)
        val now = 0L
        val repo = TravelRepository(countingClient(calls), clock = { now })

        repo.trips("Ams", "Zl", 0L, false)
        repo.trips("Zl", "Ams", 0L, false)
        repo.trips("Ams", "Zl", 0L, false)
        repo.trips("Zl", "Ams", 0L, false)

        assertThat(calls.get()).isEqualTo(2)
    }

    @Test fun `same key after clock advances past 2 minutes hits network again`() = runTest {
        val calls = AtomicInteger(0)
        var now = 0L
        val repo = TravelRepository(countingClient(calls), clock = { now })

        repo.trips("Ams", "Zl", 0L, false)
        now += 3 * 60_000L
        repo.trips("Ams", "Zl", 0L, false)

        assertThat(calls.get()).isEqualTo(2)
    }

    @Test fun `client failure returns failure and caches nothing`() = runTest {
        val calls = AtomicInteger(0)
        val now = 0L
        val repo = TravelRepository(countingClient(calls, fail = true), clock = { now })

        val first = repo.trips("Ams", "Zl", 0L, false)
        val second = repo.trips("Ams", "Zl", 0L, false)

        assertThat(first.isFailure).isTrue()
        assertThat(second.isFailure).isTrue()
        assertThat(calls.get()).isEqualTo(2)
    }
}
