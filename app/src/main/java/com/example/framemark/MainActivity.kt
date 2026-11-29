package com.example.framemark

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.framemark.ui.editor.EditorRoute
import com.example.framemark.ui.editor.EditorViewModel
import com.example.framemark.ui.editor.EditorViewModelFactory
import com.example.framemark.ui.theme.FramemarkTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as FrameMarkApp).container
        setContent {
            FramemarkTheme {
                val viewModel: EditorViewModel = viewModel(
                    factory = EditorViewModelFactory(container),
                )
                EditorRoute(viewModel)
            }
        }
    }
}
