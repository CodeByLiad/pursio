package com.aevonex.pursio.capture

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aevonex.pursio.ACTION_EXPENSE
import com.aevonex.pursio.ACTION_INCOME
import com.aevonex.pursio.MainActivity
import com.aevonex.pursio.R

/**
 * Two buttons on the home screen that open a new entry. It shows no amounts on purpose: the home screen
 * is in view of anyone holding the phone, and the app lock cannot cover it.
 */
class AddWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        fun open(action: String, request: Int) = PendingIntent.getActivity(context, request,
            Intent(context, MainActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val views = RemoteViews(context.packageName, R.layout.widget_add)
        views.setOnClickPendingIntent(R.id.widget_expense, open(ACTION_EXPENSE, 1))
        views.setOnClickPendingIntent(R.id.widget_income, open(ACTION_INCOME, 2))
        ids.forEach { manager.updateAppWidget(it, views) }
    }
}
