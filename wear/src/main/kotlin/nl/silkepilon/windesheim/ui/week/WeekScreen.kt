package nl.silkepilon.windesheim.ui.week

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Train
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.delay
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.domain.today.TodayPlanner
import nl.silkepilon.windesheim.ui.components.*
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun WeekScreen(repo: LessonRepository, onLesson: (Lesson) -> Unit, onBack: () -> Unit) {
    val lessons by repo.lessons.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    val today = remember(now) { Instant.ofEpochMilli(now).atZone(TodayPlanner.defaultZone).toLocalDate() }
    val week = remember(lessons, today) { TodayPlanner.week(lessons, now) }
    val nl = Locale.forLanguageTag("nl")
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = state,
        edgeButton = {
            EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Small, colors = ButtonDefaults.filledTonalButtonColors()) {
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
                val weekNumber = mon.get(WeekFields.ISO.weekOfWeekBasedYear())
                val mon2 = fri.format(DateTimeFormatter.ofPattern("MMM", nl))
                Row(
                    Modifier.fillMaxWidth()
                        .transformedHeight(this, spec)
                        .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Week $weekNumber", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${mon.dayOfMonth} – ${fri.dayOfMonth} $mon2",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            week.forEach { day ->
                item(key = "sep-${day.date}") {
                    // Keep this short: TransformingLazyColumn narrows items near the screen
                    // edges, so a long meta label gets clipped on the way in and out.
                    val meta = when {
                        day.date == today -> "vandaag"
                        day.lessons.isEmpty() -> "vrij"
                        else -> "${day.lessons.size} ${if (day.lessons.size == 1) "les" else "lessen"}"
                    }
                    DaySeparator(
                        day.date.dayOfWeek.getDisplayName(TextStyle.FULL, nl).replaceFirstChar { it.titlecase() },
                        meta, day.date == today, Modifier.transformedHeight(this, spec),
                    )
                }
                if (day.lessons.isEmpty()) {
                    item(key = "free-${day.date}") {
                        Text(
                            day.freeDayLabel ?: "Geen lessen",
                            Modifier.fillMaxWidth().transformedHeight(this, spec).padding(bottom = 6.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    item(key = "travel-${day.date}") {
                        Row(
                            Modifier.fillMaxWidth().transformedHeight(this, spec).padding(horizontal = 14.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Train, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${day.first!!.start.toHm()} – ${day.last!!.end.toHm()}",
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.tertiary,
                            )
                        }
                    }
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
