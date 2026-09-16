package nl.silkepilon.windesheim

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.dynamicColorScheme
import androidx.wear.compose.material3.ColorScheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val scheme = dynamicColorScheme(LocalContext.current) ?: ColorScheme()
            MaterialTheme(colorScheme = scheme) {
                AppScaffold {
                    ScreenScaffold {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Windesheim")
                        }
                    }
                }
            }
        }
    }
}
