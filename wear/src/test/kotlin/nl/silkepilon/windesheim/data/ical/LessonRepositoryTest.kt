package nl.silkepilon.windesheim.data.ical

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.atomic.AtomicInteger

class LessonRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()

    @Test fun `refresh parses, caches and reloads`() = runTest {
        var calls = 0
        val repo = LessonRepository({ calls++; ics }, tmp.newFile("cache.json"), clock = { 1_000_000L })
        assertThat(repo.refresh("k").getOrThrow()).isEqualTo(175)
        assertThat(repo.lessons.value).hasSize(175)
        val second = LessonRepository({ error("no network") }, java.io.File(tmp.root, "cache.json"), clock = { 1_000_000L })
        second.loadCache()
        assertThat(second.lessons.value).hasSize(175)
        assertThat(second.lastUpdated.value).isEqualTo(1_000_000L)
        assertThat(calls).isEqualTo(1)
    }

    @Test fun `refresh is skipped when cache is fresh unless forced`() = runTest {
        var calls = 0
        val f = tmp.newFile("c.json")
        val repo = LessonRepository({ calls++; ics }, f, clock = { 1_000_000L })
        repo.refresh("k"); repo.refresh("k")
        assertThat(calls).isEqualTo(1)
        repo.refresh("k", force = true)
        assertThat(calls).isEqualTo(2)
    }

    @Test fun `network failure returns failure and keeps old data`() = runTest {
        val f = tmp.newFile("c.json")
        val ok = LessonRepository({ ics }, f, clock = { 0L }); ok.refresh("k")
        val bad = LessonRepository({ throw java.io.IOException("down") }, f, clock = { 10_000_000L })
        bad.loadCache()
        assertThat(bad.refresh("k").isFailure).isTrue()
        assertThat(bad.lessons.value).hasSize(175)
    }

    @Test fun `empty feed counts as invalid key`() = runTest {
        val repo = LessonRepository({ "BEGIN:VCALENDAR\nEND:VCALENDAR" }, tmp.newFile("c.json"))
        val r = repo.refresh("bad")
        assertThat(r.exceptionOrNull()).isInstanceOf(InvalidKeyException::class.java)
    }

    @Test fun `concurrent refresh calls are serialized and only hit network once`() = runTest {
        val calls = AtomicInteger(0)
        val repo = LessonRepository({ calls.incrementAndGet(); ics }, tmp.newFile("c.json"), clock = { 1_000_000L })
        val a = async { repo.refresh("k") }
        val b = async { repo.refresh("k") }
        val results = listOf(a.await(), b.await())
        assertThat(calls.get()).isEqualTo(1)
        assertThat(results.all { it.isSuccess }).isTrue()
        assertThat(results.all { it.getOrNull() == 175 }).isTrue()
    }
}
