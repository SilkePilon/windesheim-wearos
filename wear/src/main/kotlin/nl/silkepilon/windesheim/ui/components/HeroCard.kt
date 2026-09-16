package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*

@Composable
fun HeroCard(
    label: String, value: String, unit: String, footer: String,
    progress: Float?, icon: ImageVector,
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(34.dp)
    val blob = Brush.radialGradient(
        listOf(c.primary.copy(alpha = 0.35f), c.primaryContainer.copy(alpha = 0f)),
        center = Offset(40f, 260f), radius = 320f,
    )
    Card(
        onClick = onClick ?: {}, enabled = onClick != null, shape = shape,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(blob).padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onPrimaryContainer.copy(alpha = .8f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, style = MaterialTheme.typography.numeralExtraLarge, fontWeight = FontWeight.Bold)
                    Text(unit, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                }
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress ?: 0f }, strokeWidth = 7.dp, modifier = Modifier.fillMaxSize(),
                        colors = ProgressIndicatorDefaults.colors(indicatorColor = c.primary, trackColor = c.onPrimaryContainer.copy(alpha = .18f)),
                    )
                    Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
                }
            }
            Text(footer, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                 color = c.onPrimaryContainer.copy(alpha = .8f), maxLines = 1)
        }
    }
}
