package com.choithramani.officehours.data

import androidx.room.Entity

@Entity(tableName = "wifi_logs", primaryKeys = ["date", "ssid"])
data class WifiLogEntry(
    val date: String, // format: yyyy-MM-dd
    val ssid: String,
    val firstTime: Long,
    val lastTime: Long
)
