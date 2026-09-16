package nl.silkepilon.windesheim.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import kotlinx.coroutines.launch
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.data.settings.SettingsStore

@Composable
fun LinkScreen(settings: SettingsStore, lessons: LessonRepository, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var successCount by remember { mutableStateOf<Int?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var showPhone by remember { mutableStateOf(false) }

    fun tryKey(raw: String?) {
        val key = raw?.let(KeyValidation::extractKey)
        if (key == null) { failure = "Sleutel niet herkend"; return }
        scope.launch {
            busy = true
            lessons.refresh(key, force = true).fold(
                onSuccess = { n -> settings.update { it.copy(icalKey = key) }; successCount = n },
                onFailure = { failure = "Sleutel niet herkend" })
            busy = false
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { tryKey(KeyInputLauncher.result(it.data)) }

    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(scrollState = state) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            item {
                Column(
                    Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                    Text("Rooster koppelen", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Plak de sleutel uit je ical-link (deel na key=)",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Button(
                    onClick = { launcher.launch(KeyInputLauncher.intent()) }, enabled = !busy, transformation = SurfaceTransformation(spec),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    icon = { Icon(Icons.Filled.Keyboard, null) }, secondaryLabel = { Text("of dicteren") },
                ) { Text("Sleutel typen") }
            }
            item {
                Button(
                    onClick = { showPhone = true }, colors = ButtonDefaults.filledTonalButtonColors(), transformation = SurfaceTransformation(spec),
                    modifier = Modifier.fillMaxWidth().transformedHeight(this, spec).minimumVerticalContentPadding(ButtonDefaults.minimumVerticalListContentPadding),
                    icon = { Icon(Icons.Filled.PhoneAndroid, null) }, secondaryLabel = { Text("fase 2") },
                ) { Text("Via telefoon") }
            }
        }
    }
    val confirmationTextStyle = ConfirmationDialogDefaults.curvedTextStyle
    SuccessConfirmationDialog(
        visible = successCount != null, onDismissRequest = onDone,
        curvedText = { successCount?.let { confirmationDialogCurvedText("$it lessen geladen", confirmationTextStyle) } },
    )
    FailureConfirmationDialog(
        visible = failure != null, onDismissRequest = { failure = null },
        curvedText = { confirmationDialogCurvedText(failure ?: "", confirmationTextStyle) },
    )
    val openOnPhoneText = OpenOnPhoneDialogDefaults.text
    val openOnPhoneTextStyle = OpenOnPhoneDialogDefaults.curvedTextStyle
    OpenOnPhoneDialog(
        visible = showPhone, onDismissRequest = { showPhone = false },
        curvedText = { openOnPhoneDialogCurvedText(openOnPhoneText, openOnPhoneTextStyle) },
    )
}
