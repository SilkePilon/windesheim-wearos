package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier = modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1,
    )
}

private val hm = DateTimeFormatter.ofPattern("HH:mm")
fun Long.toHm(): String = Instant.ofEpochMilli(this).atZone(ZoneId.of("Europe/Amsterdam")).format(hm)
