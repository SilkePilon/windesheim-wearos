package nl.silkepilon.windesheim.ui.today

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.ui.components.*
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEEE d MMM", Locale("nl"))

@Composable
fun TodayScreen(vm: TodayViewModel, onLesson: (Lesson) -> Unit, onTravel: () -> Unit, onWeek: () -> Unit, onSettings: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val listState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.refresh() }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    ScreenScaffold(
        scrollState = listState,
        edgeButton = {
            EdgeButton(onClick = onTravel, buttonSize = EdgeButtonSize.Medium) {
                Icon(Icons.Filled.DirectionsWalk, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(6.dp))
                Text("Reis plannen")
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
            val s = ui.state
            item {
                ScreenTitle(
                    s?.date?.format(dayFmt)?.replaceFirstChar { it.titlecase() } ?: "Windesheim",
                    Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                )
            }
            when {
                ui.needsKey -> item {
                    Button(
                        onClick = onSettings,
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                            .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                        transformation = SurfaceTransformation(spec),
                        icon = { Icon(Icons.Filled.Link, null) },
                    ) { Text("Rooster koppelen") }
                }
                s == null -> item {
                    Text(if (ui.loading) "Rooster laden…" else ui.error ?: "Geen rooster", Modifier.transformedHeight(this, spec))
                }
                else -> {
                    item {
                        val cur = s.current
                        val nxt = s.next
                        val (label, value, footer, progress) = when {
                            cur != null && nxt != null -> listOf("Volgende les over", "${s.minutesToNext}", "${nxt.name} · ${nxt.start.toHm()} – ${nxt.end.toHm()}", s.currentProgress)
                            cur != null -> listOf("Les bezig", "${((cur.end - System.currentTimeMillis()) / 60_000).toInt()}", "${cur.name} tot ${cur.end.toHm()}", s.currentProgress)
                            nxt != null -> listOf("Volgende les over", "${s.minutesToNext}", "${nxt.name} · ${nxt.start.toHm()} – ${nxt.end.toHm()}", null)
                            else -> listOf("Klaar voor vandaag", "${s.lessons.size}", "lessen gehad", 1f)
                        }
                        HeroCard(
                            label as String, value as String, if (nxt != null || cur != null) "min" else "", footer as String,
                            progress as Float?, Icons.Filled.DirectionsWalk,
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                            onClick = (nxt ?: cur)?.let { l -> { onLesson(l) } },
                        )
                    }
                    val focus = s.next ?: s.current
                    if (focus != null) item {
                        Row(Modifier.fillMaxWidth().transformedHeight(this, spec), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(Icons.Filled.MeetingRoom, focus.room, PillColors.Tertiary, Modifier.weight(1f))
                            Pill(Icons.Filled.Person, focus.teacher, PillColors.Secondary, Modifier.weight(1.3f))
                        }
                    }
                    item {
                        ListHeader(
                            transformation = SurfaceTransformation(spec),
                            modifier = Modifier.transformedHeight(this, spec)
                                .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding, ListHeaderDefaults.minimumBottomListContentPadding),
                        ) {
                            Text(if (s.lessons.isEmpty()) (s.freeDayLabel ?: "Geen lessen") else "Vandaag · ${s.lessons.size} lessen")
                        }
                    }
                    items(s.lessons.size, key = { s.lessons[it].uid }) { i ->
                        val l = s.lessons[i]
                        val now = System.currentTimeMillis()
                        val state = when {
                            now >= l.end -> LessonCardState.Past
                            now >= l.start -> LessonCardState.Current
                            else -> LessonCardState.Upcoming
                        }
                        LessonCard(
                            l, state, s.currentProgress, SurfaceTransformation(spec),
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        ) { onLesson(l) }
                    }
                    if (s.last != null) item {
                        val c = MaterialTheme.colorScheme
                        Card(
                            onClick = onTravel, transformation = SurfaceTransformation(spec),
                            colors = CardDefaults.cardColors(containerColor = c.tertiaryContainer, contentColor = c.onTertiaryContainer),
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        ) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Icon(Icons.Filled.Train, null, tint = c.tertiary)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Naar huis", style = MaterialTheme.typography.titleMedium)
                                    Text("Laatste les ${s.last.end.toHm()}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = onWeek,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    icon = { Icon(Icons.Filled.CalendarViewWeek, null) },
                ) { Text("Deze week") }
            }
            item {
                Button(
                    onClick = onSettings,
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(),
                    icon = { Icon(Icons.Filled.Settings, null) },
                ) { Text("Instellingen") }
            }
            if (!ui.needsKey) item {
                TextButton(onClick = { vm.refresh(force = true) }, modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)) {
                    Text(
                        ui.updatedAt?.let { "Bijgewerkt ${it.toHm()}" } ?: "Nog niet bijgewerkt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
