package com.example.schedulewidget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.util.Calendar

class ScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        private const val SCHEDULE_URL = "https://raspisanie.nikasoft.ru/22811554.html"

        fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences("WidgetPrefs", Context.MODE_PRIVATE)
            val className = prefs.getString("class_$appWidgetId", "9А") ?: "9А"
            val switchHour = prefs.getInt("hour_$appWidgetId", 14)
            val switchMinute = prefs.getInt("minute_$appWidgetId", 0)

            val views = RemoteViews(context.packageName, R.layout.widget_schedule)

            val refreshIntent = Intent(context, ScheduleWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(appWidgetId))
            }
            val refreshPending = PendingIntent.getBroadcast(
                context, appWidgetId, refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_refresh, refreshPending)

            val configIntent = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val configPending = PendingIntent.getActivity(
                context, appWidgetId, configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.tv_header, configPending)

            val targetInfo = getTargetDayInfo(switchHour, switchMinute)
            views.setTextViewText(R.id.tv_header, "$className • ${targetInfo.label}")
            appWidgetManager.updateAppWidget(appWidgetId, views)

            CoroutineScope(Dispatchers.IO).launch {
                val lessonsText = fetchScheduleFromNika(className, targetInfo.dayOfWeek)
                withContext(Dispatchers.Main) {
                    views.setTextViewText(R.id.tv_lessons, lessonsText)
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            }
        }

        private data class TargetDay(val dayOfWeek: Int, val label: String)

        private fun getTargetDayInfo(switchHour: Int, switchMinute: Int): TargetDay {
            val cal = Calendar.getInstance()
            val currentHour = cal.get(Calendar.HOUR_OF_DAY)
            val currentMinute = cal.get(Calendar.MINUTE)

            val isAfterSwitchTime = (currentHour > switchHour) ||
                (currentHour == switchHour && currentMinute >= switchMinute)

            var label = "Сегодня"
            if (isAfterSwitchTime) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                label = "Завтра"
            }

            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                label = "Пн"
            }

            val dayNames = mapOf(
                Calendar.MONDAY to "Пн",
                Calendar.TUESDAY to "Вт",
                Calendar.WEDNESDAY to "Ср",
                Calendar.THURSDAY to "Чт",
                Calendar.FRIDAY to "Пт",
                Calendar.SATURDAY to "Сб"
            )

            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val shortDay = dayNames[dayOfWeek] ?: ""
            return TargetDay(dayOfWeek, if (label == "Пн") "Пн" else "$label ($shortDay)")
        }

        private fun fetchScheduleFromNika(targetClass: String, dayOfWeek: Int): String {
            return try {
                val doc = Jsoup.connect(SCHEDULE_URL)
                    .userAgent("Mozilla/5.0")
                    .timeout(10000)
                    .get()

                val dayMap = mapOf(
                    Calendar.MONDAY to "Понедельник",
                    Calendar.TUESDAY to "Вторник",
                    Calendar.WEDNESDAY to "Среда",
                    Calendar.THURSDAY to "Четверг",
                    Calendar.FRIDAY to "Пятница",
                    Calendar.SATURDAY to "Суббота"
                )
                val targetDayName = dayMap[dayOfWeek] ?: "Понедельник"

                val tables = doc.select("table")
                val lessons = mutableListOf<String>()

                for (table in tables) {
                    val text = table.text()
                    if (text.contains(targetClass, ignoreCase = true) &&
                        text.contains(targetDayName, ignoreCase = true)
                    ) {
                        val rows = table.select("tr")
                        for (row in rows) {
                            val cols = row.select("td")
                            if (cols.size >= 2) {
                                val num = cols[0].text().trim()
                                val subj = cols[1].text().trim()
                                if (num.matches(Regex("\\d+")) && subj.isNotEmpty()) {
                                    lessons.add("$num. $subj")
                                }
                            }
                        }
                        if (lessons.isNotEmpty()) break
                    }
                }

                if (lessons.isNotEmpty()) {
                    lessons.joinToString("\n")
                } else {
                    "Уроки не найдены.\nПроверьте структуру страницы (JS/HTML)."
                }
            } catch (e: Exception) {
                "Ошибка сети:\n${e.localizedMessage}"
            }
        }
    }
}

