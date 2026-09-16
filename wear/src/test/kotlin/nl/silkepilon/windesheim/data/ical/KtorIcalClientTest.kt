package nl.silkepilon.windesheim.data.ical

import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

class KtorIcalClientTest {
    private fun clientFor(status: HttpStatusCode, body: String = ""): KtorIcalClient {
        val engine = MockEngine { request ->
            if (status == HttpStatusCode.OK) {
                respond(content = body, status = status, headers = headersOf(HttpHeaders.ContentType, "text/calendar"))
            } else {
                respondError(status = status)
            }
        }
        return KtorIcalClient(HttpClient(engine))
    }

    @Test fun `404 throws InvalidKeyException`() = runTest {
        val client = clientFor(HttpStatusCode.NotFound)
        val result = runCatching { client.fetch("k") }
        assertThat(result.exceptionOrNull()).isInstanceOf(InvalidKeyException::class.java)
    }

    @Test fun `503 throws IOException`() = runTest {
        val client = clientFor(HttpStatusCode.ServiceUnavailable)
        val result = runCatching { client.fetch("k") }
        assertThat(result.exceptionOrNull()).isInstanceOf(IOException::class.java)
    }

    @Test fun `200 returns body`() = runTest {
        val client = clientFor(HttpStatusCode.OK, "BEGIN:VCALENDAR\nEND:VCALENDAR")
        val body = client.fetch("k")
        assertThat(body).isEqualTo("BEGIN:VCALENDAR\nEND:VCALENDAR")
    }
}
