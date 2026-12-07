package com.scienceed.limitevolume

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

/**
 * Serviço em primeiro plano que mantém o volume de mídia (STREAM_MUSIC)
 * sempre abaixo do limite configurado.
 *  - reage na hora ao evento de mudança de volume do sistema;
 *  - reage quando um fone é conectado/desconectado;
 *  - faz uma verificação de segurança a cada 1,5 s.
 */
class VolumeGuardService : Service() {

    private lateinit var am: AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var callbackRegistered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            enforce()
        }
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            enforce()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            enforce()
        }
    }

    private val poll = object : Runnable {
        override fun run() {
            enforce()
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        startInForeground()

        val filter = IntentFilter(ACTION_VOLUME_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(volumeReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(volumeReceiver, filter)
        }
        receiverRegistered = true

        am.registerAudioDeviceCallback(deviceCallback, handler)
        callbackRegistered = true

        handler.post(poll)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        enforce()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            try { unregisterReceiver(volumeReceiver) } catch (e: Exception) { }
            receiverRegistered = false
        }
        if (callbackRegistered) {
            am.unregisterAudioDeviceCallback(deviceCallback)
            callbackRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun enforce() {
        if (!Prefs.isEnabled(this)) return
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val pct = if (AudioRoute.headphoneConnected(am)) Prefs.headphonePct(this) else Prefs.speakerPct(this)
        val limit = AudioRoute.limitIndex(max, pct)
        val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current > limit) {
            try {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, limit, 0)
            } catch (e: SecurityException) {
                // Pode ocorrer em modos especiais (ex.: Não perturbe); tenta de novo no próximo ciclo.
            }
        }
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Limitador de volume", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_volume)
            .setContentTitle("Limitador de volume ativo")
            .setContentText("Proteção auditiva ligada")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    companion object {
        private const val CHANNEL_ID = "guard"
        private const val NOTIF_ID = 1
        private const val POLL_MS = 1500L
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"

        fun start(c: Context) {
            c.startForegroundService(Intent(c, VolumeGuardService::class.java))
        }

        fun stop(c: Context) {
            c.stopService(Intent(c, VolumeGuardService::class.java))
        }
    }
}
