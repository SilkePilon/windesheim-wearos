package nl.silkepilon.windesheim.ui.lesson

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.*
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.ui.components.InfoRow
import nl.silkepilon.windesheim.ui.components.toHm

@Composable
fun LessonDetailScreen(repo: LessonRepository, uid: String, onBack: () -> Unit) {
    val lessons by repo.lessons.collectAsState()
    val lesson = lessons.firstOrNull { it.uid == uid }
    val state = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = state,
        edgeButton = {
            EdgeButton(onClick = onBack, buttonSize = EdgeButtonSize.Medium, colors = ButtonDefaults.filledTonalButtonColors()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(6.dp))
                Text("Terug")
            }
        },
    ) { padding ->
        TransformingLazyColumn(state = state, contentPadding = padding, modifier = Modifier.fillMaxSize()) {
            if (lesson == null) {
                item { Text("Les niet gevonden", Modifier.transformedHeight(this, spec)) }
            } else {
                item {
                    Column(
                        Modifier.fillMaxWidth().transformedHeight(this, spec)
                            .minimumVerticalContentPadding(ListHeaderDefaults.minimumTopListContentPadding),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            "${lesson.start.toHm()} – ${lesson.end.toHm()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            lesson.room.ifEmpty { "—" },
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(lesson.name, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                item { InfoRow(Icons.Filled.Person, "Docent", lesson.teacher.ifEmpty { "—" }, Modifier.transformedHeight(this, spec)) }
                item { InfoRow(Icons.Filled.Groups, "Klas", lesson.classGroup, Modifier.transformedHeight(this, spec)) }
                item { InfoRow(Icons.Filled.School, "Onderwijseenheid", lesson.module.ifEmpty { "—" }, Modifier.transformedHeight(this, spec)) }
                if (lesson.building.isNotEmpty()) item {
                    val floor = lesson.floor.let { if (it == "0") "begane grond" else "${it}e verdieping" }
                    InfoRow(Icons.Filled.Apartment, "Gebouw", "${lesson.building} · $floor", Modifier.transformedHeight(this, spec))
                }
            }
        }
    }
}
