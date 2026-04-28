package dev.tainakanchu.vic.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tainakanchu.vic.R
import dev.tainakanchu.vic.domain.VerificationResult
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("status: ${result.status}", style = MaterialTheme.typography.titleMedium)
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
private fun MetaRow(key: String, value: String) {
    Text("$key: $value", style = MaterialTheme.typography.bodySmall)
}
