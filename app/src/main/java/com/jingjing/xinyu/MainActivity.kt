package com.jingjing.xinyu

import android.os.Bundle
import android.os.Build
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jingjing.xinyu.ui.AppViewModel
import com.jingjing.xinyu.ui.XinyuApp
import com.jingjing.xinyu.ui.theme.XinyuTheme
import com.jingjing.xinyu.widget.WujianWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels {
        AppViewModel.factory((application as WujianApplication).container)
    }
    private val launchTarget = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Xinyu)
        super.onCreate(savedInstanceState)
        launchTarget.value = intent.getStringExtra(WujianWidgetProvider.EXTRA_LAUNCH_TARGET)
        enableEdgeToEdge()
        setContent {
            val settings by appViewModel.settings.collectAsStateWithLifecycle()
            val requestedTarget by launchTarget.collectAsStateWithLifecycle()
            XinyuTheme(themePreference = settings.themePreference) {
                XinyuApp(
                    viewModel = appViewModel,
                    launchTarget = requestedTarget,
                    onLaunchTargetConsumed = { launchTarget.value = null },
                )
            }
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1040)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchTarget.value = intent.getStringExtra(WujianWidgetProvider.EXTRA_LAUNCH_TARGET)
    }
}
