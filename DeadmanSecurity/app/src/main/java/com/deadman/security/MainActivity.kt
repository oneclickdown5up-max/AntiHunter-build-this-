package com.deadman.security

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.VpnService
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private lateinit var executor: Executor
    private lateinit var biometricPrompt: BiometricPrompt
    private lateinit var promptInfo: BiometricPrompt.PromptInfo
    private lateinit var tvLogs: TextView

    private val VPN_REQUEST_CODE = 100
    private val ADMIN_REQUEST_CODE = 101

    private val logReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val msg = intent?.getStringExtra(FirewallVpnService.EXTRA_LOG_MESSAGE)
            if (msg != null) {
                appendLog(msg)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvLogs = findViewById(R.id.tvLogs)

        setupBiometrics()
        setupWorker()

        findViewById<Button>(R.id.btnEnableAdmin).setOnClickListener {
            enableDeviceAdmin()
        }

        findViewById<Button>(R.id.btnStartFirewall).setOnClickListener {
            startVpn()
        }

        findViewById<Button>(R.id.btnBiometricCheckin).setOnClickListener {
            biometricPrompt.authenticate(promptInfo)
        }

        LocalBroadcastManager.getInstance(this).registerReceiver(
            logReceiver, IntentFilter(FirewallVpnService.ACTION_LOG_UPDATE)
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(logReceiver)
    }

    private fun appendLog(msg: String) {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        val time = sdf.format(Date())
        val currentText = tvLogs.text.toString()
        val newText = "[$time] $msg\n$currentText"
        tvLogs.text = newText
    }

    private fun setupBiometrics() {
        executor = ContextCompat.getMainExecutor(this)
        biometricPrompt = BiometricPrompt(this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    DeadmanTimerManager.resetTimer(this@MainActivity)
                    Toast.makeText(applicationContext, "Check-in successful! Timer reset.", Toast.LENGTH_SHORT).show()
                    appendLog("Biometric Check-in successful.")
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(applicationContext, "Authentication error: $errString", Toast.LENGTH_SHORT).show()
                    appendLog("Biometric Check-in failed: $errString")
                }
            })

        promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Deadman Check-in")
            .setSubtitle("Verify identity to prevent device wipe")
            .setNegativeButtonText("Cancel")
            .build()
    }

    private fun setupWorker() {
        // Schedule a worker to check the timer periodically (e.g., every 15 minutes)
        val workRequest = PeriodicWorkRequestBuilder<DeadmanWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("DeadmanWorker", androidx.work.ExistingPeriodicWorkPolicy.KEEP, workRequest)
    }

    private fun enableDeviceAdmin() {
        val componentName = ComponentName(this, DeadmanAdminReceiver::class.java)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
        intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
        intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Required for deadman self-destruct functionality.")
        startActivityForResult(intent, ADMIN_REQUEST_CODE)
    }

    private fun startVpn() {
        val intent = VpnService.prepare(this)
        if (intent != null) {
            startActivityForResult(intent, VPN_REQUEST_CODE)
        } else {
            onActivityResult(VPN_REQUEST_CODE, RESULT_OK, null)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VPN_REQUEST_CODE && resultCode == RESULT_OK) {
            val vpnIntent = Intent(this, FirewallVpnService::class.java)
            startService(vpnIntent)
            Toast.makeText(this, "Firewall Started", Toast.LENGTH_SHORT).show()
        } else if (requestCode == ADMIN_REQUEST_CODE && resultCode == RESULT_OK) {
            Toast.makeText(this, "Device Admin Enabled", Toast.LENGTH_SHORT).show()
            appendLog("Device Admin Enabled.")
        }
    }
}
