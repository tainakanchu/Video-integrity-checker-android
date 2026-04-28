package dev.tainakanchu.vic.data.storage

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import dev.tainakanchu.vic.domain.VideoFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class DocumentTreeScanner(private val context: Context) {

    suspend fun scan(treeUri: Uri, extensions: Set<String>): List<VideoFile> =
        withContext(Dispatchers.IO) {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            val normalized = extensions.map { it.lowercase().removePrefix(".") }.toSet()
            buildList {
                walk(root, normalized, this)
            }
        }

    private fun walk(node: DocumentFile, extensions: Set<String>, sink: MutableList<VideoFile>) {
        if (!node.canRead()) return
        if (node.isDirectory) {
            node.listFiles().forEach { walk(it, extensions, sink) }
            return
        }
        if (!node.isFile) return
        val name = node.name ?: return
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
}
