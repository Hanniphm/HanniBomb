package dev.hannibomb.app.ui.record.panes

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import dev.hannibomb.app.data.stats.BenchmarkRecorder
import dev.hannibomb.app.data.stats.BenchmarkSession
import java.io.File

/**
 * Direct CSV Export to Download/hannibomb/ without popping up the share sheet
 */
fun exportSessionCsvDirect(
    context: Context,
    session: BenchmarkSession,
) {
    runCatching {
        val safeName = session.appLabel.replace("[^a-zA-Z0-9]".toRegex(), "_")
        val fileName = "hannibomb_benchmark_${safeName}_${session.startTimeEpoch}.csv"

        BenchmarkRecorder.saveSessionToDownloadHannibomb(context, session)
        Toast.makeText(context, "Saved to Download/hannibomb/$fileName", Toast.LENGTH_LONG).show()
    }.onFailure { e ->
        e.printStackTrace()
        Toast.makeText(context, "Failed to export: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Open Android system share sheet for sharing CSV file to other apps
 */
fun shareSessionCsv(
    context: Context,
    session: BenchmarkSession,
) {
    runCatching {
        val safeName = session.appLabel.replace("[^a-zA-Z0-9]".toRegex(), "_")
        val fileName = "hannibomb_benchmark_${safeName}_${session.startTimeEpoch}.csv"

        val exportFile = File(context.cacheDir, fileName)
        val savedFile = BenchmarkRecorder.saveSessionToDownloadHannibomb(context, session)
        if (!exportFile.exists() && savedFile != null && savedFile.exists()) {
            savedFile.copyTo(exportFile, overwrite = true)
        }

        val uri =
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile,
            )

        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "hannibomb Benchmark Report: ${session.appLabel}")
                putExtra(Intent.EXTRA_TEXT, "hannibomb Benchmark Report for ${session.appLabel}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        val chooser =
            Intent.createChooser(intent, "Share CSV Report with...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        context.startActivity(chooser)
    }.onFailure { e ->
        e.printStackTrace()
        Toast.makeText(context, "Failed to share: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}
