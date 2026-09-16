package nl.silkepilon.windesheim.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.dynamicColorScheme

@Composable
fun WindesheimTheme(dynamic: Boolean = true, content: @Composable () -> Unit) {
    val scheme = (if (dynamic) dynamicColorScheme(LocalContext.current) else null) ?: WindesheimColorScheme
    MaterialTheme(colorScheme = scheme, motionScheme = MotionScheme.expressive(), content = content)
}
