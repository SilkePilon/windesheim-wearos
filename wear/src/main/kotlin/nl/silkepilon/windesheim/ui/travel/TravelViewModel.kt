package nl.silkepilon.windesheim.ui.travel

import android.annotation.SuppressLint
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.ns.TravelRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.domain.travel.*
import kotlin.coroutines.resume

data class TravelUi(
    val loading: Boolean = true,
    val advice: TravelAdvice? = null,
    val minutesUntilLeave: Int? = null,
    val error: String? = null,
    val title: String = "Reis",
    val updatedAt: Long? = null,
)

class TravelViewModel(
    private val travel: TravelRepository,
    private val lessons: LessonRepository,
    settingsFlow: Flow<Settings>,
    private val location: FusedLocationProviderClient?,
    private val clock: () -> Long = System::currentTimeMillis,
    private val appContext: Context? = null,
) : ViewModel() {
    private val settings = settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())
    private val _ui = MutableStateFlow(TravelUi())
    val ui: StateFlow<TravelUi> = _ui

    init { viewModelScope.launch { lessons.loadCache(); refresh() } }

    fun refresh(): Job = viewModelScope.launch {
        val s = settings.value
        val now = clock()
        val today = TodayPlanner.plan(lessons.lessons.value, now)
        val first = today.first
        val last = today.last
        if (first == null || last == null) {
            _ui.value = TravelUi(loading = false, error = "Geen lessen vandaag", title = "Reis", updatedAt = now)
            return@launch
        }
        _ui.value = _ui.value.copy(loading = true)
        val toSchool = now < first.start - 30 * 60_000L
        val result = if (toSchool) {
            val homeWalk = walkFromCurrentLocation() ?: s.homeWalkMinutes
            travel.trips(s.homeStation, s.schoolStation, first.start - s.campusWalkMinutes * 60_000L, searchForArrival = true)
                .map { TravelPlanner.toSchool(first.start, s.campusWalkMinutes, homeWalk, it, now) }
        } else {
            travel.trips(s.schoolStation, s.homeStation, maxOf(now, last.end) + s.campusWalkMinutes * 60_000L, searchForArrival = false)
                .map { TravelPlanner.toHome(last.end, s.campusWalkMinutes, it, now) }
        }
        _ui.value = result.fold(
            onSuccess = { a ->
                TravelUi(
                    loading = false, advice = a,
                    minutesUntilLeave = ((a.leaveAt - now) / 60_000L).toInt().coerceAtLeast(0),
                    error = null, title = if (toSchool) "Naar school" else "Naar huis", updatedAt = now,
                )
            },
            onFailure = {
                _ui.value.copy(loading = false, error = "Reisadvies niet beschikbaar", title = if (toSchool) "Naar school" else "Naar huis")
            },
        )
    }

    /** Walk minutes from the watch's last known location to the home station; null when no fix/permission. */
    @SuppressLint("MissingPermission")
    private suspend fun walkFromCurrentLocation(): Int? {
        val client = location ?: return null
        val s = settings.value
        val (lat, lon) = STATION_COORDS[s.homeStation] ?: return null
        return withTimeoutOrNull(8_000) {
            runCatching {
                suspendCancellableCoroutine<Int?> { cont ->
                    val cts = CancellationTokenSource()
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                        .addOnSuccessListener { loc -> cont.resume(loc?.let { WalkTime.minutes(WalkTime.haversineMeters(it.latitude, it.longitude, lat, lon)) }) }
                        .addOnFailureListener { cont.resume(null) }
                    cont.invokeOnCancellation { cts.cancel() }
                }
            }.getOrNull()
        }
    }

    companion object {
        val STATION_COORDS = mapOf(
            "ZL" to (52.5048 to 6.0916),
            "AMF" to (52.1538 to 5.3737),
            "UT" to (52.0894 to 5.1100),
            "ASD" to (52.3789 to 4.9003),
            "DV" to (52.2574 to 6.1606),
        )
    }
}
