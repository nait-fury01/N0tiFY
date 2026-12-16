package com.example.notificationworkbench

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.notificationworkbench.ui.WorkbenchApp

class MainActivity : ComponentActivity() {
    var refreshOnResume: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                WorkbenchApp(this)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshOnResume?.invoke()
    }
}
