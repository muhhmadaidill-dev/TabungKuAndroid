package id.tabungku.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.util.Calendar

private const val CHANNEL_PENGINGAT = "tabungku_pengingat"
private const val REQUEST_PENGINGAT = 2001
private const val NOTIF_PENGINGAT_ID = 2001

class PengingatReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences("tabungku", Context.MODE_PRIVATE)
        val pengaturan = muatPengaturan(prefs)
        if (!pengaturan.pengingatAktif) return

        // Jadwalkan ulang untuk hari berikutnya
        jadwalkanPengingat(context, pengaturan)

        // Cek apakah hari ini termasuk hari pengingat yang dipilih
        val hariIni = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
        if (pengaturan.pengingatHari.isNotEmpty() && hariIni !in pengaturan.pengingatHari) return

        // Cek opsi pintar: ingatkan hanya jika hari ini belum nabung
        if (pengaturan.pengingatHanyaJikaBelumNabung) {
            val (riwayat, _) = muatDataDariDb(context, prefs)
            if (sudahNabungHariIni(riwayat)) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val izin = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (izin != PackageManager.PERMISSION_GRANTED) return
        }

        pastikanChannelNotifikasi(context)

        val bukaIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("buka_nabung", true)
        }
        val pi = PendingIntent.getActivity(
            context,
            REQUEST_PENGINGAT,
            bukaIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_PENGINGAT)
            .setSmallIcon(R.drawable.ic_fg)
            .setContentTitle("Waktunya Nabung! 💰")
            .setContentText("Yuk sisihkan ${rupiah(pengaturan.pengingatNominal)} hari ini di TabungKu.")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_PENGINGAT_ID, notif)
        }
    }
}

private fun pastikanChannelNotifikasi(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            CHANNEL_PENGINGAT,
            "Pengingat Nabung",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Pengingat harian untuk menabung di TabungKu"
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(channel)
    }
}

fun jadwalkanPengingat(context: Context, pengaturan: PengaturanApp) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, PengingatReceiver::class.java)
    val pi = PendingIntent.getBroadcast(
        context,
        REQUEST_PENGINGAT,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    if (!pengaturan.pengingatAktif) {
        alarm.cancel(pi)
        return
    }

    val jadwal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, pengaturan.pengingatJam.coerceIn(0, 23))
        set(Calendar.MINUTE, pengaturan.pengingatMenit.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
            add(Calendar.DAY_OF_YEAR, 1)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, jadwal.timeInMillis, pi)
    } else {
        alarm.set(AlarmManager.RTC_WAKEUP, jadwal.timeInMillis, pi)
    }
}
