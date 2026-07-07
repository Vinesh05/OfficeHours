package com.choithramani.officehours

import android.content.Context
import com.choithramani.officehours.data.WifiDatabase
import com.choithramani.officehours.data.WifiLogEntry
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class WifiDataManager(private val context: Context) {
    private val database = WifiDatabase.getDatabase(context)
    private val dao = database.wifiLogDao()
    private val prefs = context.getSharedPreferences("wifi_monitor_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_TARGET_SSIDS = "target_ssids"
        private const val DEFAULT_SSID = "Wifi Name"
    }

    var targetSsids: Set<String>
        get() = prefs.getStringSet(KEY_TARGET_SSIDS, setOf(DEFAULT_SSID)) ?: setOf(DEFAULT_SSID)
        set(value) {
            prefs.edit().putStringSet(KEY_TARGET_SSIDS, value).apply()
        }

    fun addTargetSsid(ssid: String) {
        val current = targetSsids.toMutableSet()
        current.add(ssid.trim('"'))
        targetSsids = current
    }

    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val timeFormatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun getLogsForSsid(ssid: String): Flow<List<WifiLogEntry>> = dao.getLogsForSsid(ssid)

    fun getUniqueSsids(): Flow<List<String>> = dao.getUniqueSsids()

    suspend fun recordSighting(ssid: String) {
        val normalizedSsid = ssid.trim('"')
        if (!targetSsids.contains(normalizedSsid)) return

        val today = dateFormatter.format(Date())
        val currentTime = System.currentTimeMillis()

        val existingLog = dao.getLogForDateAndSsid(today, normalizedSsid)

        if (existingLog == null) {
            val newLog = WifiLogEntry(
                date = today,
                ssid = normalizedSsid,
                firstTime = currentTime,
                lastTime = currentTime
            )
            dao.insertLog(newLog)
        } else {
            val updatedLog = existingLog.copy(lastTime = currentTime)
            dao.insertLog(updatedLog)
        }
    }

    suspend fun clearHistory(ssid: String) {
        dao.clearLogsForSsid(ssid)
    }

    fun getDurationString(first: Long, last: Long): String {
        if (first == 0L || last == 0L) return "N/A"

        val diffMillis = last - first
        val hours = TimeUnit.MILLISECONDS.toHours(diffMillis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diffMillis) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(diffMillis) % 60

        return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun formatTime(timestamp: Long): String {
        if (timestamp == 0L) return "N/A"
        return timeFormatter.format(Date(timestamp))
    }
}
