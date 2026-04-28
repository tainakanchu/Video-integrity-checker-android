package dev.tainakanchu.vic

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.tainakanchu.vic.ui.AppNav
import dev.tainakanchu.vic.ui.theme.VicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VicTheme {
                AppNav()
            }
        }
    }
}
