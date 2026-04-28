package dev.tainakanchu.vic.ui.verifying

import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tainakanchu.vic.R
import dev.tainakanchu.vic.ui.SessionViewModel
import dev.tainakanchu.vic.ui.VerificationUiState
import dev.tainakanchu.vic.ui.common.findActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyingScreen(viewModel: SessionViewModel, onCancel: () -> Unit) {
    val state by viewModel.ui.collectAsState()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.verifying_title)) }) }) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val s = state) {
                    is VerificationUiState.Scanning -> {
                        Text("ファイルを列挙しています…", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is VerificationUiState.Running -> {
                        val progress = s.progress
                        val ratio = if (progress.total == 0) 0f else progress.completed.toFloat() / progress.total
                        Text(
                            text = stringResource(R.string.verifying_progress, progress.completed, progress.total),
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = progress.currentName ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                    }
                    is VerificationUiState.Failed -> {
                        Text(
                            text = "エラー: ${s.message}",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    else -> Text("準備中…")
                }
                Spacer(Modifier.height(24.dp))
                Button(onClick = onCancel) { Text(stringResource(R.string.verifying_cancel)) }
            }
        }
    }
}
