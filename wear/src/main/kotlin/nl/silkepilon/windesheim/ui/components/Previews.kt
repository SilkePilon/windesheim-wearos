package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.tooling.preview.devices.WearDevices
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true)
@Composable
fun HeroCardPreview() {
    WindesheimTheme(dynamic = false) {
        HeroCard("Volgende les over", "23", "min", "Leerteam · 14:30 – 15:30", 0.62f, Icons.Filled.DirectionsWalk)
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true)
@Composable
fun PillPreview() {
    WindesheimTheme(dynamic = false) {
        Row {
            Pill(Icons.Filled.MeetingRoom, "T3.06", PillColors.Tertiary)
            Spacer(Modifier.width(8.dp))
            Pill(Icons.Filled.Person, "MF Reuvers", PillColors.Secondary)
        }
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true)
@Composable
fun LessonCardPreview() {
    val pastLesson = Lesson(
        uid = "p", start = 1790145000000L, end = 1790150400000L,
        name = "BC1 1.1a", room = "T4.03", teacher = "R Hulsing",
        classGroup = "ICTBC1c", module = "Basisconcepten ICT 1", allDay = false,
    )
    val currentLesson = Lesson(
        uid = "c", start = 1790151300000L, end = 1790156700000L,
        name = "BC1 1.1a", room = "T4.03", teacher = "R Hulsing",
        classGroup = "ICTBC1c", module = "Basisconcepten ICT 1", allDay = false,
    )
    val upcomingLesson = Lesson(
        uid = "u", start = 1790157600000L, end = 1790163000000L,
        name = "BC1 1.1a", room = "T4.03", teacher = "R Hulsing",
        classGroup = "ICTBC1c", module = "Basisconcepten ICT 1", allDay = false,
    )
    WindesheimTheme(dynamic = false) {
        TransformingLazyColumn {
            item {
                val spec = rememberTransformationSpec()
                val transformation = SurfaceTransformation(spec)
                Column {
                    LessonCard(pastLesson, LessonCardState.Past, null, transformation, onClick = {})
                    Spacer(Modifier.height(6.dp))
                    LessonCard(currentLesson, LessonCardState.Current, 0.87f, transformation, onClick = {})
                    Spacer(Modifier.height(6.dp))
                    LessonCard(upcomingLesson, LessonCardState.Upcoming, null, transformation, onClick = {})
                }
            }
        }
    }
}
