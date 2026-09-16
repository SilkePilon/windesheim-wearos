package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text

@Composable
fun DaySeparator(day: String, meta: String, today: Boolean, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val accent = if (today) c.primary else c.secondaryDim
    Row(modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(accent, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(day, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
             overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
             color = if (today) c.primary else c.onSurface)
        Spacer(Modifier.width(8.dp))
        // The rule absorbs all slack so both labels keep their intrinsic width.
        Box(Modifier.weight(1f).height(1.dp).background(c.outlineVariant))
        Spacer(Modifier.width(6.dp))
        Text(meta, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
             overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
             color = if (today) c.primary else c.onSurfaceVariant)
    }
}
