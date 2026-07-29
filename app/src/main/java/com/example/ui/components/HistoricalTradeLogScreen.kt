package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TradeSignal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoricalTradeLogScreen(
    signals: List<TradeSignal>,
    onSelectSignalOnChart: (TradeSignal) -> Unit,
    onUpdateOutcome: (TradeSignal, String, Double, Double) -> Unit,
    onDeleteSignal: (Long) -> Unit,
    onClearHistory: () -> Unit,
    onExportCsv: (Context) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var filterType by remember { mutableStateOf("ALL") }

    val filteredSignals = remember(signals, filterType) {
        when (filterType) {
            "LONG" -> signals.filter { it.signalType == "LONG" }
            "SHORT" -> signals.filter { it.signalType == "SHORT" }
            "WINS" -> signals.filter { it.outcome.startsWith("WIN") }
            "LOSSES" -> signals.filter { it.outcome.startsWith("LOSS") }
            else -> signals
        }
    }

    // Performance Calculations
    val completedCount = signals.count { it.outcome != "PENDING" }
    val winsCount = signals.count { it.outcome.startsWith("WIN") }
    val winRatePct = if (completedCount > 0) (winsCount.toDouble() / completedCount) * 100.0 else 0.0
    val totalPnlDollars = signals.sumOf { it.pnlDollar }
    val totalPnlR = signals.sumOf { it.pnlR }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(12.dp)
    ) {
        // Performance Analytics Summary Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "HISTORICAL PERFORMANCE LOG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = Color(0xFFF3B700)
                    )

                    Button(
                        onClick = { onExportCsv(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF3B700)),
                        shape = RoundedCornerShape(4.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .testTag("export_csv_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Export CSV",
                            tint = Color.Black,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Export CSV",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("WIN RATE", "%.1f%%".format(Locale.US, winRatePct), Color(0xFF00E676), Modifier.weight(1f))
                    StatTile("TOTAL TRADES", "${signals.size}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    StatTile("TOTAL PNL ($)", "%s$%.2f".format(Locale.US, if (totalPnlDollars >= 0) "+" else "", totalPnlDollars), if (totalPnlDollars >= 0) Color(0xFF00E676) else Color(0xFFFF3D00), Modifier.weight(1f))
                    StatTile("TOTAL R", "%s%.2fR".format(Locale.US, if (totalPnlR >= 0) "+" else "", totalPnlR), Color(0xFFF3B700), Modifier.weight(1f))
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter chips and Clear history
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL", "LONG", "SHORT", "WINS", "LOSSES").forEach { f ->
                    val isSelected = filterType == f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) Color(0xFFF3B700) else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { filterType = f }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = f,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            IconButton(
                onClick = onClearHistory,
                modifier = Modifier.size(32.dp).testTag("clear_history_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteSweep,
                    contentDescription = "Clear History",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Signal Timeline List
        if (filteredSignals.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No historical trade signals logged yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredSignals, key = { it.id }) { sig ->
                    SignalLogItem(
                        signal = sig,
                        onInspectOnChart = { onSelectSignalOnChart(sig) },
                        onUpdateOutcome = { outcome, dollar, r -> onUpdateOutcome(sig, outcome, dollar, r) },
                        onDelete = { onDeleteSignal(sig.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    valColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF0F1216))
            .border(1.dp, Color(0xFF22272E), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column {
            Text(label, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = valColor)
        }
    }
}

@Composable
private fun SignalLogItem(
    signal: TradeSignal,
    onInspectOnChart: () -> Unit,
    onUpdateOutcome: (String, Double, Double) -> Unit,
    onDelete: () -> Unit
) {
    val isLong = signal.signalType == "LONG"
    val typeColor = if (isLong) Color(0xFF00E676) else Color(0xFFFF3D00)
    val dateFormat = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val dateStr = dateFormat.format(Date(signal.timestamp))

    val outcomeColor = when {
        signal.outcome.startsWith("WIN") -> Color(0xFF00E676)
        signal.outcome.startsWith("LOSS") -> Color(0xFFFF3D00)
        else -> Color(0xFFF3B700)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(6.dp),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(typeColor.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = signal.signalType,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = typeColor
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "XAUUSD ${signal.timeframe} · Conf ${signal.confidence}%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = dateStr,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Entry: %.2f".format(Locale.US, signal.entryPrice), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("SL: %.2f".format(Locale.US, signal.stopLoss), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFFF3D00))
                Text("TP1: %.2f".format(Locale.US, signal.takeProfit1), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF00E676))
                Text("TP2: %.2f".format(Locale.US, signal.takeProfit2), fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color(0xFF00E676))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Outcome & Interactive controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Outcome: ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "${signal.outcome} (%s$%.2f)".format(Locale.US, if (signal.pnlDollar >= 0) "+" else "", signal.pnlDollar),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = outcomeColor
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF22272E))
                            .clickable { onInspectOnChart() }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ShowChart, contentDescription = "View", tint = Color(0xFFF3B700), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("View Levels", fontSize = 10.sp, color = Color(0xFFF3B700))
                        }
                    }

                    // Quick simulator buttons if PENDING
                    if (signal.outcome == "PENDING") {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x3300E676))
                                .clickable { onUpdateOutcome("WIN_TP2", 100.0, 2.0) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text("Mark Win (+2R)", fontSize = 10.sp, color = Color(0xFF00E676))
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0x33FF3D00))
                                .clickable { onUpdateOutcome("LOSS_SL", -50.0, -1.0) }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text("Mark Loss (-1R)", fontSize = 10.sp, color = Color(0xFFFF3D00))
                        }
                    }
                }
            }
        }
    }
}
