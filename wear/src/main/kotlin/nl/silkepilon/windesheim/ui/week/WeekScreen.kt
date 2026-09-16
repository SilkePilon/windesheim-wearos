package nl.silkepilon.windesheim.ui.week

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.ui.components.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeekScreen(repo: LessonRepository, onLesson: (Lesson) -> Unit, onBack: () -> Unit) {
    val lessons by repo.lessons.collectAsState()
    val now = remember { System.currentTimeMillis() }
    val week = remember(lessons) { TodayPlanner.week(lessons, now) }
    val today = remember { LocalDate.now(TodayPlanner.defaultZone) }
    val nl = Locale("nl")
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = state,
        edgeButton = {
            EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(6.dp))
                Text("Terug")
            }
        },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                val mon = week.first().date
                val fri = week.last().date
                ScreenTitle(
                    "Week ${mon.format(DateTimeFormatter.ofPattern("w", nl))} · ${mon.dayOfMonth}–${fri.dayOfMonth} ${fri.format(DateTimeFormatter.ofPattern("MMM", nl))}",
                    Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                )
            }
            week.forEach { day ->
                item(key = "sep-${day.date}") {
                    val meta = when {
                        day.date == today -> "${day.date.dayOfMonth} · vandaag"
                        day.lessons.isEmpty() -> "${day.date.dayOfMonth} · vrij"
                        else -> "${day.date.dayOfMonth} · ${day.lessons.size} ${if (day.lessons.size == 1) "les" else "lessen"}"
                    }
                    DaySeparator(
                        day.date.dayOfWeek.getDisplayName(TextStyle.FULL, nl).replaceFirstChar { it.titlecase() },
                        meta, day.date == today, Modifier.transformedHeight(this, spec),
                    )
                }
                if (day.lessons.isEmpty()) item(key = "free-${day.date}") {
                    Text(
                        day.freeDayLabel ?: "Geen lessen",
                        Modifier.fillMaxWidth().transformedHeight(this, spec).padding(bottom = 6.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(day.lessons.size, key = { day.lessons[it].uid }) { i ->
                    val l = day.lessons[i]
                    val st = when {
                        now >= l.end -> LessonCardState.Past
                        now >= l.start -> LessonCardState.Current
                        else -> LessonCardState.Upcoming
                    }
                    LessonCard(
                        l, st, null, SurfaceTransformation(spec),
                        Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) { onLesson(l) }
                }
            }
        }
    }
}
