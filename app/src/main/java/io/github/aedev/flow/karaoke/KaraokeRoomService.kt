package io.github.aedev.flow.karaoke

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.aedev.flow.R

/** Foreground service keeping the LAN RoomServer alive in karaoke mode. */
class KaraokeRoomService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        if (intent?.action == ACTION_STOP) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        ensureChannel(this)
        val notification =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.karaoke_notification_title))
                .setContentText(getString(R.string.karaoke_notification_text))
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
        startForegroundCompat(notification)
        return START_STICKY
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "flow_karaoke_room"
        private const val NOTIF_ID = 8765
        private const val ACTION_STOP = "io.github.aedev.flowkaraoke.karaoke.STOP"

        fun start(context: Context) {
            val intent = Intent(context, KaraokeRoomService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent =
                Intent(context, KaraokeRoomService::class.java).apply {
                    action = ACTION_STOP
                }
            context.startService(intent)
            context.stopService(Intent(context, KaraokeRoomService::class.java))
        }

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(NotificationManager::class.java) ?: return
                val channel =
                    NotificationChannel(
                        CHANNEL_ID,
                        context.getString(R.string.karaoke_notification_title),
                        NotificationManager.IMPORTANCE_LOW,
                    )
                mgr.createNotificationChannel(channel)
            }
        }
    }
}
