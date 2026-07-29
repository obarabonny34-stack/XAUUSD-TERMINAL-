package com.example.engine

import kotlin.math.abs
import kotlin.math.max

object TechnicalAnalysis {

    fun calculateIndicators(rawCandles: List<Candle>): List<Candle> {
        if (rawCandles.isEmpty()) return emptyList()

        val candles = rawCandles.toMutableList()
        var ema9 = candles.first().close
        var ema21 = candles.first().close
        var ema50 = candles.first().close

        val k9 = 2.0 / (9.0 + 1.0)
        val k21 = 2.0 / (21.0 + 1.0)
        val k50 = 2.0 / (50.0 + 1.0)

        var cumulativeTPV = 0.0
        var cumulativeVol = 0L

        // For RSI
        val periodRsi = 14
        val gains = DoubleArray(candles.size)
        val losses = DoubleArray(candles.size)

        for (i in 1 until candles.size) {
            val change = candles[i].close - candles[i - 1].close
            if (change > 0) {
                gains[i] = change
                losses[i] = 0.0
            } else {
                gains[i] = 0.0
                losses[i] = abs(change)
            }
        }

        val result = mutableListOf<Candle>()

        for (i in candles.indices) {
            val candle = candles[i]

            // EMA calculations
            ema9 = (candle.close * k9) + (ema9 * (1.0 - k9))
            ema21 = (candle.close * k21) + (ema21 * (1.0 - k21))
            ema50 = (candle.close * k50) + (ema50 * (1.0 - k50))

            // VWAP calculation
            val typicalPrice = (candle.high + candle.low + candle.close) / 3.0
            cumulativeTPV += typicalPrice * candle.volume
            cumulativeVol += candle.volume
            val vwap = if (cumulativeVol > 0) cumulativeTPV / cumulativeVol else candle.close

            // RSI calculation
            var rsi = 50.0
            if (i >= periodRsi) {
                var avgGain = 0.0
                var avgLoss = 0.0
                for (j in (i - periodRsi + 1)..i) {
                    avgGain += gains[j]
                    avgLoss += losses[j]
                }
                avgGain /= periodRsi
                avgLoss /= periodRsi

                if (avgLoss == 0.0) {
                    rsi = 100.0
                } else {
                    val rs = avgGain / avgLoss
                    rsi = 100.0 - (100.0 / (1.0 + rs))
                }
            } else {
                rsi = 50.0 + ((candle.close - candle.open) * 2.5)
                rsi = rsi.coerceIn(20.0, 80.0)
            }

            // ATR calculation (period 14)
            var atr = 10.39
            if (i > 0) {
                val prevClose = candles[i - 1].close
                val tr = max(
                    candle.high - candle.low,
                    max(abs(candle.high - prevClose), abs(candle.low - prevClose))
                )
                atr = (atr * 13 + tr) / 14.0
            }

            result.add(
                candle.copy(
                    ema9 = ema9,
                    ema21 = ema21,
                    ema50 = ema50,
                    vwap = vwap,
                    rsi14 = rsi,
                    atr14 = max(1.5, atr)
                )
            )
        }

        return result
    }

    fun evaluateConfluence(lastCandle: Candle): ConfluenceState {
        val ema9AboveEma21 = lastCandle.ema9 >= lastCandle.ema21
        val priceAboveEma50 = lastCandle.close >= lastCandle.ema50
        val priceAboveVwap = lastCandle.close >= lastCandle.vwap

        var checksPassed = 0
        if (ema9AboveEma21) checksPassed++
        if (priceAboveEma50) checksPassed++
        if (priceAboveVwap) checksPassed++

        val rsi = lastCandle.rsi14
        val isRsiValid = rsi in 35.0..75.0
        if (isRsiValid) checksPassed++

        val rsiText = when {
            rsi > 70 -> "RSI %.1f Overbought zone".format(rsi)
            rsi < 30 -> "RSI %.1f Oversold zone".format(rsi)
            rsi >= 50 -> "RSI %.1f Bullish momentum".format(rsi)
            else -> "RSI %.1f Bearish zone".format(rsi)
        }

        val confidence = when (checksPassed) {
            4 -> 88 + ((rsi % 5).toInt())
            3 -> 72 + ((rsi % 5).toInt())
            2 -> 56
            else -> 35
        }.coerceIn(20, 98)

        val signalType = when {
            checksPassed >= 3 && ema9AboveEma21 && priceAboveEma50 -> "LONG"
            checksPassed >= 3 && !ema9AboveEma21 && !priceAboveEma50 -> "SHORT"
            else -> "NEUTRAL"
        }

        return ConfluenceState(
            ema9AboveEma21 = ema9AboveEma21,
            priceAboveEma50 = priceAboveEma50,
            priceAboveVwap = priceAboveVwap,
            rsiStatusText = rsiText,
            isRsiValid = isRsiValid,
            scorePercentage = confidence,
            signalType = signalType
        )
    }

    fun calculatePositionSize(
        accountBalance: Double,
        riskPercentage: Double,
        stopDistanceDollars: Double
    ): PositionCalculationResult {
        val riskAmount = (accountBalance * (riskPercentage / 100.0)).coerceAtLeast(0.0)
        val stopDist = stopDistanceDollars.coerceAtLeast(0.10)

        // Standard Gold Lot = 100 oz ($100 risk per $1 price move per lot)
        val lotsRaw = riskAmount / (stopDist * 100.0)
        val lotsFormatted = (lotsRaw * 100).toInt() / 100.0
        val ounces = lotsFormatted * 100.0

        val stopDollarRisk = riskAmount
        val target2RRisk = riskAmount * 2.0

        return PositionCalculationResult(
            accountBalance = accountBalance,
            riskPercentage = riskPercentage,
            stopLossDistanceDollars = stopDist,
            riskAmountDollars = riskAmount,
            lots = max(0.01, lotsFormatted),
            ounces = ounces,
            stopDollarRisk = stopDollarRisk,
            target2RRisk = target2RRisk
        )
    }
}
