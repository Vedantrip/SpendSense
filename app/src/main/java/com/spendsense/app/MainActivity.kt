package com.spendsense.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.spendsense.app.notify.DailyCheckWorker
import com.spendsense.app.ui.AppViewModel
import com.spendsense.app.ui.PendingAdd
import com.spendsense.app.ui.SpendSenseApp
import com.spendsense.app.ui.theme.SpendSenseTheme
import com.spendsense.app.util.parseSharedText
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()
    private val pendingAdd = mutableStateOf<PendingAdd?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        scheduleDailyCheck()
        handleIntent(intent)
        setContent {
            SpendSenseTheme {
                SpendSenseApp(
                    viewModel = viewModel,
                    pendingAdd = pendingAdd.value,
                    onPendingAddHandled = { pendingAdd.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Opens the Add form for the quick-add shortcut or for text shared to SpendSense. */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == ACTION_QUICK_ADD -> {
                pendingAdd.value = PendingAdd(draft = null)
                intent.action = Intent.ACTION_MAIN
            }

            intent.action == Intent.ACTION_SEND && intent.type?.startsWith("text/") == true -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    pendingAdd.value = PendingAdd(draft = parseSharedText(text))
                }
                intent.removeExtra(Intent.EXTRA_TEXT)
            }
        }
    }

    /** Checks alerts about once a day, even when the app is closed. */
    private fun scheduleDailyCheck() {
        val request = PeriodicWorkRequestBuilder<DailyCheckWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "spendsense-daily-check",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private companion object {
        const val ACTION_QUICK_ADD = "com.spendsense.app.action.QUICK_ADD"
    }
}
