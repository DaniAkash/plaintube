package com.daniakash.plaintube.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.daniakash.plaintube.R
import com.daniakash.plaintube.ui.theme.PlainTubeTheme

@Composable
fun PlainTubeApp(modifier: Modifier = Modifier) {
  Surface(modifier.fillMaxSize()) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
    }
  }
}

@Preview
@Composable
private fun PlainTubeAppPreview() {
  PlainTubeTheme { PlainTubeApp() }
}
