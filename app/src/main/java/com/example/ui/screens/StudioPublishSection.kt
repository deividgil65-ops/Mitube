package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.VideoVisibility
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.viewmodel.ExportUiState
import com.example.ui.viewmodel.PublishUiState
import com.example.ui.viewmodel.ScanUiState

@Composable
fun StudioPublishSection(
    hasMedia: Boolean,
    exportState: ExportUiState,
    scanState: ScanUiState,
    publishState: PublishUiState,
    visibility: VideoVisibility,
    onSelectVisibility: (VideoVisibility) -> Unit,
    onExportVideo: () -> Unit,
    onRunScan: () -> Unit,
    onPublish: () -> Unit,
    onOpenPublishedVideo: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Step 1: Real Media3 Transformer Render
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1. Renderizado Pro (Media3 Transformer)",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeonCyan
                )
                Text(
                    text = "Aplica el recorte, gradación de color y quema la marca de agua dinámica directamente en el MP4 final.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (exportState) {
                    is ExportUiState.Exporting -> {
                        LinearProgressIndicator(
                            progress = { (exportState.progress / 100f).coerceIn(0f, 1f) },
                            color = NeonCyan,
                            trackColor = StudioOutline,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Renderizando video sellado... ${exportState.progress}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan
                        )
                    }
                    is ExportUiState.Completed -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = VerifiedEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "MP4 renderizado con marca de agua listo para escanear.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VerifiedEmerald
                            )
                        }
                    }
                    is ExportUiState.Error -> {
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertCrimson
                        )
                    }
                    ExportUiState.Idle -> Unit
                }

                OutlinedButton(
                    onClick = onExportVideo,
                    enabled = hasMedia && exportState !is ExportUiState.Exporting,
                    border = BorderStroke(1.dp, NeonCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("export_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MovieCreation,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Exportar MP4 con Marca de Agua", color = NeonCyan)
                }
            }
        }

        // Step 2: AI Pre-Publish Originality Scanner
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioOutline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "2. Escáner Previo de Originalidad (IA)",
                    style = MaterialTheme.typography.titleSmall,
                    color = VerifiedEmerald
                )
                Text(
                    text = "Inspecciona fotogramas clave, marcas ajenas y declaración de audio antes de emitir el certificado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (scanState) {
                    is ScanUiState.Scanning -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = VerifiedEmerald,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Analizando fotogramas y metadatos con Gemini...",
                                style = MaterialTheme.typography.bodySmall,
                                color = VerifiedEmerald
                            )
                        }
                    }
                    is ScanUiState.Success -> {
                        val report = scanState.report
                        val statusColor = when {
                            report.score >= 75 -> VerifiedEmerald
                            report.score >= 50 -> StudioAmber
                            else -> AlertCrimson
                        }
                        Surface(
                            color = statusColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Originalidad: ${report.score}/100",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = statusColor
                                    )
                                    Text(
                                        text = "RIESGO ${report.riskLevel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor
                                    )
                                }
                                Text(
                                    text = report.verdict,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                report.findings.forEach { finding ->
                                    Text(
                                        text = "• $finding",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (report.recommendations.isNotEmpty()) {
                                    Text(
                                        text = "Sugerencia: ${report.recommendations.first()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioAmber
                                    )
                                }
                            }
                        }
                    }
                    is ScanUiState.Error -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = AlertCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = scanState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertCrimson
                            )
                        }
                    }
                    ScanUiState.Idle -> Unit
                }

                Button(
                    onClick = onRunScan,
                    enabled = hasMedia && scanState !is ScanUiState.Scanning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VerifiedEmerald,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("run_originality_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Ejecutar Escáner de Originalidad IA", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Step 3: SHA-256 Cryptographic Seal & Publish
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "3. Sello Temporal SHA-256 y Publicación",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioAmber
                )
                Text(
                    text = "Genera el hash criptográfico del video, activa bloqueo anti-descarga y publica con certificado inmutable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { onSelectVisibility(vis) },
                            label = { Text(vis.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioAmber.copy(alpha = 0.2f),
                                selectedLabelColor = StudioAmber
                            )
                        )
                    }
                }

                when (publishState) {
                    is PublishUiState.Publishing -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = StudioAmber,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Calculando SHA-256 y registrando certificado...",
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioAmber
                            )
                        }
                    }
                    is PublishUiState.Error -> {
                        Text(
                            text = publishState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertCrimson
                        )
                    }
                    is PublishUiState.Published -> {
                        Surface(
                            color = VerifiedEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = VerifiedEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "¡Obra sellada y publicada en mitube!",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VerifiedEmerald
                                    )
                                }
                                Button(
                                    onClick = { onOpenPublishedVideo(publishState.video.id) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = NeonCyan,
                                        contentColor = StudioObsidian
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("open_published_video_button")
                                ) {
                                    Text("Abrir en Modo Teatro Blindado")
                                }
                            }
                        }
                    }
                    PublishUiState.Idle -> Unit
                }

                Button(
                    onClick = onPublish,
                    enabled = hasMedia && scanState is ScanUiState.Success && publishState !is PublishUiState.Publishing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioAmber,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("seal_and_publish_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Sellar SHA-256 y Publicar", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
