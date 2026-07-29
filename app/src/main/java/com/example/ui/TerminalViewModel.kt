package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.TradeSignal
import com.example.data.TradeSignalRepository
import com.example.engine.Candle
import com.example.engine.ConfluenceState
import com.example.engine.ExchangeProxy
import com.example.engine.PositionCalculationResult
import com.example.engine.RealtimeMarketEngine
import com.example.engine.TechnicalAnalysis
import com.example.security.AuthManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class TerminalUiState(
    val currentPrice: Double = 4129.10,
    val priceChange: Double = 61.50,
    val priceChangePercent: Double = 1.51,
    val timeframe: String = "5m",
    val candles: List<Candle> = emptyList(),
    val activeConfluence: ConfluenceState = ConfluenceState(),
    val latestSignal: TradeSignal? = null,
    val selectedHistoricalSignal: TradeSignal? = null,
    val historicalSignals: List<TradeSignal> = emptyList(),
    val accountBalance: Double = 10000.0,
    val riskPercentage: Double = 0.5,
    val stopDistanceDollars: Double = 12.47,
    val positionResult: PositionCalculationResult = PositionCalculationResult(10000.0, 0.5, 12.47, 50.0, 0.04, 4.0, 50.0, 100.0),
    val soundEnabled: Boolean = true,
    val autoRefreshIntervalSeconds: Int = 5,
    val exchangeProxy: ExchangeProxy = ExchangeProxy.COMEX_FUTURES,
    val isDarkMode: Boolean = true,
    val isPinLocked: Boolean = false,
    val isPinEnabled: Boolean = false,
    val visibleCards: Set<String> = setOf("CHART", "SIGNAL_ENGINE", "POSITION_CALCULATOR", "SESSIONS", "PERFORMANCE_STATS"),
    val activeTab: Int = 0 // 0 = Terminal, 1 = Signal Timeline & Logs, 2 = Settings & Security
)

class TerminalViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val repository = TradeSignalRepository(database.tradeSignalDao())
    private val marketEngine = RealtimeMarketEngine(application, repository)
    private val authManager = AuthManager(application)

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val _signalNotificationFlow = MutableSharedFlow<TradeSignal>()
    val signalNotificationFlow: SharedFlow<TradeSignal> = _signalNotificationFlow.asSharedFlow()

    init {
        val initialPinEnabled = authManager.isPinEnabled()
        val initialLocked = initialPinEnabled && !authManager.isAuthenticated()

        _uiState.value = _uiState.value.copy(
            isPinEnabled = initialPinEnabled,
            isPinLocked = initialLocked
        )

        // Observe market engine data
        viewModelScope.launch {
            combine(
                marketEngine.currentPrice,
                marketEngine.priceChange,
                marketEngine.priceChangePercent,
                marketEngine.selectedTimeframe,
                marketEngine.candles,
                marketEngine.activeConfluence,
                marketEngine.latestSignal,
                marketEngine.selectedExchange,
                marketEngine.soundEnabled,
                marketEngine.autoRefreshIntervalSeconds
            ) { values ->
                val price = values[0] as Double
                val change = values[1] as Double
                val changePct = values[2] as Double
                val tf = values[3] as String
                @Suppress("UNCHECKED_CAST")
                val cList = values[4] as List<Candle>
                val confluence = values[5] as ConfluenceState
                val latestSig = values[6] as TradeSignal?
                val exchange = values[7] as ExchangeProxy
                val sound = values[8] as Boolean
                val interval = values[9] as Int

                _uiState.value.copy(
                    currentPrice = price,
                    priceChange = change,
                    priceChangePercent = changePct,
                    timeframe = tf,
                    candles = cList,
                    activeConfluence = confluence,
                    latestSignal = latestSig,
                    exchangeProxy = exchange,
                    soundEnabled = sound,
                    autoRefreshIntervalSeconds = interval
                )
            }.collectLatest { updatedState ->
                _uiState.value = updatedState
            }
        }

        // Observe Room DB historical signals
        viewModelScope.launch {
            repository.allSignals.collectLatest { list ->
                _uiState.value = _uiState.value.copy(historicalSignals = list)
            }
        }

        // Forward live signal notifications
        viewModelScope.launch {
            marketEngine.signalAlertFlow.collectLatest { signal ->
                _signalNotificationFlow.emit(signal)
            }
        }
    }

    fun selectTimeframe(tf: String) {
        marketEngine.setTimeframe(tf)
    }

    fun selectHistoricalSignal(signal: TradeSignal?) {
        _uiState.value = _uiState.value.copy(selectedHistoricalSignal = signal)
    }

    fun updatePositionParams(balance: Double, riskPct: Double, stopDist: Double) {
        val res = TechnicalAnalysis.calculatePositionSize(balance, riskPct, stopDist)
        _uiState.value = _uiState.value.copy(
            accountBalance = balance,
            riskPercentage = riskPct,
            stopDistanceDollars = stopDist,
            positionResult = res
        )
    }

    fun setExchange(exchange: ExchangeProxy) {
        marketEngine.setExchange(exchange)
    }

    fun toggleSound(enabled: Boolean) {
        marketEngine.toggleSound(enabled)
    }

    fun setAutoRefreshInterval(seconds: Int) {
        marketEngine.setAutoRefreshInterval(seconds)
    }

    fun forceRefresh() {
        marketEngine.forceRefresh()
    }

    fun toggleDarkMode(darkMode: Boolean) {
        _uiState.value = _uiState.value.copy(isDarkMode = darkMode)
    }

    fun setActiveTab(tabIndex: Int) {
        _uiState.value = _uiState.value.copy(activeTab = tabIndex)
    }

    fun toggleCardVisibility(cardId: String) {
        val current = _uiState.value.visibleCards.toMutableSet()
        if (current.contains(cardId)) {
            if (current.size > 1) {
                current.remove(cardId)
            }
        } else {
            current.add(cardId)
        }
        _uiState.value = _uiState.value.copy(visibleCards = current)
    }

    fun exportToCsv(context: Context): Uri? {
        val signals = _uiState.value.historicalSignals
        return repository.exportToCsv(context, signals)
    }

    fun updateSignalOutcome(signal: TradeSignal, outcome: String, pnlDollar: Double, pnlR: Double) {
        viewModelScope.launch {
            val updated = signal.copy(
                outcome = outcome,
                pnlDollar = pnlDollar,
                pnlR = pnlR
            )
            repository.updateSignal(updated)
        }
    }

    fun deleteSignal(id: Long) {
        viewModelScope.launch {
            repository.deleteSignal(id)
        }
    }

    fun clearSignalHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    // Security PIN functions
    fun unlockWithPin(pin: String): Boolean {
        val verified = authManager.verifyPin(pin)
        if (verified) {
            _uiState.value = _uiState.value.copy(isPinLocked = false)
        }
        return verified
    }

    fun setPinEnabled(enabled: Boolean) {
        authManager.setPinEnabled(enabled)
        _uiState.value = _uiState.value.copy(isPinEnabled = enabled)
    }

    fun changePin(newPin: String) {
        authManager.setPin(newPin)
    }

    fun lockTerminal() {
        if (authManager.isPinEnabled()) {
            authManager.setAuthenticated(false)
            _uiState.value = _uiState.value.copy(isPinLocked = true)
        }
    }

    override fun onCleared() {
        super.onCleared()
        marketEngine.cleanUp()
    }
}
