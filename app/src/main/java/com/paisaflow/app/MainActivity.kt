package com.paisaflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.paisaflow.app.ui.PaisaFlowApp
import com.paisaflow.app.ui.theme.PaisaFlowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PaisaFlowTheme {
                PaisaFlowApp()
            }
        }
    }
}
