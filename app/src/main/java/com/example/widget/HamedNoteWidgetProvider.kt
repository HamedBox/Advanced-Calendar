package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.HamedNoteApp
import com.example.MainActivity
import com.example.R
import com.example.core.calendar.SolarHijriCalendar
import com.example.core.format.PersianFormatter
import com.example.domain.model.SpaceType
import com.example.domain.model.TaskStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class HamedNoteWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgets(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "widget_quick_action"
        const val ACTION_QUICK_NOTE = "quick_note"
        const val ACTION_QUICK_EXPENSE = "quick_expense"

        fun triggerRefresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, HamedNoteWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    updateAllWidgets(context, mgr, ids)
                }
            }
        }

        suspend fun updateAllWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? HamedNoteApp ?: return
            val prefs = app.container.settingsDataStore.preferencesFlow.first()
            val db = app.container.database
            val now = System.currentTimeMillis()
            val endToday = SolarHijriCalendar.endOfDayMillis(now)

            val tasks = db.productivityDao().getAllTasksOnce()
                .filter { !it.isTrashed && it.status != TaskStatus.COMPLETED.name && it.status != TaskStatus.CANCELLED.name }
            val todayRemaining = tasks.count { it.dueAt != null && it.dueAt <= endToday }

            val spaces = db.financeDao().getAllSpacesOnce().associateBy { it.id }
            val accounts = db.financeDao().getAllAccountsOnce().filter { !it.isArchived }
            val personalBalance = accounts.filter {
                spaces[it.spaceId]?.spaceType == SpaceType.PERSONAL.name && it.currency == prefs.defaultCurrency
            }.sumOf { it.currentBalanceMinor }
            val businessBalance = accounts.filter {
                spaces[it.spaceId]?.spaceType == SpaceType.BUSINESS.name && it.currency == prefs.defaultCurrency
            }.sumOf { it.currentBalanceMinor }

            val dateStr = SolarHijriCalendar.formatShortDate(now, prefs.calendarSystem, prefs.usePersianDigits)
            val hide = prefs.hideFinancialAmounts || prefs.appLockEnabled
            val personalStr = "موجودی شخصی: ${PersianFormatter.formatMoney(personalBalance, prefs.defaultCurrency, prefs.usePersianDigits, hide)}"
            val businessStr = "صندوق مغازه: ${PersianFormatter.formatMoney(businessBalance, prefs.defaultCurrency, prefs.usePersianDigits, hide)}"
            val countStr = if (prefs.usePersianDigits) PersianFormatter.toPersianDigits(todayRemaining.toString()) else todayRemaining.toString()

            for (widgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_hamed_note)
                views.setTextViewText(R.id.widget_date, dateStr)
                views.setTextViewText(R.id.widget_tasks_summary, "کارهای امروز: $countStr مانده")
                views.setTextViewText(R.id.widget_personal_balance, personalStr)
                views.setTextViewText(R.id.widget_business_balance, businessStr)

                val rootPi = PendingIntent.getActivity(
                    context, 10,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_root, rootPi)

                val notePi = PendingIntent.getActivity(
                    context, 11,
                    Intent(context, MainActivity::class.java).putExtra(EXTRA_QUICK_ACTION, ACTION_QUICK_NOTE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_note, notePi)

                val expPi = PendingIntent.getActivity(
                    context, 12,
                    Intent(context, MainActivity::class.java).putExtra(EXTRA_QUICK_ACTION, ACTION_QUICK_EXPENSE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_btn_expense, expPi)

                appWidgetManager.updateAppWidget(widgetId, views)
            }
        }
    }
}
