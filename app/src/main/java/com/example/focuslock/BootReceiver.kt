package com.example.focuslock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val remainingMs = LockPreferences.getRemainingMs(context)
        if (remainingMs > 0L) {
            // Restart the service using the saved end time
            val serviceIntent = Intent(context, FocusLockService::class.java).apply {
                putExtra(FocusLockService.EXTRA_END_TIME_MS, LockPreferences.getLockEndTime(context))
            }
            try {
                ContextCompat.startForegroundService(context, serviceIntent)
            } catch (e: Exception) {
                Log.e("FocusLock", "Unable to restart FocusLockService on boot", e)
            }
        } else {
            LockPreferences.clearLock(context)
        }
    }
}
