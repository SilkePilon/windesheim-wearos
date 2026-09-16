package nl.silkepilon.windesheim.data.ns

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import nl.silkepilon.windesheim.domain.travel.Trip

fun interface NsClient { suspend fun trips(from: String, to: String, dateTimeIso: String, searchForArrival: Boolean): List<Trip> }

class KtorNsClient(private val http: HttpClient, private val apiKey: String) : NsClient {
    override suspend fun trips(from: String, to: String, dateTimeIso: String, searchForArrival: Boolean): List<Trip> =
        http.get("https://gateway.apiportal.ns.nl/reisinformatie-api/api/v3/trips") {
            header("Ocp-Apim-Subscription-Key", apiKey)
            url.parameters.append("fromStation", from)
            url.parameters.append("toStation", to)
            url.parameters.append("dateTime", dateTimeIso)
            url.parameters.append("searchForArrival", searchForArrival.toString())
        }.body<TripsResponse>().trips.map { it.toDomain() }
}
