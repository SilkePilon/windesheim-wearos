package nl.silkepilon.windesheim.domain.ical

import nl.silkepilon.windesheim.domain.model.Lesson
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object IcalParser {
    private val zone: ZoneId = ZoneId.of("Europe/Amsterdam")
    private val dateTime = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")
    private val date = DateTimeFormatter.ofPattern("yyyyMMdd")

    fun parse(ics: String): List<Lesson> {
        val lines = unfold(ics)
        val events = mutableListOf<Lesson>()
        var props: MutableMap<String, String>? = null
        for (line in lines) {
            when {
                line == "BEGIN:VEVENT" -> props = mutableMapOf()
                line == "END:VEVENT" -> { props?.let { events += toLesson(it) }; props = null }
                props != null -> {
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        val key = line.substring(0, idx).substringBefore(';')
                        props[key] = line.substring(idx + 1)
                    }
                }
            }
        }
        return events.sortedBy { it.start }
    }

    /** RFC 5545 line unfolding: a line starting with a space continues the previous one. */
    private fun unfold(ics: String): List<String> {
        val out = mutableListOf<String>()
        for (raw in ics.lineSequence()) {
            val l = raw.trimEnd('\r')
            if (l.startsWith(" ") && out.isNotEmpty()) out[out.lastIndex] = out.last() + l.substring(1)
            else out += l
        }
        return out
    }

    private fun toLesson(p: Map<String, String>): Lesson {
        val startRaw = p["DTSTART"] ?: ""
        val endRaw = p["DTEND"] ?: startRaw
        val allDay = !startRaw.contains('T')
        val desc = p["DESCRIPTION"] ?: ""
        return Lesson(
            uid = p["UID"] ?: "",
            start = toMillis(startRaw),
            end = toMillis(endRaw),
            name = (p["SUMMARY"] ?: "").removeSuffix(" , .").trim(),
            room = (p["LOCATION"] ?: "").trim(),
            teacher = field(desc, "Teacher(s):"),
            classGroup = (p["CATEGORIES"] ?: "").trim().ifEmpty { field(desc, "Class:") },
            module = field(desc, "OE/EvL/UoE:").substringBefore('|').trim(),
            allDay = allDay,
        )
    }

    /** DESCRIPTION is "Time: ...\n\nRoom: ...\n\nTeacher(s): ...\n\n..." with literal \n. */
    private fun field(desc: String, label: String): String =
        desc.split("\\n").map { it.trim() }.firstOrNull { it.startsWith(label) }
            ?.removePrefix(label)?.trim() ?: ""

    private fun toMillis(v: String): Long =
        if (v.contains('T')) LocalDateTime.parse(v, dateTime).atZone(zone).toInstant().toEpochMilli()
        else LocalDate.parse(v, date).atStartOfDay(zone).toInstant().toEpochMilli()
}
