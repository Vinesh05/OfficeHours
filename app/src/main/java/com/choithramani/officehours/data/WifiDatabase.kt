package com.choithramani.officehours.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface WifiLogDao {
    @Query("SELECT * FROM wifi_logs WHERE ssid = :ssid ORDER BY date DESC")
    fun getLogsForSsid(ssid: String): Flow<List<WifiLogEntry>>

    @Query("SELECT * FROM wifi_logs WHERE date = :date AND ssid = :ssid LIMIT 1")
    suspend fun getLogForDateAndSsid(date: String, ssid: String): WifiLogEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: WifiLogEntry)

    @Query("DELETE FROM wifi_logs WHERE ssid = :ssid")
    suspend fun clearLogsForSsid(ssid: String)

    @Query("SELECT DISTINCT ssid FROM wifi_logs ORDER BY ssid ASC")
    fun getUniqueSsids(): Flow<List<String>>
}

@Database(entities = [WifiLogEntry::class], version = 2)
abstract class WifiDatabase : RoomDatabase() {
    abstract fun wifiLogDao(): WifiLogDao

    companion object {
        @Volatile
        private var INSTANCE: WifiDatabase? = null

        fun getDatabase(context: Context): WifiDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    WifiDatabase::class.java,
                    "wifi_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
