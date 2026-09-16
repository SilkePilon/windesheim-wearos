package nl.silkepilon.windesheim.ui.travel

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.*
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.ns.TravelRepository
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.domain.travel.Leg
import nl.silkepilon.windesheim.domain.travel.Trip
import org.junit.*
import org.junit.rules.TemporaryFolder
import java.time.LocalDateTime
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TravelViewModelTest {
    @get:Rule val tmp = TemporaryFolder()
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    @Before fun setMain() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun resetMain() { Dispatchers.resetMain() }

    private fun trip(dep: String, arr: String) = Trip(listOf(Leg("IC", "Amsterdam Centraal", "Zwolle", "Amersfoort Centraal",
        at(dep), at(dep), at(arr), at(arr), "5", "5")), 0, 57, false)

    @Test fun `afternoon on a school day plans trip home from last lesson`() = runTest {
        val now = at("2026-09-23T16:20")
        val lessons = LessonRepository({ ics }, tmp.newFile(), clock = { now }).also { it.refresh("k") }
        val travel = TravelRepository({ _, _, _, _ -> listOf(trip("2026-09-23T16:41", "2026-09-23T17:38")) }, clock = { now })
        val vm = TravelViewModel(travel, lessons, flowOf(Settings(icalKey = "k")), location = null, clock = { now })
        vm.refresh().join()
        val ui = vm.ui.first { !it.loading }
        assertThat(ui.title).isEqualTo("Naar huis")
        assertThat(ui.advice?.chosen?.dep).isEqualTo(at("2026-09-23T16:41"))
        assertThat(ui.minutesUntilLeave).isEqualTo(12)    // leave 16:32, now 16:20
    }

    @Test fun `morning before first lesson plans trip to school`() = runTest {
        val now = at("2026-09-23T07:00")
        val lessons = LessonRepository({ ics }, tmp.newFile(), clock = { now }).also { it.refresh("k") }
        val travel = TravelRepository({ _, _, _, _ -> listOf(trip("2026-09-23T09:03", "2026-09-23T09:58")) }, clock = { now })
        val vm = TravelViewModel(travel, lessons, flowOf(Settings(icalKey = "k")), null, clock = { now })
        vm.refresh().join()
        val ui = vm.ui.first { !it.loading }
        assertThat(ui.title).isEqualTo("Naar school")
        assertThat(ui.minutesUntilLeave).isEqualTo(113)   // leave 08:53
    }
}
