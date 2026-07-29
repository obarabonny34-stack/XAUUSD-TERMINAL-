package com.example.engine

import com.example.data.TradeSignal

data class Candle(
    val timestamp: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Long,
    val ema9: Double = close,
    val ema21: Double = close,
    val ema50: Double = close,
    val vwap: Double = close,
    val rsi14: Double = 50.0,
    val atr14: Double = 5.0,
    val signalMarker: TradeSignal? = null
)

data class ConfluenceState(
    val ema9AboveEma21: Boolean = false,
    val priceAboveEma50: Boolean = false,
    val priceAboveVwap: Boolean = false,
    val rsiStatusText: String = "RSI 50 Neutral",
    val isRsiValid: Boolean = true,
    val scorePercentage: Int = 50,
    val signalType: String = "NEUTRAL" // LONG, SHORT, NEUTRAL
)

data class PositionCalculationResult(
    val accountBalance: Double,
    val riskPercentage: Double,
    val stopLossDistanceDollars: Double,
    val riskAmountDollars: Double,
    val lots: Double,
    val ounces: Double,
    val stopDollarRisk: Double,
    val target2RRisk: Double
)

enum class ExchangeProxy(val displayName: String, val latencyMs: Int) {
    COMEX_FUTURES("COMEX Gold Futures", 12),
    OANDA_SPOT("OANDA Spot XAU/USD", 18),
    FXCM("FXCM Gold Proxy", 25),
    BINANCE_PAXG("Binance PAXG/USDT", 5)
}

enum class MarketSession(
    val sessionName: String,
    val hoursUtc: String,
    val characteristics: String,
    val isActive: Boolean,
    val recommendation: String
) {
    SYDNEY("Sydney", "21:00 - 06:00 UTC", "Thin liquidity — avoid scalping", false, "Avoid"),
    TOKYO("Tokyo", "00:00 - 09:00 UTC", "Range-bound, mean reversion", false, "Range Scalp"),
    LONDON("London", "07:00 - 16:00 UTC", "High volatility — breakout scalps", true, "Breakouts"),
    NEW_YORK("New York", "12:00 - 21:00 UTC", "Best gold liquidity, news driven", true, "Optimal")
}
