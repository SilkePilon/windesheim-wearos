package nl.silkepilon.windesheim.data.ical

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

fun interface IcalClient { suspend fun fetch(key: String): String }

class InvalidKeyException(msg: String) : Exception(msg)

class KtorIcalClient(private val http: HttpClient) : IcalClient {
    override suspend fun fetch(key: String): String {
        val res = http.get("https://ical.windesheim.nl/api/Rooster-v10") {
            url.parameters.append("culture", "en"); url.parameters.append("key", key)
        }
        if (!res.status.isSuccess()) throw InvalidKeyException("HTTP ${res.status.value}")
        return res.bodyAsText()
    }
}
