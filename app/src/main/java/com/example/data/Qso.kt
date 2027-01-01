package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "qsos")
data class Qso(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val logProfileId: Int = 0,
    val callsign: String = "",
    val startDate: Long = System.currentTimeMillis(),
    val endDate: Long = System.currentTimeMillis(),
    val band: String = "",
    val mode: String = "",
    val frequency: String = "",
    val rstSent: String = "59",
    val rstReceived: String = "59",
    val dxcc: String = "",
    val country: String = "",
    val operatorName: String = "",
    val comment: String = "",
    val ituZone: String = "",
    val cqZone: String = "",
    val myGridSquare: String = "",
    val gridSquare: String = "",
    val mySig: String = "",
    val mySigInfo: String = "",
    val sig: String = "",
    val sigInfo: String = "",
    val qrzSyncPending: Boolean = false,
    val txPower: String = "",
    val myRig: String = "",
    val myAntenna: String = ""
)
