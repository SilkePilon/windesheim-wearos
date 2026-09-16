package nl.silkepilon.windesheim.ui.week

import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.ScreenScaffold
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.domain.model.Lesson
import nl.silkepilon.windesheim.ui.components.ScreenTitle

@Composable
fun WeekScreen(repo: LessonRepository, onLesson: (Lesson) -> Unit, onBack: () -> Unit) {
    ScreenScaffold { ScreenTitle("Week") }
}
