package com.instinct.callloop

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.instinct.callloop.data.PreferencesManager
import com.instinct.callloop.service.CallLoopService
import com.instinct.callloop.telecom.DialerRoleHelper
import com.instinct.callloop.ui.MainScreen
import com.instinct.callloop.ui.theme.CallLoopTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefs: PreferencesManager
    private var isDefaultDialer by mutableStateOf(false)
    private var lastCrashLog by mutableStateOf<String?>(null)

    private val defaultDialerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultDialer = DialerRoleHelper.isDefaultDialer(this)
        lastCrashLog = CallLoopApp.readCrashLog(this)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val callGranted = results[Manifest.permission.CALL_PHONE] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (callGranted) {
            CallLoopService.startLoop(this)
        } else {
            Toast.makeText(this, "Call lagane ke liye Phone permission zaroori hai", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        prefs = PreferencesManager.getInstance(this)
        isDefaultDialer = DialerRoleHelper.isDefaultDialer(this)
        lastCrashLog = CallLoopApp.readCrashLog(this)

        // If launched via tel: URI, pre-fill phone number
        intent?.data?.schemeSpecificPart?.takeIf { it.isNotBlank() }?.let { number ->
            prefs.updateConfig { it.copy(phoneNumber = number) }
        }

        setContent {
            val config by prefs.config.collectAsState()
            val loopState by CallLoopService.runtimeState.collectAsState()

            CallLoopTheme(themeMode = config.themeMode) {
                MainScreen(
                    config = config,
                    loopState = loopState,
                    isDefaultDialer = isDefaultDialer,
                    onToggleLoop = {
                        if (loopState.isRunning) {
                            CallLoopService.stopLoop(this)
                        } else {
                            if (config.phoneNumber.isBlank()) {
                                Toast.makeText(this, "Pehle phone number daalein", Toast.LENGTH_SHORT).show()
                            } else {
                                requestNeededPermissionsAndStart()
                            }
                        }
                    },
                    onRequestDefaultDialer = {
                        val intent = DialerRoleHelper.createRequestDefaultDialerIntent(this)
                        if (intent != null) {
                            defaultDialerLauncher.launch(intent)
                        } else {
                            Toast.makeText(
                                this,
                                "Settings > Apps > Default apps > Phone app se select karein",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onUpdateConfig = { updater -> prefs.updateConfig(updater) }
                )

                lastCrashLog?.let { crashText ->
                    AlertDialog(
                        onDismissRequest = {
                            CallLoopApp.clearCrashLog(this@MainActivity)
                            lastCrashLog = null
                        },
                        title = { Text("Last Crash Log") },
                        text = {
                            Text(
                                text = crashText,
                                fontSize = 11.sp,
                                modifier = Modifier.verticalScroll(rememberScrollState())
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                CallLoopApp.clearCrashLog(this@MainActivity)
                                lastCrashLog = null
                            }) {
                                Text("Clear & Close")
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isDefaultDialer = DialerRoleHelper.isDefaultDialer(this)
        lastCrashLog = CallLoopApp.readCrashLog(this)
    }

    private fun requestNeededPermissionsAndStart() {
        val needed = mutableListOf(
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.ANSWER_PHONE_CALLS
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = needed.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isEmpty()) {
            CallLoopService.startLoop(this)
        } else {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}
