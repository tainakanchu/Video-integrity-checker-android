package dev.tainakanchu.vic.ui.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tainakanchu.vic.R
import dev.tainakanchu.vic.VicApplication
import dev.tainakanchu.vic.data.storage.TimelineThumbnail
import dev.tainakanchu.vic.domain.VerificationResult
import dev.tainakanchu.vic.domain.VerificationStatus
import dev.tainakanchu.vic.ui.SessionViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    viewModel: SessionViewModel,
    uri: String,
    onBack: () -> Unit,
) {
    val results by viewModel.activeResults.collectAsState()
    val result: VerificationResult? = results.firstOrNull { it.uri == uri }
    val context = LocalContext.current
    val thumbnailLoader = remember { (context.applicationContext as VicApplication).container.thumbnailLoader }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(result?.name ?: "詳細") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        if (result == null) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
                Text("結果が見つかりません")
            }
            return@Scaffold
        }

        val canPreview = result.durationMs != null && result.durationMs > 0L &&
            result.status != VerificationStatus.NG &&
            result.status != VerificationStatus.ERROR &&
            result.status != VerificationStatus.SKIP

        val thumbnails by produceState<ThumbnailState>(
            initialValue = if (canPreview) ThumbnailState.Loading else ThumbnailState.Skipped,
            result.uri, result.durationMs, canPreview,
        ) {
            if (!canPreview) {
                value = ThumbnailState.Skipped
                return@produceState
            }
            value = ThumbnailState.Loading
            val frames = runCatching { thumbnailLoader.load(Uri.parse(result.uri), result.durationMs!!) }
                .getOrDefault(emptyList())
            value = if (frames.isEmpty()) ThumbnailState.Empty else ThumbnailState.Loaded(frames)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("status: ${result.status}", style = MaterialTheme.typography.titleMedium)

            if (canPreview) {
                Text(
                    text = stringResource(R.string.detail_thumbnails),
                    style = MaterialTheme.typography.titleSmall,
                )
                ThumbnailStrip(state = thumbnails)
            }

            Row2 {
                OutlinedButton(onClick = { openExternal(context, result) }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Text("  " + stringResource(R.string.detail_open_external))
                }
            }

            HorizontalDivider()
            Text(stringResource(R.string.detail_metadata), style = MaterialTheme.typography.titleSmall)
            MetaRow("uri", result.uri)
            MetaRow("size", "${result.sizeBytes} bytes")
            MetaRow("mimeType", result.mimeType ?: "-")
            MetaRow("durationMs", result.durationMs?.toString() ?: "-")
            MetaRow("lastModifiedMs", result.lastModifiedMs.toString())
            MetaRow("checkedAtMs", result.checkedAtMs.toString())
            MetaRow("checkedLastFrame", result.checkedLastFrame.toString())
            HorizontalDivider()
            Text(stringResource(R.string.detail_error), style = MaterialTheme.typography.titleSmall)
            Text(result.errorMessage ?: "-", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { viewModel.revalidate(result) }) {
                Text(stringResource(R.string.detail_revalidate))
            }
        }
    }
}

@Composable
private fun Row2(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun ThumbnailStrip(state: ThumbnailState) {
    when (state) {
        ThumbnailState.Loading -> {
            Box(
                modifier = Modifier.fillMaxWidth().height(120.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        }
        ThumbnailState.Empty -> {
            Text(stringResource(R.string.detail_no_thumbnails), style = MaterialTheme.typography.bodySmall)
        }
        ThumbnailState.Skipped -> Unit
        is ThumbnailState.Loaded -> {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.frames, key = { it.timeMs }) { frame ->
                    ThumbnailCell(frame)
                }
            }
        }
    }
}

@Composable
private fun ThumbnailCell(frame: TimelineThumbnail) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Image(
            bitmap = frame.bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(width = 160.dp, height = 90.dp).clip(RoundedCornerShape(6.dp)),
        )
        Text(formatTime(frame.timeMs), style = MaterialTheme.typography.labelSmall)
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

private fun openExternal(context: android.content.Context, result: VerificationResult) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(result.uri), result.mimeType ?: "video/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Open with"))
    } catch (_: ActivityNotFoundException) {
        // 無視
    }
}

@Composable
private fun MetaRow(key: String, value: String) {
    Text("$key: $value", style = MaterialTheme.typography.bodySmall)
}

private sealed interface ThumbnailState {
    data object Loading : ThumbnailState
    data object Empty : ThumbnailState
    data object Skipped : ThumbnailState
    data class Loaded(val frames: List<TimelineThumbnail>) : ThumbnailState
}
