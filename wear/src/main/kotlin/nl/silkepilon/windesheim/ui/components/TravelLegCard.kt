package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*
import nl.silkepilon.windesheim.domain.travel.Trip

@Composable
fun WalkLegCard(minutes: Int, from: String, to: String, arriveAt: String, transformation: SurfaceTransformation, modifier: Modifier = Modifier) {
    Card(
        onClick = {}, enabled = false, transformation = transformation, modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DirectionsWalk, null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Loop $minutes min", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("$from → $to", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(arriveAt, style = MaterialTheme.typography.numeralSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TripCard(trip: Trip, highlighted: Boolean, transformation: SurfaceTransformation, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val leg = trip.legs.first()
    val colors = if (highlighted) CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer) else CardDefaults.cardColors()
    Card(onClick = onClick, colors = colors, transformation = transformation, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.background(if (leg.category == "BUS") c.tertiary else c.primary, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text(leg.category, color = if (leg.category == "BUS") c.onTertiary else c.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(leg.plannedDep.toHm(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (leg.delayMin > 0) Text(" +${leg.delayMin}", color = c.error, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                val track = leg.actualTrack?.let { " · spoor $it" } ?: ""
                val tr = if (trip.transfers > 0) " · ${trip.transfers} overstap" else ""
                Text("${leg.fromName} → ${trip.legs.last().toName}$track$tr", style = MaterialTheme.typography.labelMedium, maxLines = 1, color = LocalContentColor.current.copy(alpha = .75f))
            }
            Icon(Icons.Filled.KeyboardArrowRight, null)
        }
    }
}
