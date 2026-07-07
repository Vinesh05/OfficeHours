package com.choithramani.officehours

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WifiScanningService : Service() {

    private lateinit var wifiManager: WifiManager
    private lateinit var wifiDataManager: WifiDataManager
    private val serviceScope = CoroutineScope(Dispatchers.IO)
    
    private val handler = Handler(Looper.getMainLooper())
    private val scanRunnable = object : Runnable {
        override fun run() {
            try {
                wifiManager.startScan()
            } catch (e: SecurityException) {
                // Permissions might have been revoked
            }
            handler.postDelayed(this, 30000) // Scan every 30 second
        }
    }

    private val wifiScanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val success = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
            if (success) {
                try {
                    val results = wifiManager.scanResults
                    serviceScope.launch {
                        for (result in results) {
                            wifiDataManager.recordSighting(result.SSID)
                        }
                    }
                } catch (e: SecurityException) {
                    // Permissions missing
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiDataManager = WifiDataManager(this)
        
        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        registerReceiver(wifiScanReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createNotificationChannel()
        val targetCount = wifiDataManager.targetSsids.size
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Wi-Fi Monitoring Active")
            .setContentText("Monitoring $targetCount networks every 30 seconds")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()

        startForeground(1, notification)

        // Start periodic scanning
        handler.post(scanRunnable)

        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(scanRunnable)
        unregisterReceiver(wifiScanReceiver)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        val serviceChannel = NotificationChannel(
            CHANNEL_ID,
            "Wi-Fi Scanning Service Channel",
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(serviceChannel)
    }

    companion object {
        const val CHANNEL_ID = "WifiScanningChannel"
    }
}
