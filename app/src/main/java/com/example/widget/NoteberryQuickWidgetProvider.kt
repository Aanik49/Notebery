package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.NoteberryDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Noteberry Quick-Capture Home Screen Widget.
 * Lets users jot a new note, open a handwriting sketch, browse templates,
 * or jump to the Digital Planner directly from their Android home screen
 * while never exposing private/locked note contents.
 */
class NoteberryQuickWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val noteCount = querySafeNoteCount(context)
                appWidgetIds.forEach { widgetId ->
                    val views = buildWidgetRemoteViews(context, noteCount)
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_WIDGET_ACTION = "com.example.widget.EXTRA_WIDGET_ACTION"
        const val ACTION_QUICK_NOTE = "quick_note"
        const val ACTION_QUICK_SKETCH = "quick_sketch"
        const val ACTION_OPEN_TEMPLATES = "open_templates"
        const val ACTION_OPEN_PLANNER = "open_planner"

        fun requestRefresh(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val component = ComponentName(appCtx, NoteberryQuickWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                val count = querySafeNoteCount(appCtx)
                ids.forEach { widgetId ->
                    manager.updateAppWidget(widgetId, buildWidgetRemoteViews(appCtx, count))
                }
            }
        }

        fun canRequestPin(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return try {
                AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported
            } catch (_: Exception) {
                false
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return try {
                val manager = AppWidgetManager.getInstance(context)
                if (!manager.isRequestPinAppWidgetSupported) return false
                val provider = ComponentName(context, NoteberryQuickWidgetProvider::class.java)
                manager.requestPinAppWidget(provider, null, null)
            } catch (_: Exception) {
                false
            }
        }

        private suspend fun querySafeNoteCount(context: Context): Int? {
            return try {
                val uid = Firebase.auth.currentUser?.uid ?: return null
                val dao = NoteberryDatabase.getInstance(context).dao()
                dao.getAllNotesForSync(uid).count { !it.deleted }
            } catch (_: Exception) {
                null
            }
        }

        private fun buildWidgetRemoteViews(context: Context, activeNoteCount: Int?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_noteberry_quick)

            val subtitle = when {
                activeNoteCount == null -> "Encrypted Quick Capture"
                activeNoteCount == 1 -> "1 private note • Tap to capture"
                else -> "$activeNoteCount private notes • Tap to capture"
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            views.setOnClickPendingIntent(
                R.id.widget_header_row,
                createActionPendingIntent(context, ACTION_QUICK_NOTE, 100)
            )
            views.setOnClickPendingIntent(
                R.id.widget_quick_capture_pill,
                createActionPendingIntent(context, ACTION_QUICK_NOTE, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_sketch,
                createActionPendingIntent(context, ACTION_QUICK_SKETCH, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_templates,
                createActionPendingIntent(context, ACTION_OPEN_TEMPLATES, 103)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_planner,
                createActionPendingIntent(context, ACTION_OPEN_PLANNER, 104)
            )
            return views
        }

        private fun createActionPendingIntent(
            context: Context,
            actionKey: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = "com.example.action.$actionKey"
                putExtra(EXTRA_WIDGET_ACTION, actionKey)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getActivity(context, requestCode, intent, flags)
        }
    }
}
