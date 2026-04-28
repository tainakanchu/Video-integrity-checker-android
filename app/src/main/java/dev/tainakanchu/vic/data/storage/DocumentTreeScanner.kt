package dev.tainakanchu.vic.data.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import dev.tainakanchu.vic.domain.AppSettings
import dev.tainakanchu.vic.domain.VideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DocumentTreeScanner(private val context: Context) {

    suspend fun scan(
        treeUri: Uri,
        extensions: Set<String>,
        excludeHiddenFiles: Boolean = true,
    ): List<VideoFile> =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            val normalized = extensions.map { it.lowercase().removePrefix(".") }.toSet()
            buildList {
                walk(root, normalized, excludeHiddenFiles, this)
            }
        }

    private fun walk(
        node: DocumentFile,
        extensions: Set<String>,
        excludeHidden: Boolean,
        sink: MutableList<VideoFile>,
    ) {
        if (!node.canRead()) return
        val name = node.name
        if (excludeHidden && name != null && isHidden(name)) return
        if (node.isDirectory) {
            node.listFiles().forEach { walk(it, extensions, excludeHidden, sink) }
            return
        }
        if (!node.isFile || name == null) return
        val ext = name.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        if (ext.isBlank() || ext !in extensions) return
        sink += VideoFile(
            uri = node.uri.toString(),
            name = name,
            sizeBytes = node.length(),
            lastModifiedMs = node.lastModified(),
            mimeType = node.type,
        )
    }

    private fun isHidden(name: String): Boolean {
        if (name.startsWith("._")) return true
        if (name.startsWith(".")) return true
        return name.lowercase() in AppSettings.EXCLUDED_FILENAMES
    }
}
