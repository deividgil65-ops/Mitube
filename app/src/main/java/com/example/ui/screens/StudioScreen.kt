package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ColorFilterPreset
import com.example.model.LicenseType
import com.example.model.ProjectStatus
import com.example.model.UiState
import com.example.model.VideoCategory
import com.example.model.WatermarkMode
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.viewmodel.StudioViewModel
import java.io.File

@Composable
fun StudioScreen(
    viewModel: StudioViewModel,
    onOpenPublishedVideo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val channelState by viewModel.channelState.collectAsStateWithLifecycle()
    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val scanState by viewModel.scanState.collectAsStateWithLifecycle()
    val publishState by viewModel.publishState.collectAsStateWithLifecycle()
    val visibility by viewModel.visibility.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    val channel = (channelState as? UiState.Success)?.data
    LaunchedEffect(channel) {
        viewModel.syncDefaultWatermarkFromChannel(channel)
    }

    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onVideoSelected(context, uri.toString())
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            viewModel.onVideoSelected(context, uri.toString())
        }
    }

    val activePreviewUri = draft.exportedUri.ifBlank { draft.sourceUri }
    val activeFilter = ColorFilterPreset.fromRaw(draft.colorFilter)
    val activeWatermarkMode = WatermarkMode.fromRaw(draft.watermarkMode)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Estudio Pro mitube",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Edición Media3 · Marca dinámica · Sello SHA-256",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.resetNewProject(channel) },
                    border = BorderStroke(1.dp, StudioOutline),
                    modifier = Modifier.testTag("new_project_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Nuevo")
                }
            }
        }

        if (banner != null) {
            item {
                Surface(
                    color = NeonCyan.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            modifier = Modifier
                                .clickable { viewModel.clearBanner() }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Cloud Studio Drafts Strip
        val projects = (projectsState as? UiState.Success)?.data.orEmpty()
        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tus borradores en la nube",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(projects, key = { it.id }) { proj ->
                            val isSelected = proj.id == draft.id
                            Surface(
                                color = if (isSelected) NeonCyan.copy(alpha = 0.15f) else StudioSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isSelected) NeonCyan else StudioOutline),
                                modifier = Modifier.clickable { viewModel.loadProject(context, proj) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = proj.title.ifBlank { "Sin título" },
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ProjectStatus.fromRaw(proj.projectStatus).label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StudioAmber
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteDraft(proj.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Eliminar borrador",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Monitor Preview
        item {
            VideoPlayerSurface(
                uriString = activePreviewUri,
                colorFilter = activeFilter,
                watermarkText = draft.watermarkText,
                watermarkMode = activeWatermarkMode,
                watermarkOpacity = draft.watermarkOpacity.toFloat(),
                audioMuted = draft.audioMuted,
                trimStartMs = draft.trimStartMs,
                trimEndMs = draft.trimEndMs,
                downloadLocked = true
            )
        }

        // Media Source Picker Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        pickVideoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioSurfaceElevated,
                        contentColor = NeonCyan
                    ),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_video_button")
                ) {
                    Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Importar Clip", maxLines = 1)
                }

                Button(
                    onClick = {
                        val captureDir = File(context.cacheDir, "captures").apply { mkdirs() }
                        val file = File(captureDir, "mitube_rec_${System.currentTimeMillis()}.mp4")
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        pendingCaptureUri = uri
                        captureVideoLauncher.launch(uri)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioSurfaceElevated,
                        contentColor = StudioAmber
                    ),
                    border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("record_video_button")
                ) {
                    Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Grabar Toma", maxLines = 1)
                }
            }
        }

        // Studio Mode Tabs
        item {
            val tabs = listOf("Corte y Color", "Marca y Licencia", "Sellar y Publicar")
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = StudioSurface,
                contentColor = NeonCyan,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = NeonCyan
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draft.title,
                        onValueChange = viewModel::updateTitle,
                        label = { Text("Título de la obra") },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_title_input")
                    )

                    OutlinedTextField(
                        value = draft.description,
                        onValueChange = viewModel::updateDescription,
                        label = { Text("Descripción y contexto") },
                        minLines = 2,
                        maxLines = 4,
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_description_input")
                    )

                    Text("Categoría", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VideoCategory.entries) { cat ->
                            FilterChip(
                                selected = draft.category == cat.name,
                                onClick = { viewModel.updateCategory(cat) },
                                label = { Text(cat.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }

                    // Trim Slider
                    if (draft.durationMs > 0L) {
                        val maxMs = draft.durationMs.coerceAtLeast(1000L).toFloat()
                        Surface(
                            color = StudioSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StudioOutline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Recorte de Timeline", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${formatDurationMs(draft.trimStartMs)} — ${formatDurationMs(draft.trimEndMs)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonCyan
                                    )
                                }
                                RangeSlider(
                                    value = draft.trimStartMs.toFloat().coerceIn(0f, maxMs)..
                                        draft.trimEndMs.toFloat().coerceIn(0f, maxMs),
                                    onValueChange = { range ->
                                        viewModel.updateTrimRange(
                                            range.start.toLong(),
                                            range.endInclusive.toLong()
                                        )
                                    },
                                    valueRange = 0f..maxMs,
                                    colors = SliderDefaults.colors(
                                        thumbColor = NeonCyan,
                                        activeTrackColor = NeonCyan
                                    )
                                )
                            }
                        }
                    }

                    // Color Grading Presets & Audio Toggle
                    Text("Gradación de Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ColorFilterPreset.entries) { preset ->
                            FilterChip(
                                selected = draft.colorFilter == preset.name,
                                onClick = { viewModel.updateColorFilter(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioAmber.copy(alpha = 0.2f),
                                    selectedLabelColor = StudioAmber
                                )
                            )
                        }
                    }

                    Surface(
                        color = StudioSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (draft.audioMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = if (draft.audioMuted) StudioAmber else NeonCyan
                                )
                                Text("Silenciar pista de audio original", style = MaterialTheme.typography.bodyMedium)
                            }
                            Switch(
                                checked = draft.audioMuted,
                                onCheckedChange = viewModel::updateAudioMuted
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = viewModel::saveDraft,
                        border = BorderStroke(1.dp, NeonCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_draft_button")
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar Borrador en la Nube", color = NeonCyan)
                    }
                }
            }

            1 -> item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draft.watermarkText,
                        onValueChange = viewModel::updateWatermarkText,
                        label = { Text("Texto de marca de agua dinámica") },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("watermark_text_input")
                    )

                    Text("Modo Anti-Recorte", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WatermarkMode.entries) { mode ->
                            FilterChip(
                                selected = draft.watermarkMode == mode.name,
                                onClick = { viewModel.updateWatermarkMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }

                    Surface(
                        color = StudioSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StudioOutline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Opacidad del Sello", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${(draft.watermarkOpacity * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonCyan
                                )
                            }
                            Slider(
                                value = draft.watermarkOpacity.toFloat(),
                                onValueChange = viewModel::updateWatermarkOpacity,
                                valueRange = 0.2f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = NeonCyan,
                                    activeTrackColor = NeonCyan
                                )
                            )
                        }
                    }

                    Text("Licencia de Autoría", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LicenseType.entries.forEach { license ->
                            val selected = draft.licenseType == license.name
                            Surface(
                                color = if (selected) StudioAmber.copy(alpha = 0.14f) else StudioSurface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, if (selected) StudioAmber else StudioOutline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.updateLicenseType(license) }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = license.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) StudioAmber else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = license.legalSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = draft.audioSourceNote,
                        onValueChange = viewModel::updateAudioSourceNote,
                        label = { Text("Declaración de origen de audio / música") },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_source_input")
                    )
                }
            }

            else -> item {
                StudioPublishSection(
                    hasMedia = activePreviewUri.isNotBlank(),
                    exportState = exportState,
                    scanState = scanState,
                    publishState = publishState,
                    visibility = visibility,
                    onSelectVisibility = viewModel::updateVisibility,
                    onExportVideo = { viewModel.exportVideoWithWatermark(context) },
                    onRunScan = { viewModel.runOriginalityScan(context) },
                    onPublish = { viewModel.sealAndPublish(context) },
                    onOpenPublishedVideo = onOpenPublishedVideo
                )
            }
        }
    }
}

@Composable
private fun studioTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = StudioOutline,
    focusedContainerColor = StudioSurface,
    unfocusedContainerColor = StudioSurface
)
