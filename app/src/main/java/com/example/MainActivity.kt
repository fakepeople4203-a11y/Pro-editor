package com.example

import android.content.ComponentCallbacks2
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.core.configureAppCheck
import com.example.engine.ClipThumbnailCache
import com.example.navigation.ProEditorAppRoot
import com.example.ui.theme.ProEditorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required: Configure Firebase App Check with launch intent before setContent / ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            ProEditorTheme {
                ProEditorAppRoot()
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        ClipThumbnailCache.trimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        ClipThumbnailCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
    }
}
