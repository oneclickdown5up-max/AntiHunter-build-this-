package com.deadman.security

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.SharedPreferences
import android.util.Log

object DeadmanTimerManager {
    private const val PREFS_NAME = "DeadmanPrefs"
    private const val KEY_LAST_CHECKIN = "last_checkin"
    private const val DEFAULT_TIMEOUT_MS = 24 * 60 * 60 * 1000L // 24 hours

    fun resetTimer(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_LAST_CHECKIN, System.currentTimeMillis()).apply()
        Log.i("DeadmanTimer", "Timer reset via user presence/biometrics.")
    }

    fun checkTimerAndWipeIfNeeded(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCheckin = prefs.getLong(KEY_LAST_CHECKIN, System.currentTimeMillis())
        val timeSinceCheckin = System.currentTimeMillis() - lastCheckin

        if (timeSinceCheckin > DEFAULT_TIMEOUT_MS) {
            Log.e("DeadmanTimer", "Deadman timer expired! Wiping data...")
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            // In a real scenario you need to verify if you have admin rights first.
            try {
                dpm.wipeData(0)
            } catch (e: Exception) {
                Log.e("DeadmanTimer", "Failed to wipe data: ${e.message}")
            }
        } else {
            Log.i("DeadmanTimer", "Timer OK. Time since last checkin: ${timeSinceCheckin / 1000}s")
        }
    }
}
