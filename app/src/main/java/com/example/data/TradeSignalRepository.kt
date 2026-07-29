package com.example.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.flow.Flow
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TradeSignalRepository(private val dao: TradeSignalDao) {
    val allSignals: Flow<List<TradeSignal>> = dao.getAllSignals()

    suspend fun insertSignal(signal: TradeSignal): Long {
        return dao.insertSignal(signal)
    }

    suspend fun updateSignal(signal: TradeSignal) {
        dao.updateSignal(signal)
    }

    suspend fun deleteSignal(id: Long) {
        dao.deleteSignal(id)
    }

    suspend fun clearHistory() {
        dao.deleteAllSignals()
    }

    fun exportToCsv(context: Context, signals: List<TradeSignal>): Uri? {
        try {
            val exportDir = File(context.cacheDir, "exports")
            if (!exportDir.exists()) {
                exportDir.mkdirs()
            }
            val fileName = "xauusd_scalp_log_${System.currentTimeMillis()}.csv"
            val file = File(exportDir, fileName)
            val writer = FileWriter(file)

            // Write CSV Header
            writer.append("ID,Timestamp,Timeframe,Pair,Type,Confidence,Entry,StopLoss,TP1,TP2,Outcome,PnL_USD,PnL_R,Confluence\n")

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            for (signal in signals) {
                val dateStr = dateFormat.format(Date(signal.timestamp))
                val sanitizedConfluence = signal.confluenceFactors.replace(",", ";")
                writer.append("${signal.id},")
                writer.append("$dateStr,")
                writer.append("${signal.timeframe},")
                writer.append("${signal.pair},")
                writer.append("${signal.signalType},")
                writer.append("${signal.confidence}%,")
                writer.append("%.2f,".format(Locale.US, signal.entryPrice))
                writer.append("%.2f,".format(Locale.US, signal.stopLoss))
                writer.append("%.2f,".format(Locale.US, signal.takeProfit1))
                writer.append("%.2f,".format(Locale.US, signal.takeProfit2))
                writer.append("${signal.outcome},")
                writer.append("%.2f,".format(Locale.US, signal.pnlDollar))
                writer.append("%.2f,".format(Locale.US, signal.pnlR))
                writer.append("\"$sanitizedConfluence\"\n")
            }

            writer.flush()
            writer.close()

            return FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }
}
