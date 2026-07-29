package com.example.engine

import android.content.Context
import com.example.data.TradeSignal
import com.example.data.TradeSignalRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Random
import kotlin.math.abs

class RealtimeMarketEngine(
    private val context: Context,
    private val repository: TradeSignalRepository
) {
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private val audioNotifier = AudioNotifier(context)
    private val random = Random()

    // Current active market state
    private val _currentPrice = MutableStateFlow(4129.10)
    val currentPrice: StateFlow<Double> = _currentPrice.asStateFlow()

    private val _priceChange = MutableStateFlow(61.50)
    val priceChange: StateFlow<Double> = _priceChange.asStateFlow()

    private val _priceChangePercent = MutableStateFlow(1.51)
    val priceChangePercent: StateFlow<Double> = _priceChangePercent.asStateFlow()

    private val _selectedTimeframe = MutableStateFlow("5m")
    val selectedTimeframe: StateFlow<String> = _selectedTimeframe.asStateFlow()

    private val _candles = MutableStateFlow<List<Candle>>(emptyList())
    val candles: StateFlow<List<Candle>> = _candles.asStateFlow()

    private val _activeConfluence = MutableStateFlow(ConfluenceState())
    val activeConfluence: StateFlow<ConfluenceState> = _activeConfluence.asStateFlow()

    private val _latestSignal = MutableStateFlow<TradeSignal?>(null)
    val latestSignal: StateFlow<TradeSignal?> = _latestSignal.asStateFlow()

    // Signal Notification Alert Flow for Top Banner Toast
    private val _signalAlertFlow = MutableSharedFlow<TradeSignal>()
    val signalAlertFlow: SharedFlow<TradeSignal> = _signalAlertFlow.asSharedFlow()

    private val _selectedExchange = MutableStateFlow(ExchangeProxy.COMEX_FUTURES)
    val selectedExchange: StateFlow<ExchangeProxy> = _selectedExchange.asStateFlow()

    private val _soundEnabled = MutableStateFlow(true)
    val soundEnabled: StateFlow<Boolean> = _soundEnabled.asStateFlow()

    private val _autoRefreshIntervalSeconds = MutableStateFlow(5)
    val autoRefreshIntervalSeconds: StateFlow<Int> = _autoRefreshIntervalSeconds.asStateFlow()

    private var tickJob: Job? = null
    private var signalScanJob: Job? = null
    private var lastSignalTime = 0L

    init {
        generateHistoricalCandles(_selectedTimeframe.value)
        startMarketStream()
    }

    fun setTimeframe(timeframe: String) {
        _selectedTimeframe.value = timeframe
        generateHistoricalCandles(timeframe)
    }

    fun setExchange(exchange: ExchangeProxy) {
        _selectedExchange.value = exchange
    }

    fun toggleSound(enabled: Boolean) {
        _soundEnabled.value = enabled
    }

    fun setAutoRefreshInterval(seconds: Int) {
        _autoRefreshIntervalSeconds.value = seconds
        restartSignalScanJob()
    }

    fun forceRefresh() {
        simulateNewTick(isBigMove = true)
        evaluateCurrentMarket(forceNewSignal = true)
    }

    private fun generateHistoricalCandles(timeframe: String) {
        val count = 50
        val basePrice = 4100.00
        val now = System.currentTimeMillis()
        val intervalMs = when (timeframe) {
            "1m" -> 60_000L
            "5m" -> 300_000L
            "15m" -> 900_000L
            "1h" -> 3600_000L
            else -> 300_000L
        }

        val rawList = mutableListOf<Candle>()
        var price = basePrice

        for (i in count downTo 1) {
            val t = now - (i * intervalMs)
            val delta = (random.nextDouble() - 0.47) * 4.5
            val open = price
            price += delta
            val high = maxOf(open, price) + (random.nextDouble() * 2.2)
            val low = minOf(open, price) - (random.nextDouble() * 2.2)
            val close = price
            val volume = (1200 + random.nextInt(3500)).toLong()

            rawList.add(
                Candle(
                    timestamp = t,
                    open = open,
                    high = high,
                    low = low,
                    close = close,
                    volume = volume
                )
            )
        }

        val computed = TechnicalAnalysis.calculateIndicators(rawList)
        _candles.value = computed
        val last = computed.last()
        _currentPrice.value = last.close

        // Attach initial sample signals on historical timeline for user interaction!
        val signalsOnChart = computed.toMutableList()
        val sampleSignal1 = TradeSignal(
            id = 1,
            timestamp = now - (15 * intervalMs),
            timeframe = timeframe,
            pair = "XAUUSD",
            signalType = "LONG",
            confidence = 85,
            entryPrice = computed[35].close,
            stopLoss = computed[35].close - 12.47,
            takeProfit1 = computed[35].close + 12.47,
            takeProfit2 = computed[35].close + 24.94,
            confluenceFactors = "EMA9>EMA21, Price>EMA50, Price>VWAP, RSI 58 Bullish",
            outcome = "WIN_TP2",
            pnlDollar = 100.0,
            pnlR = 2.0
        )
        signalsOnChart[35] = signalsOnChart[35].copy(signalMarker = sampleSignal1)
        _candles.value = signalsOnChart

        evaluateCurrentMarket(forceNewSignal = false)
    }

    private fun startMarketStream() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                // Sub-second tick latency (every 400ms)
                delay(400)
                simulateNewTick(isBigMove = false)
            }
        }

        restartSignalScanJob()
    }

    private fun restartSignalScanJob() {
        signalScanJob?.cancel()
        signalScanJob = scope.launch {
            while (true) {
                val delaySeconds = _autoRefreshIntervalSeconds.value
                delay(delaySeconds * 1000L)
                evaluateCurrentMarket(forceNewSignal = false)
            }
        }
    }

    private fun simulateNewTick(isBigMove: Boolean) {
        val currentList = _candles.value
        if (currentList.isEmpty()) return

        val lastIndex = currentList.lastIndex
        val lastCandle = currentList[lastIndex]

        val step = if (isBigMove) (random.nextDouble() - 0.4) * 2.8 else (random.nextDouble() - 0.48) * 0.85
        val newClose = (lastCandle.close + step).coerceIn(3800.0, 4800.0)
        val newHigh = maxOf(lastCandle.high, newClose)
        val newLow = minOf(lastCandle.low, newClose)

        val updatedCandle = lastCandle.copy(
            close = newClose,
            high = newHigh,
            low = newLow,
            volume = lastCandle.volume + (10 + random.nextInt(50))
        )

        val newList = currentList.toMutableList()
        newList[lastIndex] = updatedCandle

        val recomputed = TechnicalAnalysis.calculateIndicators(newList)
        _candles.value = recomputed
        _currentPrice.value = newClose

        val netChange = newClose - 4067.60
        val netChangePct = (netChange / 4067.60) * 100.0
        _priceChange.value = netChange
        _priceChangePercent.value = netChangePct

        _activeConfluence.value = TechnicalAnalysis.evaluateConfluence(recomputed.last())
    }

    private fun evaluateCurrentMarket(forceNewSignal: Boolean) {
        val list = _candles.value
        if (list.isEmpty()) return
        val lastCandle = list.last()
        val confluence = TechnicalAnalysis.evaluateConfluence(lastCandle)

        val now = System.currentTimeMillis()
        val cooldownOk = (now - lastSignalTime) > 15_000L // 15 seconds cooldown

        if ((forceNewSignal || (confluence.signalType != "NEUTRAL" && confluence.scorePercentage >= 70)) && cooldownOk) {
            lastSignalTime = now

            val atr = lastCandle.atr14
            val stopDist = atr * 1.2
            val type = if (confluence.signalType == "NEUTRAL") "LONG" else confluence.signalType

            val entry = lastCandle.close
            val sl = if (type == "LONG") entry - stopDist else entry + stopDist
            val tp1 = if (type == "LONG") entry + stopDist else entry - stopDist
            val tp2 = if (type == "LONG") entry + (stopDist * 2.0) else entry - (stopDist * 2.0)

            val factors = buildString {
                if (confluence.ema9AboveEma21) append("EMA9 above EMA21, ") else append("EMA9 below EMA21, ")
                if (confluence.priceAboveEma50) append("Price above EMA50, ") else append("Price below EMA50, ")
                if (confluence.priceAboveVwap) append("Price above VWAP, ") else append("Price below VWAP, ")
                append(confluence.rsiStatusText)
            }

            val newSignal = TradeSignal(
                timestamp = now,
                timeframe = _selectedTimeframe.value,
                pair = "XAUUSD",
                signalType = type,
                confidence = confluence.scorePercentage,
                entryPrice = entry,
                stopLoss = sl,
                takeProfit1 = tp1,
                takeProfit2 = tp2,
                confluenceFactors = factors,
                outcome = "PENDING"
            )

            _latestSignal.value = newSignal

            // Save to room db
            scope.launch {
                val insertedId = repository.insertSignal(newSignal)
                val signalWithId = newSignal.copy(id = insertedId)

                // Attach marker to latest candle
                val updatedCandles = _candles.value.toMutableList()
                if (updatedCandles.isNotEmpty()) {
                    updatedCandles[updatedCandles.lastIndex] = updatedCandles.last().copy(signalMarker = signalWithId)
                    _candles.value = updatedCandles
                }

                // Sound & Vibration alert
                if (_soundEnabled.value) {
                    audioNotifier.playSignalSound(type == "LONG")
                }

                // Emit notification alert flow
                _signalAlertFlow.emit(signalWithId)
            }
        } else if (_latestSignal.value == null) {
            // Default active signal for terminal view matching screenshot
            val defaultSig = TradeSignal(
                id = 99,
                timestamp = now,
                timeframe = "5m",
                pair = "XAUUSD",
                signalType = "LONG",
                confidence = 56,
                entryPrice = 4129.10,
                stopLoss = 4116.63,
                takeProfit1 = 4141.57,
                takeProfit2 = 4154.03,
                confluenceFactors = "EMA9 above EMA21, Price above EMA50 trend filter, Price above VWAP, RSI 48 bearish zone",
                outcome = "PENDING"
            )
            _latestSignal.value = defaultSig
        }
    }

    fun cleanUp() {
        tickJob?.cancel()
        signalScanJob?.cancel()
        audioNotifier.release()
    }
}
