package io.github.aedev.flow.karaoke

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import io.github.aedev.flow.MainActivity

/** Starts Flow Karaoke Display after boot when the kiosk preference is enabled. */
class KaraokeBootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent?,
    ) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return
        if (!prefs(context).getBoolean(PREF_BOOT_KARAOKE, false)) return
        val launch =
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(MainActivity.EXTRA_KARAOKE_MODE, true)
            }
        context.startActivity(launch)
    }

    companion object {
        const val PREF_BOOT_KARAOKE = "karaoke_boot_start"
        private const val PREFS = "flow_karaoke_prefs"

        fun prefs(context: Context): SharedPreferences =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        fun setBootEnabled(
            context: Context,
            enabled: Boolean,
        ) {
            prefs(context).edit().putBoolean(PREF_BOOT_KARAOKE, enabled).apply()
        }

        fun isBootEnabled(context: Context): Boolean = prefs(context).getBoolean(PREF_BOOT_KARAOKE, false)
    }
}
