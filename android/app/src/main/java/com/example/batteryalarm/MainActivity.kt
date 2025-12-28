package com.example.batteryalarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.BatteryManager
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.example.batteryalarm.databinding.ActivityMainBinding

class MainActivity : ComponentActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SharedPreferences
    private var receiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 0)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val pct = (level * 100) / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            binding.percent.text = "$pct%"
            binding.charging.text = if (charging) "Charging" else "Not Charging"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        prefs = getSharedPreferences("prefs", Context.MODE_PRIVATE)
        requestNotificationPermission()
        val threshold = prefs.getInt("threshold", 80)
        val enabled = prefs.getBoolean("enabled", false)
        binding.threshold.setProgress(threshold, true)
        binding.thresholdValue.text = "$threshold%"
        binding.enable.isChecked = enabled
        binding.threshold.addOnChangeListener { _, value, _ ->
            val v = value.toInt()
            binding.thresholdValue.text = "$v%"
            prefs.edit().putInt("threshold", v).apply()
            sendUpdate()
        }
        binding.enable.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("enabled", isChecked).apply()
            if (isChecked) {
                ContextCompat.startForegroundService(this, Intent(this, ChargeMonitorService::class.java))
            } else {
                stopService(Intent(this, ChargeMonitorService::class.java))
            }
            sendUpdate()
        }
        binding.test.setOnClickListener {
            ContextCompat.startForegroundService(this, Intent(this, ChargeMonitorService::class.java).putExtra("test", true))
        }
        register()
        ContextCompat.startForegroundService(this, Intent(this, ChargeMonitorService::class.java))
    }

    private fun register() {
        if (receiverRegistered) return
        registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        receiverRegistered = true
    }

    override fun onDestroy() {
        super.onDestroy()
        if (receiverRegistered) {
            unregisterReceiver(batteryReceiver)
            receiverRegistered = false
        }
    }

    private fun sendUpdate() {
        sendBroadcast(Intent("com.example.batteryalarm.UPDATE"))
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            val granted = ActivityCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }
}
