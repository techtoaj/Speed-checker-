package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "speed_tests")
data class SpeedTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val packetLossPercent: Double,
    val connectionType: String,
    val networkName: String,
    val signalDbm: Int?,
    val frequencyMhz: Int?,
    val linkSpeedMbps: Int?,
    val serverLabel: String,
    val ipAddress: String,
)
