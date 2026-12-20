package com.example.lightsensorapp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.lightsensorapp.MainActivity
import com.example.lightsensorapp.R
import com.example.lightsensorapp.data.local.LightDatabase
import com.example.lightsensorapp.data.preferences.AppPreferences
import com.example.lightsensorapp.service.LightRecordingService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class LightWidgetProvider : AppWidgetProvider() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == ACTION_TOGGLE) {
            val isRunning = LightRecordingService.isRunning.value
            if (isRunning) {
                LightRecordingService.stop(context)
            } else {
                LightRecordingService.start(context)
            }
            // Delay slightly for service state to update, then update widgets
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, LightWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            onUpdate(context, appWidgetManager, appWidgetIds)
        } else if (action == ACTION_REFRESH || action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val thisWidget = ComponentName(context, LightWidgetProvider::class.java)
            val appWidgetIds = appWidgetManager.getAppWidgetIds(thisWidget)
            onUpdate(context, appWidgetManager, appWidgetIds)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "com.example.lightsensorapp.action.WIDGET_TOGGLE"
        const val ACTION_REFRESH = "com.example.lightsensorapp.action.WIDGET_REFRESH"

        fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_light)

            val isRunning = LightRecordingService.isRunning.value
            val currentLux = LightRecordingService.currentLux.value
            val toggleText = if (isRunning) "Stop" else "Start"

            views.setTextViewText(R.id.widget_lux_text, String.format(Locale.getDefault(), "%.1f lux", currentLux))
            views.setTextViewText(R.id.widget_btn_toggle, toggleText)

            // Resolve session name and env label asynchronously or from prefs
            val prefs = AppPreferences(context)
            val activeSessionId = prefs.activeSessionId

            // Launch a quick coroutine or fetch session title
            CoroutineScope(Dispatchers.IO).launch {
                val db = LightDatabase.getDatabase(context)
                val session = db.sessionDao().getSessionSnapshot(activeSessionId)
                val sessionTitle = session?.name ?: "Default Session"
                val envLabel = if (isRunning) "Active Logger" else "Paused"

                withContext(Dispatchers.Main) {
                    views.setTextViewText(R.id.widget_session_title, sessionTitle)
                    views.setTextViewText(R.id.widget_env_label, envLabel)
                    
                    // Click intent to open app
                    val openIntent = Intent(context, MainActivity::class.java)
                    val openPending = PendingIntent.getActivity(
                        context,
                        0,
                        openIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_lux_text, openPending)
                    views.setOnClickPendingIntent(R.id.widget_session_title, openPending)

                    // Toggle button intent
                    val toggleIntent = Intent(context, LightWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE
                    }
                    val togglePending = PendingIntent.getBroadcast(
                        context,
                        1,
                        toggleIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_btn_toggle, togglePending)

                    // Refresh button intent
                    val refreshIntent = Intent(context, LightWidgetProvider::class.java).apply {
                        action = ACTION_REFRESH
                    }
                    val refreshPending = PendingIntent.getBroadcast(
                        context,
                        2,
                        refreshIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPending)

                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }
    }
}
