package me.yuuhi39.shiika

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import dagger.hilt.android.AndroidEntryPoint
import me.yuuhi39.shiika.ui.navigation.ShiikaApp
import me.yuuhi39.shiika.ui.theme.ShiikaTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ShiikaTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShiikaApp()
                }
            }
        }
    }
}
