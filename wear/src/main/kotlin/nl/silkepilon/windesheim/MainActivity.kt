package nl.silkepilon.windesheim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.material3.AppScaffold
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme
import nl.silkepilon.windesheim.ui.today.TodayScreen
import nl.silkepilon.windesheim.ui.today.TodayViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as App).graph
        setContent {
            WindesheimTheme {
                AppScaffold {
                    val vm: TodayViewModel = viewModel { TodayViewModel(graph.lessons, graph.settings.settings) }
                    TodayScreen(vm, onLesson = {}, onTravel = {}, onWeek = {}, onSettings = {})
                }
            }
        }
    }
}
