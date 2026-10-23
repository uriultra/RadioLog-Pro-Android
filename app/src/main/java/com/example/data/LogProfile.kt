package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "log_profiles")
data class LogProfile(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val logName: String = "",
    val callsign: String = "",
    val name: String = "",
    val gridSquare: String = "",
    val qrzApiKey: String = "",
    val qrzSyncCallsign: String = ""
)
