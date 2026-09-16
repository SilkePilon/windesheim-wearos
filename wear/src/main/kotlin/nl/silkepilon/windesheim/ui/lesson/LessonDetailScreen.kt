package nl.silkepilon.windesheim.ui.lesson

import androidx.compose.runtime.Composable
import androidx.wear.compose.material3.ScreenScaffold
import nl.silkepilon.windesheim.data.ical.LessonRepository
import nl.silkepilon.windesheim.ui.components.ScreenTitle

@Composable
fun LessonDetailScreen(repo: LessonRepository, uid: String, onBack: () -> Unit) {
    ScreenScaffold { ScreenTitle("Les") }
}
