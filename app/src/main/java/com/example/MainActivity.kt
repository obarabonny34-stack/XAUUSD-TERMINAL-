package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TradeSignal
import com.example.ui.TerminalViewModel
import com.example.ui.components.HistoricalTradeLogScreen
import com.example.ui.components.PinLockScreen
import com.example.ui.components.PositionCalculatorCard
import com.example.ui.components.ScalpingChart
import com.example.ui.components.SessionsVolatilityCard
import com.example.ui.components.SettingsSecurityScreen
import com.example.ui.components.SignalAlertNotificationBanner
import com.example.ui.components.SignalEngineCard
import com.example.ui.components.TerminalHeader
import com.example.ui.theme.XauusdScalperTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private val viewModel: TerminalViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            var activeBannerSignal by remember { mutableStateOf<TradeSignal?>(null) }

            // Listen for signal alert notifications
            LaunchedEffect(Unit) {
                viewModel.signalNotificationFlow.collectLatest { signal ->
                    activeBannerSignal = signal
                }
            }

            XauusdScalperTheme(darkTheme = state.isDarkMode) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (state.isPinLocked) {
                            PinLockScreen(
                                onVerifyPin = { pin -> viewModel.unlockWithPin(pin) }
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Top Actionable Notification Banner
                                SignalAlertNotificationBanner(
                                    signal = activeBannerSignal,
                                    onInspectOnChart = { signal ->
                                        viewModel.selectHistoricalSignal(signal)
                                        viewModel.setActiveTab(0)
                                        activeBannerSignal = null
                                    },
                                    onDismiss = { activeBannerSignal = null }
                                )

                                // Main Content View
                                Box(modifier = Modifier.weight(1f)) {
                                    when (state.activeTab) {
                                        0 -> TerminalMainDashboardView(
                                            state = state,
                                            viewModel = viewModel
                                        )
                                        1 -> HistoricalTradeLogScreen(
                                            signals = state.historicalSignals,
                                            onSelectSignalOnChart = { sig ->
                                                viewModel.selectHistoricalSignal(sig)
                                                viewModel.setActiveTab(0)
                                            },
                                            onUpdateOutcome = { sig, outcome, dollar, r ->
                                                viewModel.updateSignalOutcome(sig, outcome, dollar, r)
                                            },
                                            onDeleteSignal = { id -> viewModel.deleteSignal(id) },
                                            onClearHistory = { viewModel.clearSignalHistory() },
                                            onExportCsv = { ctx ->
                                                val uri = viewModel.exportToCsv(ctx)
                                                if (uri != null) {
                                                    shareCsvFile(ctx, uri)
                                                } else {
                                                    Toast.makeText(ctx, "Failed to export CSV", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        )
                                        2 -> SettingsSecurityScreen(
                                            state = state,
                                            onToggleDarkMode = { vm -> viewModel.toggleDarkMode(vm) },
                                            onToggleSound = { sound -> viewModel.toggleSound(sound) },
                                            onSetAutoRefreshInterval = { sec -> viewModel.setAutoRefreshInterval(sec) },
                                            onSetExchangeProxy = { ex -> viewModel.setExchange(ex) },
                                            onToggleCardVisibility = { cardId -> viewModel.toggleCardVisibility(cardId) },
                                            onTogglePinEnabled = { enabled -> viewModel.setPinEnabled(enabled) },
                                            onChangePin = { pin -> viewModel.changePin(pin) },
                                            onLockNow = { viewModel.lockTerminal() }
                                        )
                                    }
                                }

                                // Bottom Terminal Navigation Bar
                                TerminalBottomNavBar(
                                    activeTab = state.activeTab,
                                    onTabSelected = { tab -> viewModel.setActiveTab(tab) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun shareCsvFile(context: android.content.Context, uri: Uri) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "XAUUSD Scalping Performance Log")
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Export Trade Log CSV"))
        } catch (e: Exception) {
            Toast.makeText(context, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun TerminalMainDashboardView(
    state: com.example.ui.TerminalUiState,
    viewModel: TerminalViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Display
        TerminalHeader(
            price = state.currentPrice,
            priceChange = state.priceChange,
            priceChangePercent = state.priceChangePercent,
            selectedTimeframe = state.timeframe,
            autoRefreshSeconds = state.autoRefreshIntervalSeconds,
            soundEnabled = state.soundEnabled,
            exchangeProxy = state.exchangeProxy,
            onTimeframeSelected = { tf -> viewModel.selectTimeframe(tf) },
            onRefreshClicked = { viewModel.forceRefresh() },
            onToggleSound = { viewModel.toggleSound(!state.soundEnabled) },
            onOpenSettings = { viewModel.setActiveTab(2) },
            onLockTerminal = { viewModel.lockTerminal() }
        )

        // Candlestick Chart (Card ID: "CHART")
        if (state.visibleCards.contains("CHART")) {
            ScalpingChart(
                candles = state.candles,
                selectedSignal = state.selectedHistoricalSignal ?: state.latestSignal,
                onSignalClicked = { sig -> viewModel.selectHistoricalSignal(sig) }
            )
        }

        // Signal Engine Card (Card ID: "SIGNAL_ENGINE")
        if (state.visibleCards.contains("SIGNAL_ENGINE")) {
            SignalEngineCard(
                confluence = state.activeConfluence,
                latestSignal = state.latestSignal
            )
        }

        // Position Size Calculator Card (Card ID: "POSITION_CALCULATOR")
        if (state.visibleCards.contains("POSITION_CALCULATOR")) {
            PositionCalculatorCard(
                positionResult = state.positionResult,
                onParamsChanged = { bal, risk, stop -> viewModel.updatePositionParams(bal, risk, stop) }
            )
        }

        // Sessions & Volatility Card (Card ID: "SESSIONS")
        if (state.visibleCards.contains("SESSIONS")) {
            val atr = state.candles.lastOrNull()?.atr14 ?: 10.39
            SessionsVolatilityCard(atr14 = atr)
        }
    }
}

@Composable
fun TerminalBottomNavBar(
    activeTab: Int,
    onTabSelected: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(
                icon = Icons.Default.ShowChart,
                label = "Terminal",
                isSelected = activeTab == 0,
                onClick = { onTabSelected(0) },
                testTag = "nav_terminal"
            )

            NavItem(
                icon = Icons.Default.History,
                label = "Signal Log",
                isSelected = activeTab == 1,
                onClick = { onTabSelected(1) },
                testTag = "nav_history"
            )

            NavItem(
                icon = Icons.Default.Security,
                label = "Settings",
                isSelected = activeTab == 2,
                onClick = { onTabSelected(2) },
                testTag = "nav_settings"
            )
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val tint = if (isSelected) Color(0xFFF3B700) else MaterialTheme.colorScheme.onSurfaceVariant
    val bg = if (isSelected) Color(0x11F3B700) else Color.Transparent

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = tint
            )
        }
    }
}
