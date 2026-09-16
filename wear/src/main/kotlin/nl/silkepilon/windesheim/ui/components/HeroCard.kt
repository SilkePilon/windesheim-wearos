package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.drawWithCache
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
    Card(
        onClick = onClick ?: {}, enabled = onClick != null, shape = shape,
        colors = CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer),
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            Modifier.fillMaxWidth()
                .drawWithCache {
                    val brush = Brush.radialGradient(
                        listOf(c.primary.copy(alpha = 0.35f), c.primaryContainer.copy(alpha = 0f)),
                        center = Offset(size.width * 0.15f, size.height * 1.1f),
                        radius = size.width * 0.85f,
                    )
                    onDrawBehind { drawRect(brush) }
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = c.onPrimaryContainer.copy(alpha = .8f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(value, style = MaterialTheme.typography.numeralLarge, fontWeight = FontWeight.Bold)
                    Text(unit, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        progress = { progress ?: 0f }, strokeWidth = 6.dp, modifier = Modifier.fillMaxSize(),
                        colors = ProgressIndicatorDefaults.colors(indicatorColor = c.primary, trackColor = c.onPrimaryContainer.copy(alpha = .18f)),
                    )
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Text(footer, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                 color = c.onPrimaryContainer.copy(alpha = .8f), maxLines = 2,
                 overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
