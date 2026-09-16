package nl.silkepilon.windesheim.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.settings.Settings
import nl.silkepilon.windesheim.data.settings.SettingsStore
import nl.silkepilon.windesheim.ui.components.ScreenTitle

private val STATIONS = listOf("AMF" to "Amersfoort Centraal", "UT" to "Utrecht Centraal", "ASD" to "Amsterdam Centraal", "DV" to "Deventer", "ZL" to "Zwolle")

@Composable
fun SettingsScreen(settings: SettingsStore, onLink: () -> Unit, onBack: () -> Unit) {
    val s by settings.settings.collectAsState(initial = Settings())
    val scope = rememberCoroutineScope()
    fun update(block: (Settings) -> Settings) = scope.launch { settings.update(block) }
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    val buttonMinPad = ButtonDefaults.minimumVerticalListContentPadding
    val itemMod: androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope.() -> Modifier = {
        Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(buttonMinPad)
    }
    ScreenScaffold(
        scrollState = state,
        edgeButton = {
            EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Small, colors = ButtonDefaults.filledTonalButtonColors()) {
                Icon(Icons.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize)); Spacer(Modifier.width(6.dp)); Text("Terug")
            }
        },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item { ScreenTitle("Instellingen", Modifier.transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding)) }
            item {
                Button(
                    onClick = onLink, modifier = itemMod(), transformation = SurfaceTransformation(spec), icon = { Icon(Icons.Filled.Link, null) },
                    secondaryLabel = { Text(if (s.icalKey.isBlank()) "Niet gekoppeld" else "ical.windesheim.nl · ${s.icalKey.take(4)}…${s.icalKey.takeLast(3)}") },
                ) { Text("Rooster koppelen") }
            }
            item {
                val next = STATIONS[(STATIONS.indexOfFirst { it.first == s.homeStation } + 1) % STATIONS.size]
                Button(
                    onClick = { update { it.copy(homeStation = next.first, homeStationName = next.second) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    colors = ButtonDefaults.filledTonalButtonColors(), icon = { Icon(Icons.Filled.Home, null) }, secondaryLabel = { Text(s.homeStationName) },
                ) { Text("Thuisstation") }
            }
            item {
                Stepper(
                    value = s.campusWalkMinutes, onValueChange = { v -> update { it.copy(campusWalkMinutes = v) } }, valueProgression = 3..25,
                    decreaseIcon = { Icon(Icons.Filled.Remove, null) }, increaseIcon = { Icon(Icons.Filled.Add, null) },
                    modifier = Modifier.fillMaxWidth().height(96.dp).transformedHeight(this, spec),
                ) {
                    Text(
                        "Looptijd ${s.campusWalkMinutes} min",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
            }
            item {
                SwitchButton(
                    checked = s.notifyDeparture, onCheckedChange = { v -> update { it.copy(notifyDeparture = v) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    icon = { Icon(Icons.Filled.Notifications, null) }, secondaryLabel = { Text("10 min voor vertrek") },
                ) { Text("Vertrekmelding") }
            }
            item {
                SwitchButton(
                    checked = s.dynamicColor, onCheckedChange = { v -> update { it.copy(dynamicColor = v) } }, modifier = itemMod(), transformation = SurfaceTransformation(spec),
                    icon = { Icon(Icons.Filled.Palette, null) }, secondaryLabel = { Text("Dynamische kleuren") },
                ) { Text("Wijzerplaatkleur") }
            }
        }
    }
}
