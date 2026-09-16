package nl.silkepilon.windesheim.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.dynamicColorScheme

@Composable
fun WindesheimTheme(dynamic: Boolean = true, content: @Composable () -> Unit) {
    // dynamicColorScheme is @Composable, so it must be read unconditionally-ish here and
    // then memoised; remember keeps the ColorScheme instance stable across recompositions
    // so MaterialTheme's CompositionLocals don't invalidate the whole tree every frame.
    val dynamicScheme = if (dynamic) dynamicColorScheme(LocalContext.current) else null
    val scheme = remember(dynamic, dynamicScheme) { dynamicScheme ?: WindesheimColorScheme }
    val motion = remember { MotionScheme.expressive() }
    MaterialTheme(colorScheme = scheme, motionScheme = motion, content = content)
}
