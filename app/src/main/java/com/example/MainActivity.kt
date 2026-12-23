package com.example

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.crash.CrashRecoveryActivity
import com.example.di.AppContainer
import com.example.firebase.configureAppCheck
import com.example.ui.navigation.DairyAppRoot
import com.example.ui.navigation.parseDeepLinkRoute
import com.example.ui.theme.DairySathiTheme
import com.example.ui.viewmodel.DairySathiViewModel
import com.example.workers.DairyNotificationChannels
import com.example.workers.DairyWorkScheduler

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration BEFORE any UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        AppContainer.enableDebugStrictModeIfNeeded()
        installCrashRecoveryHandler()
        DairyNotificationChannels.ensureChannels(this)
        DairyWorkScheduler.schedulePeriodicWorkers(this)

        val container = AppContainer.getInstance(this)
        val deepLinkRoute = parseDeepLinkRoute(intent)

        setContent {
            val vm: DairySathiViewModel = viewModel(factory = DairySathiViewModel.factory(container))
            val prefs by vm.userPrefs.collectAsState()

            DairySathiTheme(
                themeMode = prefs.themeMode,
                languageCode = prefs.languageCode,
                allowIndoorDynamicColor = prefs.allowIndoorDynamicColor
            ) {
                DairyAppRoot(vm = vm, deepLinkRoute = deepLinkRoute)
            }
        }
    }

    private fun installCrashRecoveryHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("DairySathiCrash", "Uncaught exception on ${thread.name}", throwable)
            val handled = runCatching {
                val i = Intent(applicationContext, CrashRecoveryActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    putExtra("crash_summary", "${throwable.javaClass.simpleName}: ${throwable.message}")
                }
                startActivity(i)
            }.isSuccess
            if (!handled) {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
