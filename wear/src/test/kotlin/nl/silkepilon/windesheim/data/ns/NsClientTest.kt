package nl.silkepilon.windesheim.data.ns

import com.google.common.truth.Truth.assertThat
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Test

class NsClientTest {
    private val body = javaClass.getResource("/ns-trips.json")!!.readText()

    @Test fun `maps v3 trips and sends subscription header`() = runTest {
        var seen: io.ktor.client.request.HttpRequestData? = null
        val engine = MockEngine { req -> seen = req; respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json")) }
        val http = HttpClient(engine) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
        val trips = KtorNsClient(http, "secret").trips("ZL", "AMF", "2026-09-23T16:39:00+02:00", searchForArrival = false)
        assertThat(seen!!.headers["Ocp-Apim-Subscription-Key"]).isEqualTo("secret")
        assertThat(seen!!.url.parameters["fromStation"]).isEqualTo("ZL")
        assertThat(trips).hasSize(3)
        val ic = trips[0].legs[0]
        assertThat(ic.category).isEqualTo("IC"); assertThat(ic.delayMin).isEqualTo(2); assertThat(ic.actualTrack).isEqualTo("5")
        assertThat(trips[2].cancelled).isTrue()
    }
}
