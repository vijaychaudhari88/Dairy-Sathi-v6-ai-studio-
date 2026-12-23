package com.example.crash

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.MainActivity
import com.example.di.AppContainer
import com.example.ui.theme.DairySathiTheme
import kotlinx.coroutines.launch

class CrashRecoveryActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val stackSummary = intent.getStringExtra("crash_summary") ?: "Unexpected application interruption."
        val container = AppContainer.getInstance(this)

        setContent {
            val scope = rememberCoroutineScope()
            var statusMessage by remember { mutableStateOf("") }
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/zip")
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val farmerId = container.prefs.getActiveFarmerId()
                        val res = container.backupEngine.exportEncryptedZipToSaf(farmerId, uri, passphrase = null)
                        statusMessage = if (res.isSuccess) "Emergency backup ZIP saved safely." else "Export failed: ${res.exceptionOrNull()?.message}"
                    }
                }
            }

            DairySathiTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Dairy Sathi Safe Recovery Mode")
                        Spacer(Modifier.height(12.dp))
                        Text(stackSummary.take(280))
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = {
                                exportLauncher.launch("dairysathi_emergency_backup_${System.currentTimeMillis()}.zip")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .testTag("crash_export_backup_btn")
                        ) {
                            Text("1-Tap Emergency Backup ZIP")
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                startActivity(
                                    Intent(this@CrashRecoveryActivity, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                                    }
                                )
                                finish()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(60.dp)
                                .testTag("crash_restart_btn")
                        ) {
                            Text("Restart Dairy Sathi")
                        }
                        if (statusMessage.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(statusMessage)
                        }
                    }
                }
            }
        }
    }
}
