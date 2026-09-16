package nl.silkepilon.windesheim.ui.settings

import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.ScreenScaffold
import nl.silkepilon.windesheim.data.settings.SettingsStore
import nl.silkepilon.windesheim.ui.components.ScreenTitle

@Composable
fun SettingsScreen(settings: SettingsStore, onLink: () -> Unit, onBack: () -> Unit) {
    ScreenScaffold { ScreenTitle("Instellingen") }
}
