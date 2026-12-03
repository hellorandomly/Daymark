package com.daymark.reminders

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews

class ScribbleWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val capture = PendingIntent.getActivity(
            context,
            0,
            spaceIntent(context, SpaceKind.Scribble).putExtra("capture", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val views = RemoteViews(context.packageName, R.layout.scribble_widget).apply {
            setOnClickPendingIntent(R.id.scribble_capture, capture)
        }
        manager.updateAppWidget(appWidgetIds, views)
    }
}
