package com.example.data.local

import android.content.Context
import android.util.Log
import com.example.data.catalog.PdiChecklistTemplate
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

data class SessionRecoveryState(
    val screenType: String = SCREEN_DASHBOARD,
    val activeInspectionId: String = "",
    val editorStep: Int = 0,
    val selectedCategory: String = PdiChecklistTemplate.CAT_EXTERIOR,
    val selectedTemplateId: String = PdiChecklistTemplate.DEFAULT_STANDARD_TEMPLATE_ID,
    val savedAtEpochMs: Long = 0L
) {
    companion object {
        const val SCREEN_DASHBOARD = "DASHBOARD"
        const val SCREEN_TEMPLATES = "TEMPLATES"
        const val SCREEN_EDITOR = "EDITOR"
        const val SCREEN_REPORT_DETAIL = "REPORT_DETAIL"
    }
}

class CrashRecoveryManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveSession(state: SessionRecoveryState, synchronous: Boolean = false) {
        val editor = prefs.edit()
            .putString(KEY_SCREEN_TYPE, state.screenType)
            .putString(KEY_ACTIVE_INSPECTION_ID, state.activeInspectionId)
            .putInt(KEY_EDITOR_STEP, state.editorStep.coerceIn(0, 3))
            .putString(KEY_SELECTED_CATEGORY, state.selectedCategory)
            .putString(KEY_SELECTED_TEMPLATE_ID, state.selectedTemplateId)
            .putLong(KEY_SAVED_AT_MS, System.currentTimeMillis())
        if (synchronous) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    fun loadSession(): SessionRecoveryState {
        return SessionRecoveryState(
            screenType = prefs.getString(KEY_SCREEN_TYPE, SessionRecoveryState.SCREEN_DASHBOARD)
                ?: SessionRecoveryState.SCREEN_DASHBOARD,
            activeInspectionId = prefs.getString(KEY_ACTIVE_INSPECTION_ID, "").orEmpty(),
            editorStep = prefs.getInt(KEY_EDITOR_STEP, 0).coerceIn(0, 3),
            selectedCategory = prefs.getString(KEY_SELECTED_CATEGORY, PdiChecklistTemplate.CAT_EXTERIOR)
                ?: PdiChecklistTemplate.CAT_EXTERIOR,
            selectedTemplateId = prefs.getString(
                KEY_SELECTED_TEMPLATE_ID,
                PdiChecklistTemplate.DEFAULT_STANDARD_TEMPLATE_ID
            ) ?: PdiChecklistTemplate.DEFAULT_STANDARD_TEMPLATE_ID,
            savedAtEpochMs = prefs.getLong(KEY_SAVED_AT_MS, 0L)
        )
    }

    fun registerEmergencyFlush(flushCallback: () -> Unit) {
        emergencyFlushRef.set(flushCallback)
        installUncaughtExceptionHookIfNeeded()
    }

    fun clearEmergencyFlush() {
        emergencyFlushRef.set(null)
    }

    companion object {
        private const val TAG = "CrashRecoveryMgr"
        private const val PREFS_NAME = "drivecheck_crash_recovery"
        private const val KEY_SCREEN_TYPE = "screen_type"
        private const val KEY_ACTIVE_INSPECTION_ID = "active_inspection_id"
        private const val KEY_EDITOR_STEP = "editor_step"
        private const val KEY_SELECTED_CATEGORY = "selected_category"
        private const val KEY_SELECTED_TEMPLATE_ID = "selected_template_id"
        private const val KEY_SAVED_AT_MS = "saved_at_ms"

        private val hookInstalled = AtomicBoolean(false)
        private val emergencyFlushRef = AtomicReference<(() -> Unit)?>(null)

        private fun installUncaughtExceptionHookIfNeeded() {
            if (!hookInstalled.compareAndSet(false, true)) return
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    Log.w(TAG, "Uncaught crash detected on ${thread.name}; flushing active PDI progress.")
                    emergencyFlushRef.get()?.invoke()
                } catch (flushError: Throwable) {
                    Log.e(TAG, "Emergency crash flush encountered an error", flushError)
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
        }
    }
}
