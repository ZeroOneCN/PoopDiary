package com.poopdiary.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.Store
import com.poopdiary.app.ui.PoopDiaryTheme
import com.poopdiary.app.ui.RootScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PoopDiaryTheme {
                val state = remember { AppState(Store(applicationContext)) }
                RootScreen(state)
            }
        }
    }
}
