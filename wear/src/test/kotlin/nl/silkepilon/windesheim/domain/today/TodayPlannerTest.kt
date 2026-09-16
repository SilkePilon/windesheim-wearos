package nl.silkepilon.windesheim.domain.today

import com.google.common.truth.Truth.assertThat
import nl.silkepilon.windesheim.domain.ical.IcalParser
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TodayPlannerTest {
    private val all = IcalParser.parse(javaClass.getResource("/rooster.ics")!!.readText())
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()

    @Test fun `wednesday 14-07 has current lesson and next in 23 min`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T14:07"))
        assertThat(s.lessons.map { it.name }).containsExactly("BC1 1.2a", "BC1 SB-PL-Leerteam", "BC1 1.2b").inOrder()
        assertThat(s.current?.name).isEqualTo("BC1 1.2a")
        assertThat(s.next?.name).isEqualTo("BC1 SB-PL-Leerteam")
        assertThat(s.minutesToNext).isEqualTo(23)
        assertThat(s.currentProgress).isWithin(0.01f).of(157f / 180f)
        assertThat(s.first?.name).isEqualTo("BC1 1.2a")
        assertThat(s.last?.name).isEqualTo("BC1 1.2b")
    }

    @Test fun `before first lesson there is no current`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T07:00"))
        assertThat(s.current).isNull()
        assertThat(s.next?.name).isEqualTo("BC1 1.2a")
        assertThat(s.minutesToNext).isEqualTo(270)
    }

    @Test fun `after last lesson next is null`() {
        val s = TodayPlanner.plan(all, at("2026-09-23T17:00"))
        assertThat(s.current).isNull(); assertThat(s.next).isNull(); assertThat(s.minutesToNext).isNull()
    }

    @Test fun `free day exposes label and no lessons`() {
        val s = TodayPlanner.plan(all, at("2026-02-24T10:00"))
        assertThat(s.lessons).isEmpty()
        assertThat(s.freeDayLabel).isEqualTo("College free")
    }

    @Test fun `week returns monday to friday`() {
        val w = TodayPlanner.week(all, at("2026-09-23T12:00"))
        assertThat(w.map { it.date.dayOfWeek.value }).containsExactly(1, 2, 3, 4, 5).inOrder()
        assertThat(w[0].lessons).isEmpty()
        assertThat(w[3].lessons.map { it.name }).containsExactly("BC1 1.3a", "BC1 1.3b").inOrder()
    }
}
