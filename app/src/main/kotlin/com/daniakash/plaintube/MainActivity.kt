package com.daniakash.plaintube

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.daniakash.plaintube.ui.PlainTubeApp
import com.daniakash.plaintube.ui.theme.PlainTubeTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { PlainTubeTheme { PlainTubeApp() } }
  }
}
