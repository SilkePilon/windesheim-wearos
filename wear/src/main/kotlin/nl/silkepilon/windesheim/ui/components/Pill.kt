package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

enum class PillColors { Tertiary, Secondary }

@Composable
fun Pill(icon: ImageVector, text: String, colors: PillColors = PillColors.Tertiary, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (colors) {
        PillColors.Tertiary -> c.tertiaryContainer to c.onTertiaryContainer
        PillColors.Secondary -> c.secondaryContainer to c.onSecondaryContainer
    }
    Row(
        modifier.heightIn(min = 40.dp).background(bg, CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1,
         overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, softWrap = false)
    }
}
