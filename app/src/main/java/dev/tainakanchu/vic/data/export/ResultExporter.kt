package dev.tainakanchu.vic.data.export

import android.content.Context
import android.net.Uri
import dev.tainakanchu.vic.domain.VerificationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString

enum class ExportFormat(val mimeType: String, val extension: String) {
    CSV("text/csv", "csv"),
    JSON("application/json", "json"),
}

class ResultExporter(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun export(targetUri: Uri, format: ExportFormat, results: List<VerificationResult>) {
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(targetUri, "wt")?.use { stream ->
                stream.bufferedWriter().use { writer ->
                    when (format) {
                        ExportFormat.CSV -> writeCsv(writer, results)
                        ExportFormat.JSON -> writer.write(json.encodeToString(results))
                    }
                }
            } ?: error("openOutputStream returned null")
        }
    }

    private fun writeCsv(writer: java.io.Writer, results: List<VerificationResult>) {
        writer.append("name,status,sizeBytes,durationMs,mimeType,lastModifiedMs,checkedAtMs,checkedLastFrame,errorMessage,uri\n")
        results.forEach { r ->
            writer.append(csv(r.name)).append(',')
            writer.append(r.status.name).append(',')
            writer.append(r.sizeBytes.toString()).append(',')
            writer.append(r.durationMs?.toString().orEmpty()).append(',')
            writer.append(csv(r.mimeType.orEmpty())).append(',')
            writer.append(r.lastModifiedMs.toString()).append(',')
            writer.append(r.checkedAtMs.toString()).append(',')
            writer.append(r.checkedLastFrame.toString()).append(',')
            writer.append(csv(r.errorMessage.orEmpty())).append(',')
            writer.append(csv(r.uri)).append('\n')
        }
    }

    private fun csv(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuote) value else "\"${value.replace("\"", "\"\"")}\""
    }
}
