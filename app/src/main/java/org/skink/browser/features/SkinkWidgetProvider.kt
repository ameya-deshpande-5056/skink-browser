package org.skink.browser.features

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import org.skink.browser.MainActivity
import org.skink.browser.R

/**
 * Lightweight Home Screen search widget that launches Skink's address bar.
 */
class SkinkWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_search)
            val intent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_FOCUS_SEARCH
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_search_root, pi)
            appWidgetManager.updateAppWidget(id, views)
        }
    }

    companion object {
        const val ACTION_FOCUS_SEARCH = "org.skink.browser.ACTION_FOCUS_SEARCH"
    }
}
