package dev.tainakanchu.vic.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.tainakanchu.vic.R
import dev.tainakanchu.vic.domain.AppSettings
import dev.tainakanchu.vic.ui.SessionViewModel

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SessionViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsState()
    var newExt by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.settings_extensions), style = MaterialTheme.typography.titleMedium)
            ExtensionsRow(settings = settings, viewModel = viewModel)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newExt,
                    onValueChange = { newExt = it.lowercase().trim() },
                    label = { Text("追加する拡張子 (例: avi)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(0.7f),
                )
                TextButton(onClick = {
                    val ext = newExt.removePrefix(".")
                    if (ext.isNotBlank()) {
                        viewModel.updateSettings { it.copy(extensions = it.extensions + ext) }
                        newExt = ""
                    }
                }) { Text("追加") }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_check_last_frame),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.checkLastFrame,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(checkLastFrame = v) } },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_skip_already_checked),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.skipAlreadyChecked,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(skipAlreadyChecked = v) } },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_exclude_hidden_files),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.excludeHiddenFiles,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(excludeHiddenFiles = v) } },
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ExtensionsRow(settings: AppSettings, viewModel: SessionViewModel) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        settings.extensions.sorted().forEach { ext ->
            FilterChip(
                selected = true,
                onClick = {
                    viewModel.updateSettings { it.copy(extensions = it.extensions - ext) }
                },
                label = { Text(".$ext") },
            )
        }
    }
}
