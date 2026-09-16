package nl.silkepilon.windesheim.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.runtime.Composable
import androidx.wear.tooling.preview.devices.WearDevices
import androidx.compose.ui.tooling.preview.Preview
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true)
@Composable
fun HeroCardPreview() {
    WindesheimTheme(dynamic = false) {
        HeroCard("Volgende les over", "23", "min", "Leerteam · 14:30 – 15:30", 0.62f, Icons.Filled.DirectionsWalk)
    }
}
