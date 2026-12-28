package id.tabungku.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class TabungKuWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            perbaruiWidget(context, appWidgetManager, id)
        }
    }
}

fun perbaruiSemuaWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val ids = manager.getAppWidgetIds(ComponentName(context, TabungKuWidgetProvider::class.java))
    for (id in ids) {
        perbaruiWidget(context, manager, id)
    }
}

private fun perbaruiWidget(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int
) {
    val prefs = context.getSharedPreferences("tabungku", Context.MODE_PRIVATE)
    val (riwayat, targets) = muatData(prefs)
    val pengaturan = muatPengaturan(prefs)
    val saldo = hitungSaldo(riwayat)
    val totalTarget = targets.filter { it.diarsipkan == null }.sumOf { it.nominal }
    val progres = if (totalTarget > 0L) ((saldoTargetAktif(riwayat, targets) * 100L) / totalTarget).toInt().coerceIn(0, 100) else 0

    val views = RemoteViews(context.packageName, R.layout.widget_tabungku)
    views.setTextViewText(R.id.widget_saldo, tampilNominal(saldo, pengaturan.sembunyikanSaldo))
    views.setTextViewText(
        R.id.widget_target,
        if (totalTarget > 0L) {
            "$progres% dari ${tampilNominal(totalTarget, pengaturan.sembunyikanSaldo)}"
        } else {
            "Belum ada target"
        }
    )
    views.setProgressBar(R.id.widget_progress, 100, progres, false)

    val bukaAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val bukaAppPi = PendingIntent.getActivity(
        context,
        appWidgetId * 2,
        bukaAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_root, bukaAppPi)

    val nabungIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra("buka_nabung", true)
    }
    val nabungPi = PendingIntent.getActivity(
        context,
        appWidgetId * 2 + 1,
        nabungIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_btn_nabung, nabungPi)

    appWidgetManager.updateAppWidget(appWidgetId, views)
}
