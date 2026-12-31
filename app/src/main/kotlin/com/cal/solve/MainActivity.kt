package com.cal.solve

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.cal.solve.ui.CalSolveApp
import com.cal.solve.ui.state.CalSolveViewModel
import com.cal.solve.ui.theme.CalSolveTheme

class MainActivity : ComponentActivity() {
    private val vm: CalSolveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            CalSolveTheme {
                CalSolveApp(vm = vm)
            }
        }
    }

    override fun onStop() {
        vm.onAppBackgrounded()
        super.onStop()
    }
}
