package com.example.bells

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import java.util.Calendar

class BellsWidget : AppWidgetProvider() {

    // Начало и конец пар в минутах с полуночи
    private val pairs = listOf(
        510 to 600, 610 to 700, 710 to 800, 840 to 930,
        940 to 1030, 1040 to 1130, 1140 to 1230
    )

    private fun hm(m: Int) = "%02d:%02d".format(m / 60, m % 60)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val c = Calendar.getInstance()
        val nowSec = c.get(Calendar.HOUR_OF_DAY) * 3600 +
                c.get(Calendar.MINUTE) * 60 + c.get(Calendar.SECOND)
        val ms = c.get(Calendar.MILLISECOND)

        var cur = -1
        var next = -1
        for (i in pairs.indices) {
            val (s, e) = pairs[i]
            if (nowSec >= s * 60 && nowSec < e * 60) { cur = i; break }
            if (nowSec < s * 60) { next = i; break }
        }

        val rv = RemoteViews(context.packageName, R.layout.widget)
        var targetSec = 24 * 3600 + 60 // по умолчанию: следующая полночь

        when {
            cur >= 0 -> {
                val (s, e) = pairs[cur]
                targetSec = e * 60
                rv.setTextViewText(R.id.state, "ИДЁТ ПАРА")
                rv.setTextViewText(R.id.title, "${cur + 1} пара")
                rv.setTextViewText(R.id.end, "${hm(s)} – ${hm(e)}")
            }
            next >= 0 -> {
                val (s, e) = pairs[next]
                targetSec = s * 60
                rv.setTextViewText(R.id.state, if (next == 0) "ПАРЫ ЕЩЁ НЕ НАЧАЛИСЬ" else "ПЕРЕМЕНА")
                rv.setTextViewText(R.id.title, "Дальше ${next + 1} пара")
                rv.setTextViewText(R.id.end, "${hm(s)} – ${hm(e)}")
            }
            else -> {
                rv.setTextViewText(R.id.state, "ПАРЫ ЗАКОНЧИЛИСЬ")
                rv.setTextViewText(R.id.title, "На сегодня всё")
                rv.setTextViewText(R.id.end, "")
            }
        }

        if (cur >= 0 || next >= 0) {
            val remainMs = (targetSec - nowSec) * 1000L - ms
            val base = SystemClock.elapsedRealtime() + remainMs
            rv.setViewVisibility(R.id.left, View.VISIBLE)
            rv.setChronometerCountDown(R.id.left, true)
            rv.setChronometer(R.id.left, base, "Осталось %s", true)
        } else {
            rv.setViewVisibility(R.id.left, View.GONE)
        }

        for (id in ids) manager.updateAppWidget(id, rv)

        // Будим виджет в момент смены состояния
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val i = Intent(context, BellsWidget::class.java)
            .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        val pi = PendingIntent.getBroadcast(
            context, 0, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val at = System.currentTimeMillis() + (targetSec - nowSec) * 1000L - ms + 1000L
        am.setAndAllowWhileIdle(AlarmManager.RTC, at, pi)
    }
}
