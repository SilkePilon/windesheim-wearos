package nl.silkepilon.windesheim.ui.travel

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.ui.components.InfoRow
import nl.silkepilon.windesheim.ui.components.toHm

@Composable
fun TrainDetailScreen(vm: TravelViewModel, index: Int, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    val trip = ui.advice?.trips?.getOrNull(index)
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
            if (trip == null) {
                item { Text("Reis niet gevonden", Modifier.transformedHeight(this, spec)) }
            } else {
                val leg = trip.legs.first()
                item {
                    val c = MaterialTheme.colorScheme
                    Column(
                        Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val categoryLabel = when (leg.category) { "IC" -> "Intercity"; "SPR" -> "Sprinter"; else -> leg.category }
                        Text("$categoryLabel · ${leg.fromName}", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                        Text(leg.actualDep.toHm(), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                        if (leg.delayMin > 0) Text("+${leg.delayMin} min · gepland ${leg.plannedDep.toHm()}", color = c.error, style = MaterialTheme.typography.labelMedium)
                    }
                }
                item {
                    val c = MaterialTheme.colorScheme
                    Card(
                        onClick = {}, enabled = false, transformation = SurfaceTransformation(spec), colors = CardDefaults.cardColors(containerColor = c.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
                    ) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Spoor", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                            Text(leg.actualTrack ?: "?", style = MaterialTheme.typography.numeralExtraLarge, fontWeight = FontWeight.Bold, color = c.primary)
                        }
                    }
                }
                item { InfoRow(Icons.Filled.Flag, "Richting", leg.direction, Modifier.transformedHeight(this, spec)) }
                item { InfoRow(Icons.Filled.LocationOn, "Aankomst", "${trip.arr.toHm()} · ${trip.legs.last().toName}", Modifier.transformedHeight(this, spec)) }
                val a = ui.advice
                if (a != null) item {
                    val margin = ((trip.dep - a.leaveAt) / 60_000L - a.walkMinutes).toInt()
                    val value = if ((ui.minutesUntilLeave ?: 0) <= 0) "Ja, ${a.walkMinutes} min lopen, $margin min marge" else "Over ${ui.minutesUntilLeave} min"
                    InfoRow(Icons.Filled.DirectionsWalk, "Nu vertrekken?", value, Modifier.transformedHeight(this, spec))
                }
            }
        }
    }
}
