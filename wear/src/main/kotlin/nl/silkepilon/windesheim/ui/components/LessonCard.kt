package nl.silkepilon.windesheim.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.*
import nl.silkepilon.windesheim.domain.model.Lesson

enum class LessonCardState { Past, Current, Upcoming }

@Composable
fun LessonCard(
    lesson: Lesson, state: LessonCardState, progress: Float?,
    transformation: SurfaceTransformation, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val colors = if (state == LessonCardState.Current)
        CardDefaults.cardColors(containerColor = c.primaryContainer, contentColor = c.onPrimaryContainer)
    else CardDefaults.cardColors()
    Card(onClick = onClick, colors = colors, transformation = transformation,
         contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
         modifier = modifier.fillMaxWidth().alpha(if (state == LessonCardState.Past) 0.55f else 1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 40.dp)) {
                Text(
                    lesson.start.toHm(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    lesson.end.toHm(), style = MaterialTheme.typography.labelSmall,
                    color = LocalContentColor.current.copy(alpha = .7f), maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    lesson.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${lesson.room} · ${lesson.teacher}", style = MaterialTheme.typography.labelSmall,
                    color = LocalContentColor.current.copy(alpha = .75f), maxLines = 1, softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state == LessonCardState.Current && progress != null) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
            }
            when (state) {
                LessonCardState.Past -> Icon(Icons.Filled.Check, null, tint = c.primaryDim)
                LessonCardState.Current -> Box(
                    Modifier.background(c.primary, CircleShape).padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text("nu", color = c.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                LessonCardState.Upcoming -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
            }
        }
    }
}
