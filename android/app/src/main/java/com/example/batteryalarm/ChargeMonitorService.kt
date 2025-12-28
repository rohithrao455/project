package com.example.batteryalarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class ChargeMonitorService : Service() {
    private lateinit var prefs: SharedPreferences
    private var alarming = false
    private var ringtone: Ringtone? = null
    private var pct = 0
    private var charging = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            pct = (level * 100) / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            updateNotification()
            maybeAlarm()
        }
    }

    private val updateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            maybeAlarm()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("prefs", Context.MODE_PRIVATE)
        createChannel()
        startForeground(1, buildNotification())
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        registerReceiver(updateReceiver, IntentFilter("com.example.batteryalarm.UPDATE"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra("test", false) == true) {
            playAlarm()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        stopAlarm()
        unregisterReceiver(batteryReceiver)
        unregisterReceiver(updateReceiver)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel("charge_alarm", "Charge Alarm", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Charge threshold monitoring"
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
            val alarmChannel = NotificationChannel("charge_alarm_ring", "Charge Alarm Ring", NotificationManager.IMPORTANCE_HIGH)
            alarmChannel.description = "Alarm when threshold reached"
            alarmChannel.enableVibration(true)
            nm.createNotificationChannel(alarmChannel)
        }
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pi = PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, "charge_alarm")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Battery Alarm")
            .setContentText("Charging: " + if (charging) "Yes" else "No" + " • " + pct + "%")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(1, buildNotification())
    }

    private fun maybeAlarm() {
        val enabled = prefs.getBoolean("enabled", false)
        val threshold = prefs.getInt("threshold", 80)
        if (enabled && charging && pct >= threshold) {
            playAlarm()
        } else {
            stopAlarm()
        }
    }

    private fun playAlarm() {
        if (alarming) return
        alarming = true
        val uri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        ringtone = RingtoneManager.getRingtone(this, uri)
        ringtone?.play()
        val nm = getSystemService(NotificationManager::class.java)
        val n = NotificationCompat.Builder(this, "charge_alarm_ring")
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Charge threshold reached")
            .setContentText(pct.toString() + "%")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .build()
        nm.notify(2, n)
    }

    private fun stopAlarm() {
        if (!alarming) return
        alarming = false
        ringtone?.stop()
        ringtone = null
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
