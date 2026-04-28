package dev.tainakanchu.vic.ui.results

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.tainakanchu.vic.R
import dev.tainakanchu.vic.data.export.ExportFormat
import dev.tainakanchu.vic.domain.SequenceGroup
import dev.tainakanchu.vic.domain.VerificationResult
import dev.tainakanchu.vic.domain.VerificationStatus
import dev.tainakanchu.vic.ui.SessionViewModel

private enum class ResultTab(val label: String) {
    ALL("全件"), OK("OK"), WARN("WARN"), NG("NG"), OTHER("その他");
}

private enum class ResultSort(val label: String) {
    NAME("名前順"), MODIFIED("更新日時順"), SIZE("サイズ順");
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(
    viewModel: SessionViewModel,
    onSelectResult: (VerificationResult) -> Unit,
    onBack: () -> Unit,
) {
    val results by viewModel.activeResults.collectAsState()
    val gaps by viewModel.sequenceGaps.collectAsState()
    var tab by remember { mutableStateOf(ResultTab.ALL) }
    var sort by remember { mutableStateOf(ResultSort.NAME) }
    var menuOpen by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType),
    ) { uri: Uri? -> if (uri != null) viewModel.export(uri, ExportFormat.CSV) }
    val jsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ExportFormat.JSON.mimeType),
    ) { uri: Uri? -> if (uri != null) viewModel.export(uri, ExportFormat.JSON) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.results_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.results_export_csv)) },
                            onClick = {
                                menuOpen = false
                                csvLauncher.launch("vic_results.csv")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.results_export_json)) },
                            onClick = {
                                menuOpen = false
                                jsonLauncher.launch("vic_results.json")
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.results_sort_name)) },
                            onClick = { menuOpen = false; sort = ResultSort.NAME },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.results_sort_modified)) },
                            onClick = { menuOpen = false; sort = ResultSort.MODIFIED },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.results_sort_size)) },
                            onClick = { menuOpen = false; sort = ResultSort.SIZE },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab.ordinal) {
                ResultTab.entries.forEach { entry ->
                    Tab(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        text = { Text(entry.label) },
                    )
                }
            }

            val filtered = remember(results, tab, sort) {
                results
                    .filter {
                        when (tab) {
                            ResultTab.ALL -> true
                            ResultTab.OK -> it.status == VerificationStatus.OK
                            ResultTab.WARN -> it.status == VerificationStatus.WARN
                            ResultTab.NG -> it.status == VerificationStatus.NG
                            ResultTab.OTHER -> it.status == VerificationStatus.SKIP || it.status == VerificationStatus.ERROR
                        }
                    }
                    .let { list ->
                        when (sort) {
                            ResultSort.NAME -> list.sortedBy { it.name.lowercase() }
                            ResultSort.MODIFIED -> list.sortedByDescending { it.lastModifiedMs }
                            ResultSort.SIZE -> list.sortedByDescending { it.sizeBytes }
                        }
                    }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (gaps.isNotEmpty()) {
                    item(key = "sequence-gaps") {
                        SequenceGapsCard(gaps)
                    }
                }
                items(filtered, key = { it.uri + it.lastModifiedMs }) { result ->
                    ResultRow(result, onClick = { onSelectResult(result) })
                }
            }
        }
    }
}

@Composable
private fun ResultRow(result: VerificationResult, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            StatusBadge(result.status)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(result.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(
                    text = "%.1f MB · %s".format(result.sizeBytes / 1_000_000.0, result.mimeType ?: "-"),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (result.durationMs != null) {
                    Text(
                        text = "duration ≈ ${result.durationMs / 1000}s",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun SequenceGapsCard(groups: List<SequenceGroup>) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.results_sequence_gaps_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            groups.forEach { group ->
                val start = group.formatNumber(group.rangeStart)
                val end = group.formatNumber(group.rangeEnd)
                val ext = if (group.extension.isBlank()) "" else ".${group.extension}"
                Text(
                    text = stringResource(
                        R.string.results_sequence_gap_summary,
                        group.prefix,
                        start,
                        end,
                        group.missing.size,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                val preview = group.missing.take(20)
                    .joinToString(", ") { "${group.prefix}${group.formatNumber(it)}$ext" }
                val suffix = if (group.missing.size > preview.count { it == ',' } + 1) " …" else ""
                Text(
                    text = preview + suffix,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(status: VerificationStatus) {
    val (label, color) = when (status) {
        VerificationStatus.OK -> "OK" to Color(0xFF1B7F4A)
        VerificationStatus.WARN -> "WARN" to Color(0xFFB8860B)
        VerificationStatus.NG -> "NG" to Color(0xFFB3261E)
        VerificationStatus.SKIP -> "SKIP" to Color(0xFF6B7280)
        VerificationStatus.ERROR -> "ERR" to Color(0xFF7E1F1A)
    }
    AssistChip(
        onClick = {},
        enabled = false,
        label = {
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = color,
            disabledLabelColor = Color.White,
        ),
    )
}
