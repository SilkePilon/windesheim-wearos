package nl.silkepilon.windesheim.ui.nav

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable object Today : NavKey
@Serializable data class LessonDetail(val uid: String) : NavKey
@Serializable object Week : NavKey
@Serializable object Travel : NavKey
@Serializable data class TrainDetail(val index: Int) : NavKey
@Serializable object SettingsRoute : NavKey
@Serializable object Link : NavKey
