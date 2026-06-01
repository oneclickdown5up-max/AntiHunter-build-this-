package com.deadman.security

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.util.Log

class DeadmanAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i(TAG, "Device Admin Enabled")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.i(TAG, "Device Admin Disabled")
    }

    override fun onPasswordFailed(context: Context, intent: Intent) {
        super.onPasswordFailed(context, intent)
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val componentName = getWho(context)
        val failedAttempts = dpm.getCurrentFailedPasswordAttempts()

        Log.w(TAG, "Password failed: $failedAttempts attempts")

        // Example: wipe after 5 failed attempts
        if (failedAttempts >= 5) {
            Log.e(TAG, "Threshold reached. Wiping data...")
            // Perform secure factory reset (crypto-shredding)
            dpm.wipeData(0)
        }
    }

    override fun onPasswordSucceeded(context: Context, intent: Intent) {
        super.onPasswordSucceeded(context, intent)
        Log.i(TAG, "Password succeeded. Resetting failed attempts if applicable.")

        // We could also reset the deadman timer here, since unlocking the phone
        // indicates the user is present.
        DeadmanTimerManager.resetTimer(context)
    }

    companion object {
        private const val TAG = "DeadmanAdminReceiver"
    }
}
