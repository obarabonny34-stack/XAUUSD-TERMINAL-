package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TradeSignal
import com.example.engine.Candle
import java.util.Locale

@Composable
fun ScalpingChart(
    candles: List<Candle>,
    selectedSignal: TradeSignal?,
    onSignalClicked: (TradeSignal?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (candles.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(300.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading XAUUSD Candlestick Stream...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val minPrice = remember(candles) { candles.minOf { it.low } - 2.0 }
    val maxPrice = remember(candles) { candles.maxOf { it.high } + 2.0 }
    val priceRange = (maxPrice - minPrice).coerceAtLeast(1.0)

    val lastCandle = candles.last()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Indicator Legenda Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IndicatorLegendItem("EMA 9", Color(0xFFF59E0B))
                    IndicatorLegendItem("EMA 21", Color(0xFF3B82F6))
                    IndicatorLegendItem("EMA 50", Color(0xFF9CA3AF))
                    IndicatorLegendItem("VWAP", Color(0xFFC77DFF))
                }

                if (selectedSignal != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0x33F3B700))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Signal inspect active",
                            fontSize = 10.sp,
                            color = Color(0xFFF3B700)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = Color(0xFFF3B700),
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onSignalClicked(null) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Main Canvas Chart
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0F1216))
                    .border(1.dp, Color(0xFF22272E), RoundedCornerShape(6.dp))
                    .pointerInput(candles) {
                        detectTapGestures { offset ->
                            val candleWidth = size.width / candles.size
                            val tappedIndex = (offset.x / candleWidth).toInt().coerceIn(0, candles.lastIndex)
                            val candle = candles[tappedIndex]
                            if (candle.signalMarker != null) {
                                onSignalClicked(candle.signalMarker)
                            }
                        }
                    }
                    .testTag("scalping_chart_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val candleWidth = w / candles.size
                    val bodyWidth = (candleWidth * 0.65f).coerceAtLeast(3f)

                    // Draw Horizontal Price Grid Lines
                    val gridCount = 5
                    for (i in 0..gridCount) {
                        val y = h * (i.toFloat() / gridCount)
                        val gridPrice = maxPrice - (i.toFloat() / gridCount) * priceRange
                        drawLine(
                            color = Color(0xFF1E242B),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1f
                        )
                    }

                    // EMA 9 Path
                    val ema9Path = Path()
                    // EMA 21 Path
                    val ema21Path = Path()
                    // EMA 50 Path
                    val ema50Path = Path()
                    // VWAP Path
                    val vwapPath = Path()

                    candles.forEachIndexed { i, candle ->
                        val x = (i * candleWidth) + (candleWidth / 2f)

                        fun priceToY(p: Double): Float {
                            val ratio = ((maxPrice - p) / priceRange).toFloat()
                            return ratio * h
                        }

                        val openY = priceToY(candle.open)
                        val closeY = priceToY(candle.close)
                        val highY = priceToY(candle.high)
                        val lowY = priceToY(candle.low)

                        val isBull = candle.close >= candle.open
                        val candleColor = if (isBull) Color(0xFF00E676) else Color(0xFFFF3D00)

                        // Draw Wick
                        drawLine(
                            color = candleColor,
                            start = Offset(x, highY),
                            end = Offset(x, lowY),
                            strokeWidth = 2f
                        )

                        // Draw Candle Body
                        val topY = minOf(openY, closeY)
                        val heightY = Math.abs(openY - closeY).coerceAtLeast(2f)
                        drawRect(
                            color = candleColor,
                            topLeft = Offset(x - bodyWidth / 2f, topY),
                            size = Size(bodyWidth, heightY)
                        )

                        // EMA Points
                        val e9Y = priceToY(candle.ema9)
                        val e21Y = priceToY(candle.ema21)
                        val e50Y = priceToY(candle.ema50)
                        val vwapY = priceToY(candle.vwap)

                        if (i == 0) {
                            ema9Path.moveTo(x, e9Y)
                            ema21Path.moveTo(x, e21Y)
                            ema50Path.moveTo(x, e50Y)
                            vwapPath.moveTo(x, vwapY)
                        } else {
                            ema9Path.lineTo(x, e9Y)
                            ema21Path.lineTo(x, e21Y)
                            ema50Path.lineTo(x, e50Y)
                            vwapPath.lineTo(x, vwapY)
                        }

                        // Draw Signal Markers on Timeline
                        if (candle.signalMarker != null) {
                            val isLong = candle.signalMarker.signalType == "LONG"
                            val markerColor = if (isLong) Color(0xFF00E676) else Color(0xFFFF3D00)
                            val markerY = if (isLong) lowY + 14f else highY - 14f

                            // Draw Triangle Marker
                            val trianglePath = Path().apply {
                                if (isLong) {
                                    moveTo(x, markerY - 8f)
                                    lineTo(x - 7f, markerY + 6f)
                                    lineTo(x + 7f, markerY + 6f)
                                } else {
                                    moveTo(x, markerY + 8f)
                                    lineTo(x - 7f, markerY - 6f)
                                    lineTo(x + 7f, markerY - 6f)
                                }
                                close()
                            }
                            drawPath(trianglePath, markerColor)
                        }
                    }

                    // Draw Indicator Lines
                    drawPath(ema9Path, Color(0xFFF59E0B), style = Stroke(width = 2.5f))
                    drawPath(ema21Path, Color(0xFF3B82F6), style = Stroke(width = 2.5f))
                    drawPath(ema50Path, Color(0xFF9CA3AF), style = Stroke(width = 2.0f))

                    drawPath(
                        vwapPath,
                        Color(0xFFC77DFF),
                        style = Stroke(
                            width = 2.0f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                        )
                    )

                    // Draw Interactive Selected Signal Level Lines (Entry, SL, TP1, TP2)
                    if (selectedSignal != null) {
                        fun priceToY(p: Double): Float {
                            val ratio = ((maxPrice - p) / priceRange).toFloat()
                            return (ratio * h).coerceIn(0f, h)
                        }

                        val entryY = priceToY(selectedSignal.entryPrice)
                        val slY = priceToY(selectedSignal.stopLoss)
                        val tp1Y = priceToY(selectedSignal.takeProfit1)
                        val tp2Y = priceToY(selectedSignal.takeProfit2)

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f), 0f)

                        // Entry Line (Gold)
                        drawLine(
                            color = Color(0xFFF3B700),
                            start = Offset(0f, entryY),
                            end = Offset(w, entryY),
                            strokeWidth = 2.5f,
                            pathEffect = dashEffect
                        )

                        // Stop Loss Line (Red)
                        drawLine(
                            color = Color(0xFFFF3D00),
                            start = Offset(0f, slY),
                            end = Offset(w, slY),
                            strokeWidth = 2.5f,
                            pathEffect = dashEffect
                        )

                        // TP1 Line (Green)
                        drawLine(
                            color = Color(0xFF00E676),
                            start = Offset(0f, tp1Y),
                            end = Offset(w, tp1Y),
                            strokeWidth = 2.0f,
                            pathEffect = dashEffect
                        )

                        // TP2 Line (Emerald Green)
                        drawLine(
                            color = Color(0xFF00E676),
                            start = Offset(0f, tp2Y),
                            end = Offset(w, tp2Y),
                            strokeWidth = 2.5f,
                            pathEffect = dashEffect
                        )
                    }
                }

                // Overlay Right Price Axis Labels
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    val steps = 5
                    for (i in 0..steps) {
                        val p = maxPrice - (i.toDouble() / steps) * priceRange
                        Text(
                            text = "%.2f".format(Locale.US, p),
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF8B949E),
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }

                // Inspection Tooltip overlay if historical signal is selected
                if (selectedSignal != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        color = Color(0xEE161A1F),
                        shape = RoundedCornerShape(6.dp),
                        tonalElevation = 6.dp
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(0.65f)
                            ) {
                                Text(
                                    text = "INSPECT SIGNAL #${selectedSignal.id} (${selectedSignal.signalType})",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selectedSignal.signalType == "LONG") Color(0xFF00E676) else Color(0xFFFF3D00)
                                )
                                Text(
                                    text = "Conf: ${selectedSignal.confidence}%",
                                    fontSize = 10.sp,
                                    color = Color(0xFFF3B700)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("ENTRY: %.2f".format(Locale.US, selectedSignal.entryPrice), fontSize = 10.sp, color = Color(0xFFF3B700), fontFamily = FontFamily.Monospace)
                                Text("SL: %.2f".format(Locale.US, selectedSignal.stopLoss), fontSize = 10.sp, color = Color(0xFFFF3D00), fontFamily = FontFamily.Monospace)
                                Text("TP1: %.2f".format(Locale.US, selectedSignal.takeProfit1), fontSize = 10.sp, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace)
                                Text("TP2: %.2f".format(Locale.US, selectedSignal.takeProfit2), fontSize = 10.sp, color = Color(0xFF00E676), fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Sub-chart Technical Metrics Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricTile(
                    label = "RSI 14",
                    value = "%.1f".format(Locale.US, lastCandle.rsi14),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "ATR 14",
                    value = "$%.2f".format(Locale.US, lastCandle.atr14),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "VWAP",
                    value = "%.2f".format(Locale.US, lastCandle.vwap),
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "DAY RANGE",
                    value = "%d-%d".format(Locale.US, (minPrice - 20).toInt(), (maxPrice + 20).toInt()),
                    modifier = Modifier.weight(1.2f)
                )
            }
        }
    }
}

@Composable
private fun IndicatorLegendItem(name: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp, 3.dp)
                .background(color, RoundedCornerShape(1.dp))
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = name,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, Color(0xFF22272E), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column {
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
