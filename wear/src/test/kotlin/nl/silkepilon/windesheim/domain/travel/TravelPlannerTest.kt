package nl.silkepilon.windesheim.domain.travel

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TravelPlannerTest {
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()
    private fun leg(dep: String, arr: String, cat: String = "IC", delay: Int = 0, cancelled: Boolean = false) = Leg(
        category = cat, direction = "Amsterdam Centraal", fromName = "Zwolle", toName = "Amersfoort Centraal",
        plannedDep = at(dep), actualDep = at(dep) + delay * 60_000L, plannedArr = at(arr), actualArr = at(arr) + delay * 60_000L,
        plannedTrack = "5", actualTrack = "5")
    private val trips = listOf(
        Trip(listOf(leg("2026-09-23T16:25", "2026-09-23T17:22")), 0, 57, false),            // too early (walk 9 min from 16:30)
        Trip(listOf(leg("2026-09-23T16:41", "2026-09-23T17:38", delay = 2)), 0, 57, false),
        Trip(listOf(leg("2026-09-23T16:56", "2026-09-23T18:07", cat = "SPR")), 1, 71, false),
        Trip(listOf(leg("2026-09-23T17:11", "2026-09-23T18:08", cancelled = true)), 0, 57, true),
    )

    @Test fun `to home picks first trip reachable after last lesson plus walk and skips cancelled`() {
        val a = TravelPlanner.toHome(lastLessonEnd = at("2026-09-23T16:30"), campusWalkMinutes = 9, trips = trips, now = at("2026-09-23T16:20"))
        assertThat(a.direction).isEqualTo(Direction.ToHome)
        assertThat(a.chosen?.legs?.first()?.plannedDep).isEqualTo(at("2026-09-23T16:41"))
        assertThat(a.trips.map { it.legs.first().plannedDep }).containsExactly(at("2026-09-23T16:41"), at("2026-09-23T16:56")).inOrder()
        assertThat(a.leaveAt).isEqualTo(at("2026-09-23T16:34"))   // actual 16:43 minus 9 min walk
        assertThat(a.walkMinutes).isEqualTo(9)
    }

    @Test fun `to school picks latest arrival that still makes the first lesson with margin`() {
        val morning = listOf(
            Trip(listOf(leg("2026-09-23T09:33", "2026-09-23T10:28")), 0, 55, false),   // arrives 10:28 + 9 walk + 5 margin = 10:42 > 10:30 -> too late
            Trip(listOf(leg("2026-09-23T09:03", "2026-09-23T09:58")), 0, 55, false),
            Trip(listOf(leg("2026-09-23T08:33", "2026-09-23T09:28")), 0, 55, false),
        )
        val a = TravelPlanner.toSchool(firstLessonStart = at("2026-09-23T10:30"), campusWalkMinutes = 9, homeWalkMinutes = 10, trips = morning, now = at("2026-09-23T07:00"))
        assertThat(a.chosen?.legs?.first()?.plannedDep).isEqualTo(at("2026-09-23T09:03"))
        assertThat(a.leaveAt).isEqualTo(at("2026-09-23T08:53"))   // 09:03 minus 10 min walk from home
        assertThat(a.walkMinutes).isEqualTo(10)
    }

    @Test fun `no reachable trip gives null chosen`() {
        val a = TravelPlanner.toHome(at("2026-09-23T18:00"), 9, trips, at("2026-09-23T18:00"))
        assertThat(a.chosen).isNull(); assertThat(a.trips).isEmpty()
    }
}
