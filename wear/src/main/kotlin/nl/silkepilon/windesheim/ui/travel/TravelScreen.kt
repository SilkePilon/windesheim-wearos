package nl.silkepilon.windesheim.ui.travel

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Train
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.domain.travel.Direction
import nl.silkepilon.windesheim.ui.components.*

@Composable
fun TravelScreen(vm: TravelViewModel, onTrain: (Int) -> Unit) {
    val ui by vm.ui.collectAsState()
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refresh() }
    LaunchedEffect(Unit) { launcher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }

    // No refresh EdgeButton: advice refreshes on open and every 60 s while visible (Wear M3 has no pull-to-refresh).
    LaunchedEffect(Unit) { while (true) { delay(60_000); vm.refresh() } }

    ScreenScaffold(scrollState = state) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle(ui.title, Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)) }
            val a = ui.advice
            when {
                ui.error != null && a == null -> item { Text(ui.error!!, Modifier.transformedHeight(this, spec)) }
                a == null -> item { Text("Reisadvies laden…", Modifier.transformedHeight(this, spec)) }
                else -> {
                    val chosen = a.chosen
                    item {
                        val footer = if (chosen != null) "Loop ${a.leaveAt.toHm()} · trein ${chosen.legs.first().plannedDep.toHm()} · aankomst ${chosen.arr.toHm()}" else "Geen trein gevonden"
                        HeroCard(
                            "Vertrek over", "${ui.minutesUntilLeave ?: 0}", "min", footer,
                            progress = chosen?.let { 1f - ((ui.minutesUntilLeave ?: 0) / 60f).coerceIn(0f, 1f) }, icon = Icons.Filled.Train,
                            modifier = Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        )
                    }
                    item { ListHeader(transformation = SurfaceTransformation(spec), modifier = Modifier.transformedHeight(this, spec)) { Text("Route") } }
                    item {
                        val (from, to) = if (a.direction == Direction.ToHome) "Campus" to "Zwolle" else "Thuis" to "Station"
                        WalkLegCard(
                            a.walkMinutes, from, to, (a.leaveAt + a.walkMinutes * 60_000L).toHm(), SurfaceTransformation(spec),
                            Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                        )
                    }
                    val visibleTrips = a.trips.take(4)
                    if (visibleTrips.isNotEmpty()) {
                        item {
                            TripCard(
                                visibleTrips[0], highlighted = true, SurfaceTransformation(spec),
                                Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                            ) { onTrain(0) }
                        }
                        if (visibleTrips.size > 1) {
                            item { ListHeader(transformation = SurfaceTransformation(spec), modifier = Modifier.transformedHeight(this, spec)) { Text("Later") } }
                            items(visibleTrips.size - 1) { j ->
                                val i = j + 1
                                TripCard(
                                    visibleTrips[i], highlighted = false, SurfaceTransformation(spec),
                                    Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                                ) { onTrain(i) }
                            }
                        }
                    }
                    item {
                        TextButton(
                            onClick = { vm.refresh() },
                            modifier = Modifier.fillMaxWidth().transformedHeight(this, spec)
                                .minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                        ) {
                            Text("Bijgewerkt ${ui.updatedAt?.toHm() ?: "—"} · automatisch elke minuut", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
