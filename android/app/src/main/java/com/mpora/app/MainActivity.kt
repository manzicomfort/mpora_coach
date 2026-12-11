package com.mpora.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.mpora.app.ui.MporaRoot
import com.mpora.app.ui.MporaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MporaTheme { MporaRoot() }
        }
    }
}
