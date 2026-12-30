package com.cal.solve

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cal.solve.ui.CalSolveApp
import com.cal.solve.ui.theme.CalSolveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CalSolveTheme {
                CalSolveApp()
            }
        }
    }
}
