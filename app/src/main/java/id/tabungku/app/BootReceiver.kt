package id.tabungku.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Menjadwalkan ulang pengingat nabung otomatis setelah perangkat di-restart.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = context.getSharedPreferences("tabungku", Context.MODE_PRIVATE)
            val pengaturan = muatPengaturan(prefs)
            if (pengaturan.pengingatAktif) {
                jadwalkanPengingat(context, pengaturan)
            }
            perbaruiSemuaWidget(context)
        }
    }
}
