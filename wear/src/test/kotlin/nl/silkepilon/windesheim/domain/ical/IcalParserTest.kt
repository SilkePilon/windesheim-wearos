package nl.silkepilon.windesheim.domain.ical

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class IcalParserTest {
    private val ics = javaClass.getResource("/rooster.ics")!!.readText()
    private val ams = ZoneId.of("Europe/Amsterdam")
    private fun millis(s: String) = LocalDateTime.parse(s).atZone(ams).toInstant().toEpochMilli()

    @Test fun `parses all 175 events`() {
        assertThat(IcalParser.parse(ics)).hasSize(175)
    }

    @Test fun `timed lesson has room teacher class module and stripped name`() {
        val l = IcalParser.parse(ics).first { it.start == millis("2026-09-22T08:30") }
        assertThat(l.end).isEqualTo(millis("2026-09-22T10:30"))
        assertThat(l.name).isEqualTo("BC1 1.1a")
        assertThat(l.room).isEqualTo("T4.03")
        assertThat(l.teacher).isEqualTo("R Hulsing")
        assertThat(l.classGroup).isEqualTo("ICTBC1c")
        assertThat(l.module).isEqualTo("Basisconcepten ICT 1")
        assertThat(l.allDay).isFalse()
    }

    @Test fun `all-day event is flagged and has no room`() {
        val free = IcalParser.parse(ics).first { it.name == "College free" }
        assertThat(free.allDay).isTrue()
        assertThat(free.room).isEmpty()
    }

    @Test fun `result is sorted by start`() {
        val starts = IcalParser.parse(ics).map { it.start }
        assertThat(starts).isInOrder()
    }

    @Test fun `unfolds continuation lines in description`() {
        val l = IcalParser.parse(ics).first { it.start == millis("2026-09-23T14:30") }
        assertThat(l.teacher).isEqualTo("MF Reuvers")
        assertThat(l.classGroup).isEqualTo("ICTBC1c1")
    }
}
