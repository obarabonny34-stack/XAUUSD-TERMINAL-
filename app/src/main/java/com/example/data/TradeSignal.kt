package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "trade_signals")
data class TradeSignal(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val timeframe: String = "5m",
    val pair: String = "XAUUSD",
    val signalType: String, // "LONG", "SHORT", "NEUTRAL"
    val confidence: Int, // e.g. 56 to 95
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit1: Double,
    val takeProfit2: Double,
    val confluenceFactors: String, // Comma separated or JSON rules
    val outcome: String = "PENDING", // "WIN_TP1", "WIN_TP2", "LOSS_SL", "PENDING"
    val pnlDollar: Double = 0.0,
    val pnlR: Double = 0.0
)
