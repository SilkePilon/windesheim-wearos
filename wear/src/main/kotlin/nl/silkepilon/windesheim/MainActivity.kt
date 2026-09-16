package nl.silkepilon.windesheim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.navigation3.rememberSwipeDismissableSceneStrategy
import nl.silkepilon.windesheim.ui.lesson.LessonDetailScreen
import nl.silkepilon.windesheim.ui.nav.LessonDetail
import nl.silkepilon.windesheim.ui.nav.Link
import nl.silkepilon.windesheim.ui.nav.SettingsRoute
import nl.silkepilon.windesheim.ui.nav.Today
import nl.silkepilon.windesheim.ui.nav.TrainDetail
import nl.silkepilon.windesheim.ui.nav.Travel
import nl.silkepilon.windesheim.ui.nav.Week
import nl.silkepilon.windesheim.ui.settings.LinkScreen
import nl.silkepilon.windesheim.ui.settings.SettingsScreen
import nl.silkepilon.windesheim.ui.theme.WindesheimTheme
import nl.silkepilon.windesheim.ui.today.TodayScreen
import nl.silkepilon.windesheim.ui.today.TodayViewModel
import nl.silkepilon.windesheim.ui.travel.TrainDetailScreen
import nl.silkepilon.windesheim.ui.travel.TravelScreen
import nl.silkepilon.windesheim.ui.travel.TravelViewModel
import nl.silkepilon.windesheim.ui.week.WeekScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val graph = (application as App).graph
        // Debug-only developer hook: `adb shell am start -n nl.silkepilon.windesheim/.MainActivity --es ical_key <GUID>`
        if (BuildConfig.DEBUG) {
            intent?.getStringExtra("ical_key")?.let { raw ->
                nl.silkepilon.windesheim.ui.settings.KeyValidation.extractKey(raw)?.let { key ->
                    kotlinx.coroutines.runBlocking { graph.settings.update { it.copy(icalKey = key) } }
                }
            }
        }
        setContent {
            // Only the one field the theme needs: collecting the whole Settings object here
            // recomposes the entire app on any unrelated settings write.
            val dynamicColor by remember(graph) {
                graph.settings.settings.map { it.dynamicColor }.distinctUntilChanged()
            }.collectAsState(initial = true)
            WindesheimTheme(dynamic = dynamicColor) {
                AppScaffold {
                    val backStack = rememberNavBackStack(Today)
                    // Never let the root entry be popped: NavDisplay throws on an empty back stack.
                    val back: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() else finish() }
                    val todayVm: TodayViewModel = viewModel { TodayViewModel(graph.lessons, graph.settings.settings) }
                    NavDisplay(
                        backStack = backStack,
                        onBack = back,
                        sceneStrategies = listOf(rememberSwipeDismissableSceneStrategy()),
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        entryProvider = entryProvider {
                            entry<Today> {
                                TodayScreen(todayVm,
                                    onLesson = { backStack.add(LessonDetail(it.uid)) },
                                    onTravel = { backStack.add(Travel) },
                                    onWeek = { backStack.add(Week) },
                                    onSettings = { backStack.add(SettingsRoute) })
                            }
                            entry<LessonDetail> { key -> LessonDetailScreen(graph.lessons, key.uid, onBack = back) }
                            entry<Week> { WeekScreen(graph.lessons, onLesson = { backStack.add(LessonDetail(it.uid)) }, onBack = back) }
                            entry<Travel> {
                                val vm: TravelViewModel = viewModel(viewModelStoreOwner = this@MainActivity) {
                                    TravelViewModel(graph.travel, graph.lessons, graph.settings.settings, graph.location, appContext = graph.context)
                                }
                                TravelScreen(vm, onTrain = { backStack.add(TrainDetail(it)) })
                            }
                            entry<TrainDetail> { key ->
                                val vm: TravelViewModel = viewModel(viewModelStoreOwner = this@MainActivity) {
                                    TravelViewModel(graph.travel, graph.lessons, graph.settings.settings, graph.location, appContext = graph.context)
                                }
                                TrainDetailScreen(vm, key.index, onBack = back)
                            }
                            entry<SettingsRoute> { SettingsScreen(graph.settings, onLink = { backStack.add(Link) }, onBack = back) }
                            entry<Link> { LinkScreen(graph.settings, graph.lessons, onDone = { if (backStack.size > 1) backStack.removeAll { it != Today } }) }
                        },
                    )
                }
            }
        }
    }
}
