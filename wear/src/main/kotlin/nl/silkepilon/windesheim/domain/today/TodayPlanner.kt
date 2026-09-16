package nl.silkepilon.windesheim.domain.today

import nl.silkepilon.windesheim.domain.model.Lesson
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class TodayState(
    val date: LocalDate,
    val lessons: List<Lesson>,
    val current: Lesson?,
    val next: Lesson?,
    val first: Lesson?,
    val last: Lesson?,
    val minutesToNext: Int?,
    val currentProgress: Float?,
    val freeDayLabel: String?,
)

object TodayPlanner {
    val defaultZone: ZoneId = ZoneId.of("Europe/Amsterdam")

    fun plan(all: List<Lesson>, now: Long, zone: ZoneId = defaultZone): TodayState {
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return planFor(all, date, now, zone)
    }

    fun week(all: List<Lesson>, anyDayInWeek: Long, zone: ZoneId = defaultZone): List<TodayState> {
        val monday = Instant.ofEpochMilli(anyDayInWeek).atZone(zone).toLocalDate()
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return (0..4).map { planFor(all, monday.plusDays(it.toLong()), anyDayInWeek, zone) }
    }

    private fun planFor(all: List<Lesson>, date: LocalDate, now: Long, zone: ZoneId): TodayState {
        val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val onDay = all.filter { it.start in dayStart until dayEnd }
        val lessons = onDay.filter { !it.allDay }.sortedBy { it.start }
        val current = lessons.firstOrNull { now in it.start until it.end }
        val next = lessons.firstOrNull { it.start > now }
        return TodayState(
            date = date,
            lessons = lessons,
            current = current,
            next = next,
            first = lessons.firstOrNull(),
            last = lessons.lastOrNull(),
            minutesToNext = next?.let { ((it.start - now) / 60_000L).toInt() },
            currentProgress = current?.let { (now - it.start).toFloat() / (it.end - it.start) },
            freeDayLabel = if (lessons.isEmpty()) onDay.firstOrNull { it.allDay }?.name else null,
        )
    }
}
