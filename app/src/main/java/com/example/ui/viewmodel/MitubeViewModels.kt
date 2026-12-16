package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.OriginalityScannerService
import com.example.data.MitubeRepository
import com.example.media.VideoStudioProcessor
import com.example.model.ChannelProfile
import com.example.model.ColorFilterPreset
import com.example.model.CopyrightCertificate
import com.example.model.LicenseType
import com.example.model.OriginalityReport
import com.example.model.ProjectStatus
import com.example.model.PublishedVideo
import com.example.model.StudioProject
import com.example.model.UiState
import com.example.model.VideoCategory
import com.example.model.VideoComment
import com.example.model.VideoVisibility
import com.example.model.WatermarkMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MS = 5000L

private fun unwrapFirestoreError(error: Throwable, fallbackMessage: String): String {
    val firestoreError = generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val rootError = firestoreError ?: error
    return rootError.message ?: fallbackMessage
}

// --- FEED VIEWMODEL ---

class FeedViewModel(
    private val repository: MitubeRepository,
    private val currentUserId: String,
    val isVerifiedAdmin: Boolean = false
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<VideoCategory?>(null)
    val selectedCategory: StateFlow<VideoCategory?> = _selectedCategory.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val rawFeed: StateFlow<UiState<List<PublishedVideo>>> = repository.observePublicFeed()
        .map<List<PublishedVideo>, UiState<List<PublishedVideo>>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudo cargar el feed de mitube.")
            Log.w("FeedVM", "Feed stream error: $msg", error)
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val filteredFeedState: StateFlow<UiState<List<PublishedVideo>>> =
        combine(rawFeed, _searchQuery, _selectedCategory) { state, query, category ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val filtered = state.data.filter { video ->
                        val matchesCat = category == null || video.category == category.name
                        val matchesQuery = q.isBlank() ||
                            video.title.lowercase().contains(q) ||
                            video.creatorName.lowercase().contains(q) ||
                            video.creatorHandle.lowercase().contains(q) ||
                            video.sha256Seal.lowercase().contains(q)
                        matchesCat && matchesQuery
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: VideoCategory?) {
        _selectedCategory.value = category
    }

    fun ensureChannel(displayName: String, handle: String, isVerifiedAdmin: Boolean) {
        viewModelScope.launch {
            repository.ensureChannelExists(currentUserId, displayName, handle, isVerifiedAdmin)
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deletePublishedVideo(videoId)
                .onSuccess { _actionMessage.value = "Video eliminado de mitube." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "No se pudo eliminar el video." }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}

// --- STUDIO VIEWMODEL ---

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Int) : ExportUiState
    data class Completed(val exportedUri: String) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

sealed interface ScanUiState {
    data object Idle : ScanUiState
    data object Scanning : ScanUiState
    data class Success(val report: OriginalityReport) : ScanUiState
    data class Error(val message: String) : ScanUiState
}

sealed interface PublishUiState {
    data object Idle : PublishUiState
    data object Publishing : PublishUiState
    data class Published(val video: PublishedVideo) : PublishUiState
    data class Error(val message: String) : PublishUiState
}

class StudioViewModel(
    private val repository: MitubeRepository,
    private val scannerService: OriginalityScannerService,
    private val currentUserId: String
) : ViewModel() {

    val channelState: StateFlow<UiState<ChannelProfile?>> = repository.observeChannel(currentUserId)
        .map<ChannelProfile?, UiState<ChannelProfile?>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudo cargar tu canal.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val projectsState: StateFlow<UiState<List<StudioProject>>> = repository.observeStudioProjects(currentUserId)
        .map<List<StudioProject>, UiState<List<StudioProject>>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudieron cargar tus borradores.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _draft = MutableStateFlow(StudioProject(userId = currentUserId))
    val draft: StateFlow<StudioProject> = _draft.asStateFlow()

    private val _thumbnail = MutableStateFlow<Bitmap?>(null)
    val thumbnail: StateFlow<Bitmap?> = _thumbnail.asStateFlow()

    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _publishState = MutableStateFlow<PublishUiState>(PublishUiState.Idle)
    val publishState: StateFlow<PublishUiState> = _publishState.asStateFlow()

    private val _visibility = MutableStateFlow(VideoVisibility.PUBLIC)
    val visibility: StateFlow<VideoVisibility> = _visibility.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun syncDefaultWatermarkFromChannel(channel: ChannelProfile?) {
        if (channel != null && _draft.value.watermarkText == "@creador") {
            _draft.value = _draft.value.copy(
                watermarkText = channel.handle.ifBlank { "@creador" },
                licenseType = channel.defaultLicense
            )
        }
    }

    fun onVideoSelected(context: Context, uriString: String) {
        viewModelScope.launch {
            val probe = VideoStudioProcessor.probeVideo(context, uriString)
            val safeDuration = probe.durationMs.coerceAtLeast(1000L)
            _thumbnail.value = probe.thumbnail
            _draft.value = _draft.value.copy(
                sourceUri = uriString,
                exportedUri = "",
                durationMs = safeDuration,
                trimStartMs = 0L,
                trimEndMs = safeDuration,
                projectStatus = ProjectStatus.DRAFT.name
            )
            _exportState.value = ExportUiState.Idle
            _scanState.value = ScanUiState.Idle
            _publishState.value = PublishUiState.Idle
        }
    }

    fun loadProject(context: Context, project: StudioProject) {
        _draft.value = project
        _exportState.value = if (project.exportedUri.isNotBlank()) {
            ExportUiState.Completed(project.exportedUri)
        } else ExportUiState.Idle
        _scanState.value = ScanUiState.Idle
        _publishState.value = PublishUiState.Idle
        if (project.sourceUri.isNotBlank()) {
            viewModelScope.launch {
                val probe = VideoStudioProcessor.probeVideo(context, project.sourceUri)
                _thumbnail.value = probe.thumbnail
            }
        }
    }

    fun resetNewProject(channel: ChannelProfile?) {
        _draft.value = StudioProject(
            userId = currentUserId,
            watermarkText = channel?.handle?.ifBlank { "@creador" } ?: "@creador",
            licenseType = channel?.defaultLicense ?: LicenseType.MITUBE_ORIGINAL.name
        )
        _thumbnail.value = null
        _exportState.value = ExportUiState.Idle
        _scanState.value = ScanUiState.Idle
        _publishState.value = PublishUiState.Idle
    }

    fun updateTitle(value: String) {
        _draft.value = _draft.value.copy(title = value.take(100))
    }

    fun updateDescription(value: String) {
        _draft.value = _draft.value.copy(description = value.take(500))
    }

    fun updateCategory(category: VideoCategory) {
        _draft.value = _draft.value.copy(category = category.name)
    }

    fun updateTrimRange(startMs: Long, endMs: Long) {
        val max = _draft.value.durationMs.coerceAtLeast(1000L)
        val cleanStart = startMs.coerceIn(0L, (endMs - 500L).coerceAtLeast(0L))
        val cleanEnd = endMs.coerceIn((cleanStart + 500L).coerceAtMost(max), max)
        _draft.value = _draft.value.copy(trimStartMs = cleanStart, trimEndMs = cleanEnd)
    }

    fun updateColorFilter(preset: ColorFilterPreset) {
        _draft.value = _draft.value.copy(colorFilter = preset.name)
    }

    fun updateAudioMuted(muted: Boolean) {
        _draft.value = _draft.value.copy(audioMuted = muted)
    }

    fun updateWatermarkText(text: String) {
        _draft.value = _draft.value.copy(watermarkText = text.take(50))
    }

    fun updateWatermarkMode(mode: WatermarkMode) {
        _draft.value = _draft.value.copy(watermarkMode = mode.name)
    }

    fun updateWatermarkOpacity(opacity: Float) {
        _draft.value = _draft.value.copy(watermarkOpacity = opacity.coerceIn(0.15f, 1.0f).toDouble())
    }

    fun updateLicenseType(license: LicenseType) {
        _draft.value = _draft.value.copy(licenseType = license.name)
    }

    fun updateAudioSourceNote(note: String) {
        _draft.value = _draft.value.copy(audioSourceNote = note.take(200))
    }

    fun updateVisibility(visibility: VideoVisibility) {
        _visibility.value = visibility
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun saveDraft() {
        viewModelScope.launch {
            val result = repository.saveStudioProject(currentUserId, _draft.value)
            result.onSuccess { docId ->
                _draft.value = _draft.value.copy(id = docId)
                _statusBanner.value = "Proyecto guardado en tu estudio en la nube."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "No se pudo guardar el proyecto."
            }
        }
    }

    fun deleteDraft(projectId: String) {
        viewModelScope.launch {
            repository.deleteStudioProject(currentUserId, projectId).onSuccess {
                if (_draft.value.id == projectId) {
                    resetNewProject((channelState.value as? UiState.Success)?.data)
                }
                _statusBanner.value = "Borrador eliminado."
            }
        }
    }

    fun exportVideoWithWatermark(context: Context) {
        val current = _draft.value
        if (current.sourceUri.isBlank()) {
            _exportState.value = ExportUiState.Error("Primero importa o graba un video.")
            return
        }
        viewModelScope.launch {
            _exportState.value = ExportUiState.Exporting(5)
            try {
                val exportedUri = VideoStudioProcessor.exportEditedVideo(
                    context = context,
                    sourceUriString = current.sourceUri,
                    trimStartMs = current.trimStartMs,
                    trimEndMs = current.trimEndMs,
                    colorFilter = ColorFilterPreset.fromRaw(current.colorFilter),
                    audioMuted = current.audioMuted,
                    watermarkText = current.watermarkText,
                    watermarkMode = WatermarkMode.fromRaw(current.watermarkMode),
                    watermarkOpacity = current.watermarkOpacity.toFloat(),
                    onProgress = { progress ->
                        _exportState.value = ExportUiState.Exporting(progress)
                    }
                )
                val updated = _draft.value.copy(
                    exportedUri = exportedUri,
                    projectStatus = ProjectStatus.EXPORTED.name
                )
                _draft.value = updated
                _exportState.value = ExportUiState.Completed(exportedUri)
                repository.saveStudioProject(currentUserId, updated).onSuccess { docId ->
                    _draft.value = _draft.value.copy(id = docId)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("StudioVM", "Media3 Transformer export failed", e)
                _exportState.value = ExportUiState.Error(
                    e.localizedMessage ?: "No se pudo exportar el video."
                )
            }
        }
    }

    fun runOriginalityScan(context: Context) {
        val current = _draft.value
        val activeUri = current.exportedUri.ifBlank { current.sourceUri }
        if (activeUri.isBlank()) {
            _scanState.value = ScanUiState.Error("Importa o graba un video antes de ejecutar el escáner.")
            return
        }
        if (current.title.trim().length < 2) {
            _scanState.value = ScanUiState.Error("Escribe un título de al menos 2 caracteres para el análisis.")
            return
        }

        viewModelScope.launch {
            _scanState.value = ScanUiState.Scanning
            try {
                val report = scannerService.analyzeBeforePublish(
                    context = context,
                    videoUriString = activeUri,
                    title = current.title,
                    description = current.description,
                    category = VideoCategory.fromRaw(current.category).label,
                    audioSourceNote = current.audioSourceNote,
                    watermarkText = current.watermarkText,
                    licenseLabel = LicenseType.fromRaw(current.licenseType).title
                )
                _scanState.value = ScanUiState.Success(report)
            } catch (e: TimeoutCancellationException) {
                Log.e("StudioVM", "Originality scan timed out", e)
                _scanState.value = ScanUiState.Error("El escáner tardó demasiado. Intenta de nuevo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("StudioVM", "Originality scan failed", e)
                _scanState.value = ScanUiState.Error(
                    e.localizedMessage ?: "Error al ejecutar el escáner de originalidad."
                )
            }
        }
    }

    fun sealAndPublish(context: Context) {
        val current = _draft.value
        val playbackUri = current.exportedUri.ifBlank { current.sourceUri }
        if (playbackUri.isBlank()) {
            _publishState.value = PublishUiState.Error("Selecciona o exporta un video primero.")
            return
        }
        val scanReport = (_scanState.value as? ScanUiState.Success)?.report
        if (scanReport == null) {
            _publishState.value = PublishUiState.Error("Ejecuta el Escáner de Originalidad IA antes de publicar.")
            return
        }
        val channel = (channelState.value as? UiState.Success)?.data
            ?: ChannelProfile(
                userId = currentUserId,
                displayName = "Creador mitube",
                handle = current.watermarkText.ifBlank { "@creador" }
            )

        viewModelScope.launch {
            _publishState.value = PublishUiState.Publishing
            try {
                val sha256 = VideoStudioProcessor.computeSha256Seal(
                    context = context,
                    uriString = playbackUri,
                    creatorUid = currentUserId,
                    title = current.title,
                    licenseName = current.licenseType
                )
                val result = repository.publishProtectedVideo(
                    channel = channel,
                    project = current,
                    playbackUri = playbackUri,
                    sha256Seal = sha256,
                    originalityScore = scanReport.score,
                    scanSummary = scanReport.verdict,
                    visibility = _visibility.value
                )
                result.onSuccess { published ->
                    _draft.value = _draft.value.copy(projectStatus = ProjectStatus.PUBLISHED.name)
                    _publishState.value = PublishUiState.Published(published)
                }.onFailure { err ->
                    _publishState.value = PublishUiState.Error(
                        err.localizedMessage ?: "Error al sellar y publicar el video."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _publishState.value = PublishUiState.Error(
                    e.localizedMessage ?: "No se pudo generar el sello SHA-256."
                )
            }
        }
    }
}

// --- WATCH VIEWMODEL ---

class WatchViewModel(
    private val repository: MitubeRepository,
    private val videoId: String,
    val currentUserId: String,
    val isVerifiedAdmin: Boolean = false
) : ViewModel() {

    val videoState: StateFlow<UiState<PublishedVideo?>> = repository.observeVideo(videoId)
        .map<PublishedVideo?, UiState<PublishedVideo?>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudo cargar el video.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val commentsState: StateFlow<UiState<List<VideoComment>>> = repository.observeVideoComments(videoId)
        .map<List<VideoComment>, UiState<List<VideoComment>>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudieron cargar los comentarios.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _certificateState = MutableStateFlow<UiState<CopyrightCertificate?>?>(null)
    val certificateState: StateFlow<UiState<CopyrightCertificate?>?> = _certificateState.asStateFlow()

    private val _likedLocally = MutableStateFlow(false)
    val likedLocally: StateFlow<Boolean> = _likedLocally.asStateFlow()

    private val _commentDraft = MutableStateFlow("")
    val commentDraft: StateFlow<String> = _commentDraft.asStateFlow()

    private val _isPostingComment = MutableStateFlow(false)
    val isPostingComment: StateFlow<Boolean> = _isPostingComment.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _videoDeleted = MutableStateFlow(false)
    val videoDeleted: StateFlow<Boolean> = _videoDeleted.asStateFlow()

    init {
        viewModelScope.launch {
            repository.incrementVideoView(videoId)
        }
    }

    fun likeVideo() {
        if (_likedLocally.value) return
        _likedLocally.value = true
        viewModelScope.launch {
            repository.incrementVideoLike(videoId)
        }
    }

    fun updateCommentDraft(text: String) {
        _commentDraft.value = text.take(500)
    }

    fun postComment() {
        val text = _commentDraft.value.trim()
        if (text.isEmpty() || _isPostingComment.value) return
        _isPostingComment.value = true
        viewModelScope.launch {
            repository.addVideoComment(videoId, text)
                .onSuccess {
                    _commentDraft.value = ""
                    _actionMessage.value = "Comentario publicado."
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "No se pudo publicar el comentario."
                }
            _isPostingComment.value = false
        }
    }

    fun deleteComment(commentId: String) {
        viewModelScope.launch {
            repository.deleteVideoComment(videoId, commentId)
                .onSuccess { _actionMessage.value = "Comentario eliminado." }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "No se pudo eliminar el comentario."
                }
        }
    }

    fun deleteCurrentVideo() {
        viewModelScope.launch {
            repository.deletePublishedVideo(videoId)
                .onSuccess { _videoDeleted.value = true }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "No se pudo eliminar el video."
                }
        }
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun openCertificate(certificateId: String) {
        viewModelScope.launch {
            _certificateState.value = UiState.Loading
            repository.getCertificate(certificateId)
                .onSuccess { cert -> _certificateState.value = UiState.Success(cert) }
                .onFailure { err ->
                    _certificateState.value = UiState.Error(
                        err.localizedMessage ?: "No se pudo verificar el certificado."
                    )
                }
        }
    }

    fun dismissCertificate() {
        _certificateState.value = null
    }
}

// --- CHANNEL VIEWMODEL ---

class ChannelViewModel(
    private val repository: MitubeRepository,
    private val currentUserId: String,
    val isVerifiedAdmin: Boolean = false
) : ViewModel() {

    val channelState: StateFlow<UiState<ChannelProfile?>> = repository.observeChannel(currentUserId)
        .map<ChannelProfile?, UiState<ChannelProfile?>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudo cargar tu canal.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myVideosState: StateFlow<UiState<List<PublishedVideo>>> = repository.observeCreatorVideos(currentUserId)
        .map<List<PublishedVideo>, UiState<List<PublishedVideo>>> { UiState.Success(it) }
        .catch { error ->
            val msg = unwrapFirestoreError(error, "No se pudieron cargar tus videos.")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val allChannelsState: StateFlow<UiState<List<ChannelProfile>>> = if (isVerifiedAdmin) {
        repository.observeAllChannelsForAdmin()
            .map<List<ChannelProfile>, UiState<List<ChannelProfile>>> { channels ->
                UiState.Success(channels.filter { it.userId != currentUserId })
            }
            .catch { error ->
                val msg = unwrapFirestoreError(error, "No se pudieron cargar los canales.")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun updateProfile(
        displayName: String,
        handle: String,
        bio: String,
        defaultLicense: LicenseType
    ) {
        viewModelScope.launch {
            repository.updateChannelProfile(currentUserId, displayName, handle, bio, defaultLicense)
                .onSuccess { _actionMessage.value = "Canal actualizado." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "Error al actualizar." }
        }
    }

    fun toggleCreatorBadge(targetUserId: String, grantBlue: Boolean) {
        if (!isVerifiedAdmin) return
        viewModelScope.launch {
            repository.setCreatorVerifiedBadge(targetUserId, grantBlue)
                .onSuccess {
                    _actionMessage.value = if (grantBlue) {
                        "Insignia azul otorgada al creador y sincronizada en sus videos."
                    } else {
                        "Insignia de verificado removida del creador."
                    }
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "No se pudo cambiar la insignia."
                }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deletePublishedVideo(videoId)
                .onSuccess { _actionMessage.value = "Video eliminado del feed." }
                .onFailure { err -> _actionMessage.value = err.localizedMessage ?: "No se pudo eliminar." }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }
}
