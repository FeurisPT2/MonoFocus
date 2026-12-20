package com.monofocus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.monofocus.ui.MonoFocusApp
import com.monofocus.ui.MonoFocusViewModel
import com.monofocus.ui.theme.MonoFocusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_MonoFocus)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as MonoFocusApplication
        val viewModel = ViewModelProvider(
            this,
            MonoFocusViewModel.Factory(applicationContext, app.container),
        )[MonoFocusViewModel::class.java]

        setContent {
            MonoFocusTheme {
                MonoFocusApp(viewModel = viewModel)
            }
        }
    }
}
