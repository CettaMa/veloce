package com.example.gpsspeedlogger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.gpsspeedlogger.theme.VeloceTheme

import com.example.gpsspeedlogger.ui.main.MainScreen
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    // MapLibre must be initialized before any MapView is created, otherwise
    // the app crashes on startup (native renderer + config not set up).
    MapLibre.getInstance(this)

    enableEdgeToEdge()
    setContent {
      VeloceTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            MainScreen()
        }
      }
    }
  }
}