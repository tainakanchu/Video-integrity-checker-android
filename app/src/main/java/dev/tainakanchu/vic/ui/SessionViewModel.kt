package dev.tainakanchu.vic.ui

import android.app.Application
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.tainakanchu.vic.VicApplication
import dev.tainakanchu.vic.data.SessionRepository
import dev.tainakanchu.vic.data.db.SessionEntity
import dev.tainakanchu.vic.data.export.ExportFormat
import dev.tainakanchu.vic.domain.AppSettings
import dev.tainakanchu.vic.domain.SequenceGapDetector
import dev.tainakanchu.vic.domain.SequenceGroup
import dev.tainakanchu.vic.domain.SettingsRepository
import dev.tainakanchu.vic.domain.VerificationProgress
import dev.tainakanchu.vic.domain.VerificationResult
import dev.tainakanchu.vic.domain.VideoFile
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface VerificationUiState {
    data object Idle : VerificationUiState
    data object Scanning : VerificationUiState
    data class Running(val progress: VerificationProgress) : VerificationUiState
    data class Finished(val sessionId: Long) : VerificationUiState
    data class Failed(val message: String) : VerificationUiState
}

class SessionViewModel(
    application: Application,
    private val sessionRepository: SessionRepository,
    private val settingsRepository: SettingsRepository,
    private val verifier: dev.tainakanchu.vic.domain.Verifier,
    private val scanner: dev.tainakanchu.vic.data.storage.DocumentTreeScanner,
    private val exporter: dev.tainakanchu.vic.data.export.ResultExporter,
) : AndroidViewModel(application) {

    private val app: Application get() = getApplication()

    private val _ui = MutableStateFlow<VerificationUiState>(VerificationUiState.Idle)
    val ui: StateFlow<VerificationUiState> = _ui.asStateFlow()

    val sessions: StateFlow<List<SessionEntity>> = sessionRepository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val settings: StateFlow<AppSettings> = settingsRepository.state

    private val _activeSessionId = MutableStateFlow<Long?>(null)
    val activeSessionId: StateFlow<Long?> = _activeSessionId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeResults: StateFlow<List<VerificationResult>> = _activeSessionId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else sessionRepository.observeResults(id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val sequenceGaps: StateFlow<List<SequenceGroup>> = activeResults
        .map { results -> SequenceGapDetector.detect(results.map { it.name }) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var verifyJob: Job? = null

    fun setActiveSession(id: Long?) {
        _activeSessionId.value = id
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch { sessionRepository.deleteSession(id) }
    }

    fun startVerification(treeUri: Uri) {
        verifyJob?.cancel()
        _ui.value = VerificationUiState.Scanning
        verifyJob = viewModelScope.launch {
            try {
                val current = settings.value
                val rootDoc = DocumentFile.fromTreeUri(app, treeUri)
                val rootName = rootDoc?.name
                val files = scanner.scan(treeUri, current.extensions, current.excludeHiddenFiles)
                if (files.isEmpty()) {
                    _ui.value = VerificationUiState.Failed("対象拡張子のファイルが見つかりませんでした")
                    return@launch
                }
                val sessionId = sessionRepository.startSession(treeUri.toString(), rootName, files.size)
                _activeSessionId.value = sessionId
                runVerification(sessionId, files, current)
            } catch (t: Throwable) {
                _ui.value = VerificationUiState.Failed(t.message ?: t::class.java.simpleName)
            }
        }
    }

    private suspend fun runVerification(sessionId: Long, files: List<VideoFile>, settings: AppSettings) {
        var completed = 0
        _ui.value = VerificationUiState.Running(VerificationProgress(files.size, 0, files.firstOrNull()?.name))
        for (file in files) {
            val ext = file.name.substringAfterLast('.', "").lowercase()
            val result = if (ext.isBlank() || ext !in settings.extensions) {
                VerificationResult(
                    uri = file.uri,
                    name = file.name,
                    sizeBytes = file.sizeBytes,
                    lastModifiedMs = file.lastModifiedMs,
                    durationMs = null,
                    mimeType = file.mimeType,
                    status = dev.tainakanchu.vic.domain.VerificationStatus.SKIP,
                    errorMessage = "extension not in target list",
                    checkedLastFrame = false,
                    checkedAtMs = System.currentTimeMillis(),
                )
            } else if (settings.skipAlreadyChecked) {
                val existing = sessionRepository.findExisting(sessionId, file.uri, file.sizeBytes, file.lastModifiedMs)
                existing ?: verifier.verify(file, settings.checkLastFrame)
            } else {
                verifier.verify(file, settings.checkLastFrame)
            }
            sessionRepository.saveResult(sessionId, result)
            completed += 1
            _ui.value = VerificationUiState.Running(
                VerificationProgress(files.size, completed, files.getOrNull(completed)?.name),
            )
        }
        sessionRepository.finishSession(sessionId)
        _ui.value = VerificationUiState.Finished(sessionId)
    }

    fun cancelVerification() {
        verifyJob?.cancel()
        viewModelScope.coroutineContext.cancelChildren()
        _ui.value = VerificationUiState.Idle
    }

    fun resetUiState() {
        if (_ui.value !is VerificationUiState.Running) {
            _ui.value = VerificationUiState.Idle
        }
    }

    fun revalidate(result: VerificationResult) {
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch {
            val refreshed = verifier.verify(
                VideoFile(result.uri, result.name, result.sizeBytes, result.lastModifiedMs, result.mimeType),
                settings.value.checkLastFrame,
            )
            sessionRepository.saveResult(sessionId, refreshed)
            sessionRepository.finishSession(sessionId)
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsRepository.update(transform)
    }

    fun export(targetUri: Uri, format: ExportFormat) {
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch {
            val results = sessionRepository.listResults(sessionId)
            exporter.export(targetUri, format, results)
        }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val container = (application as VicApplication).container
                    return SessionViewModel(
                        application = application,
                        sessionRepository = container.sessionRepository,
                        settingsRepository = container.settingsRepository,
                        verifier = container.verifier,
                        scanner = container.scanner,
                        exporter = container.resultExporter,
                    ) as T
                }
            }
    }
}
