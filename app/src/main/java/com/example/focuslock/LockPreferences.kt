package com.example.focuslock

import android.content.Context
import androidx.core.content.edit

object LockPreferences {
    private const val PREFS_NAME = "focus_lock_prefs"
    private const val KEY_LOCK_END_TIME = "lock_end_time_ms"

    fun saveLockEndTime(context: Context, endTimeMs: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            putLong(KEY_LOCK_END_TIME, endTimeMs)
        }
    }

    fun getLockEndTime(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LOCK_END_TIME, 0L)
    }

    fun clearLock(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit {
            remove(KEY_LOCK_END_TIME)
        }
    }

    fun getRemainingMs(context: Context): Long {
        return (getLockEndTime(context) - System.currentTimeMillis()).coerceAtLeast(0L)
    }
}
