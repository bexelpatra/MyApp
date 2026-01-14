package com.example.myapplication

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import kotlinx.coroutines.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages widget save operations with timeout, deduplication, and state management.
 */
object WidgetStateManager {
    private const val SAVE_TIMEOUT_MS = 8000L  // 8 second total timeout
    private const val AUTO_RESET_DELAY_MS = 2000L  // Reset UI after 2 seconds

    private val isSaveInProgress = AtomicBoolean(false)
    private var currentJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Executes a save operation with timeout and state management.
     *
     * @param context Application context
     * @param type Save type ("0" for auto, "1" for manual)
     * @param onStateChange Callback for state changes
     * @return true if save started, false if already in progress
     */
    fun executeSave(
        context: Context,
        type: String,
        onStateChange: (WidgetState) -> Unit
    ): Boolean {
        // Deduplication: prevent concurrent saves
        if (!isSaveInProgress.compareAndSet(false, true)) {
            return false
        }

        onStateChange(WidgetState.Loading)

        currentJob = scope.launch {
            try {
                val result = withTimeout(SAVE_TIMEOUT_MS) {
                    withContext(Dispatchers.IO) {
                        performSave(context, type)
                    }
                }

                when (result) {
                    is SaveResult.Success -> {
                        onStateChange(WidgetState.Success("저장 완료"))
                        showToast(context, "위치가 저장되었습니다")
                    }
                    is SaveResult.Error -> {
                        onStateChange(WidgetState.Error(result))
                        showToast(context, result.getLocalizedMessage())
                    }
                }
            } catch (e: TimeoutCancellationException) {
                val timeoutError = SaveResult.Error.LocationTimeout
                onStateChange(WidgetState.Error(timeoutError))
                showToast(context, timeoutError.getLocalizedMessage())
            } catch (e: Exception) {
                val unknownError = SaveResult.Error.Unknown(e.message)
                onStateChange(WidgetState.Error(unknownError))
                showToast(context, unknownError.getLocalizedMessage())
            } finally {
                // Auto-reset to idle state after delay
                delay(AUTO_RESET_DELAY_MS)
                onStateChange(WidgetState.Idle)
                isSaveInProgress.set(false)
            }
        }

        return true
    }

    /**
     * Cancels any ongoing save operation.
     */
    fun cancelSave() {
        currentJob?.cancel()
        isSaveInProgress.set(false)
    }

    /**
     * Checks if a save operation is currently in progress.
     */
    fun isSaving(): Boolean = isSaveInProgress.get()

    private suspend fun performSave(context: Context, type: String): SaveResult {
        return try {
            val webAppInterface = WebAppInterface(context, FileIO())
            val jsonData = buildSaveJson(type)
            webAppInterface.saveWithResult(jsonData)
        } catch (e: Exception) {
            SaveResult.Error.Unknown(e.message)
        }
    }

    private fun buildSaveJson(type: String): String {
        return JSONObject().apply {
            put("data", JSONObject().apply {
                put("time", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    .format(Date()))
                if (type == "1") {
                    put("memo", "홈 위젯 저장")
                }
            })
            put("type", type)
        }.toString()
    }

    private fun showToast(context: Context, message: String) {
        mainHandler.post {
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Updates widget UI based on state.
     */
    fun updateWidgetUI(
        context: Context,
        remoteViews: RemoteViews,
        state: WidgetState,
        saveType: String
    ) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val componentName = ComponentName(context, MyAppWidgetProvider::class.java)

        when (state) {
            is WidgetState.Loading -> {
                if (saveType == "1") {
                    remoteViews.setViewVisibility(R.id.saveProgressBar, View.VISIBLE)
                    remoteViews.setViewVisibility(R.id.saveButton, View.INVISIBLE)
                } else {
                    remoteViews.setViewVisibility(R.id.stopProgressBar, View.VISIBLE)
                    remoteViews.setViewVisibility(R.id.stopButton, View.INVISIBLE)
                }
            }
            is WidgetState.Success -> {
                // Show success indicator briefly
                if (saveType == "1") {
                    remoteViews.setViewVisibility(R.id.saveProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.saveButton, View.VISIBLE)
                } else {
                    remoteViews.setViewVisibility(R.id.stopProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.stopButton, View.VISIBLE)
                }
            }
            is WidgetState.Error -> {
                // Show error state briefly
                if (saveType == "1") {
                    remoteViews.setViewVisibility(R.id.saveProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.saveButton, View.VISIBLE)
                } else {
                    remoteViews.setViewVisibility(R.id.stopProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.stopButton, View.VISIBLE)
                }
            }
            is WidgetState.Idle -> {
                // Reset to normal state
                if (saveType == "1") {
                    remoteViews.setViewVisibility(R.id.saveProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.saveButton, View.VISIBLE)
                } else {
                    remoteViews.setViewVisibility(R.id.stopProgressBar, View.GONE)
                    remoteViews.setViewVisibility(R.id.stopButton, View.VISIBLE)
                }
            }
        }

        appWidgetManager.updateAppWidget(componentName, remoteViews)
    }
}
