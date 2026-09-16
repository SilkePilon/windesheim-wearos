package nl.silkepilon.windesheim.di

import android.content.Context
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import nl.silkepilon.windesheim.BuildConfig
import nl.silkepilon.windesheim.data.ical.KtorIcalClient
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.ns.KtorNsClient
import nl.silkepilon.windesheim.data.ns.TravelRepository
import nl.silkepilon.windesheim.data.settings.SettingsStore
import java.io.File

class AppGraph(val context: Context) {
    val http: HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }
    val settings = SettingsStore(context)
    val lessons = LessonRepository(KtorIcalClient(http), File(context.filesDir, "lessons.json"))
    val travel = TravelRepository(KtorNsClient(http, BuildConfig.NS_API_KEY))
    val location: FusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(context)
}
