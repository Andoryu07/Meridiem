package io.github.andoryu07.meridiem

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import io.github.andoryu07.meridiem.ui.Launch
import io.github.andoryu07.meridiem.ui.MainViewModel
import io.github.andoryu07.meridiem.ui.MeridiemRoot

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var launch by mutableStateOf<Launch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) launch = read(intent)
        setContent {
            MeridiemRoot(
                vm, launch, onLaunchHandled = { launch = null },
                onLightStatusIcons = { light ->
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !light
                },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        launch = read(intent)
    }

    private fun read(intent: Intent?): Launch? {
        val id = intent?.getLongExtra(EXTRA_TASK, -1) ?: -1
        return when {
            id > 0 -> Launch.Open(id)
            intent?.action == ACTION_NEW -> Launch.NewTask
            else -> null
        }
    }

    companion object {
        const val EXTRA_TASK = "task"
        const val ACTION_NEW = "io.github.andoryu07.meridiem.NEW_TASK"
    }
}
