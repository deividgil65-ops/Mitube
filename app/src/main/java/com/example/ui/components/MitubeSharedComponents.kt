package com.example.ui.components

import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.model.ColorFilterPreset
import com.example.model.CopyrightCertificate
import com.example.model.LicenseType
import com.example.model.UiState
import com.example.model.VerifiedBadge
import com.example.model.WatermarkMode
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpecialYellowBadge
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.VerifiedBlue
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return "%02d:%02d".format(mins, secs)
}

@Composable
fun ShieldBadgePill(
    label: String,
    accentColor: Color = NeonCyan,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accentColor.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun VerifiedBadgeIcon(
    badge: VerifiedBadge,
    showLabel: Boolean = false,
    iconSize: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    if (badge == VerifiedBadge.NONE) return

    val tint = when (badge) {
        VerifiedBadge.GOLD -> SpecialYellowBadge
        VerifiedBadge.BLUE -> VerifiedBlue
        VerifiedBadge.NONE -> return
    }
    val description = when (badge) {
        VerifiedBadge.GOLD -> "Insignia especial amarilla"
        VerifiedBadge.BLUE -> "Insignia de verificado azul"
        VerifiedBadge.NONE -> ""
    }
    val shortLabel = when (badge) {
        VerifiedBadge.GOLD -> "ESPECIAL"
        VerifiedBadge.BLUE -> "VERIFICADO"
        VerifiedBadge.NONE -> ""
    }

    if (showLabel) {
        Surface(
            modifier = modifier.testTag("verified_badge_${badge.name.lowercase()}"),
            color = tint.copy(alpha = 0.16f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, tint.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = description,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
                Text(
                    text = shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tint,
                    maxLines = 1
                )
            }
        }
    } else {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = description,
            tint = tint,
            modifier = modifier
                .size(iconSize)
                .testTag("verified_badge_${badge.name.lowercase()}")
        )
    }
}

@Composable
fun Sha256SealChip(
    sha256: String,
    modifier: Modifier = Modifier
) {
    val shortHash = if (sha256.length >= 12) {
        "${sha256.take(6)}···${sha256.takeLast(6)}"
    } else {
        sha256.ifBlank { "SIN SELLO" }
    }
    Surface(
        modifier = modifier,
        color = StudioAmber.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Sello SHA-256",
                tint = StudioAmber,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "SHA256 $shortHash",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = StudioAmber
            )
        }
    }
}

@Composable
fun DynamicWatermarkOverlay(
    text: String,
    mode: WatermarkMode,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "watermarkOrbit")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitPhase"
    )

    BoxWithConstraints(modifier = modifier) {
        val maxW = constraints.maxWidth
        val maxH = constraints.maxHeight
        val label = "mitube · ${text.ifBlank { "@creador" }}"

        val alignment = when (mode) {
            WatermarkMode.CORNER_BR -> Alignment.BottomEnd
            WatermarkMode.CENTER_GHOST -> Alignment.Center
            WatermarkMode.ORBITAL -> Alignment.Center
        }

        val offsetModifier = if (mode == WatermarkMode.ORBITAL && maxW > 0 && maxH > 0) {
            Modifier.offset {
                val dx = (cos(phase.toDouble()) * maxW * 0.24).roundToInt()
                val dy = (sin((phase * 2f).toDouble()) * maxH * 0.20).roundToInt()
                IntOffset(dx, dy)
            }
        } else {
            Modifier
        }

        Surface(
            modifier = Modifier
                .align(alignment)
                .then(offsetModifier)
                .padding(10.dp)
                .alpha(opacity.coerceIn(0.2f, 1f)),
            color = StudioObsidian.copy(alpha = 0.68f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(StudioAmber)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerSurface(
    uriString: String,
    colorFilter: ColorFilterPreset,
    watermarkText: String,
    watermarkMode: WatermarkMode,
    watermarkOpacity: Float,
    audioMuted: Boolean = false,
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    downloadLocked: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            exoPlayer.release()
        }
    }

    LaunchedEffect(uriString, trimStartMs, trimEndMs, audioMuted) {
        if (uriString.isNotBlank()) {
            val builder = MediaItem.Builder().setUri(Uri.parse(uriString))
            if (trimEndMs > trimStartMs && trimEndMs > 0L) {
                builder.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                        .setEndPositionMs(trimEndMs)
                        .build()
                )
            }
            exoPlayer.setMediaItem(builder.build())
            exoPlayer.volume = if (audioMuted) 0f else 1f
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.stop()
        }
    }

    val filterTint = when (colorFilter) {
        ColorFilterPreset.NATURAL -> Color.Transparent
        ColorFilterPreset.CYAN_NOIR -> NeonCyan.copy(alpha = 0.14f)
        ColorFilterPreset.AMBER_GOLD -> StudioAmber.copy(alpha = 0.15f)
        ColorFilterPreset.HIGH_CONTRAST -> Color.Black.copy(alpha = 0.18f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(StudioObsidian)
            .border(1.dp, StudioOutline, RoundedCornerShape(16.dp))
    ) {
        if (uriString.isNotBlank()) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = true
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            if (filterTint != Color.Transparent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(filterTint)
                )
            }
            DynamicWatermarkOverlay(
                text = watermarkText,
                mode = watermarkMode,
                opacity = watermarkOpacity,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(StudioSurface, StudioSurfaceElevated)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayCircle,
                        contentDescription = null,
                        tint = NeonCyan.copy(alpha = 0.7f),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Importa o graba un video para comenzar",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (downloadLocked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                color = StudioObsidian.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Descarga bloqueada",
                        tint = StudioAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "ANTI-DESCARGA",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioAmber
                    )
                }
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CertificateBottomSheet(
    certificateState: UiState<CopyrightCertificate?>,
    onDismiss: () -> Unit,
    onCopyHash: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Certificado verificado",
                    tint = StudioAmber,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(
                        text = "Sello Temporal Criptográfico",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Prueba inmutable de autoría mitube",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = StudioOutline)

            when (certificateState) {
                is UiState.Loading -> {
                    Text(
                        text = "Verificando registro criptográfico en la nube...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeonCyan
                    )
                }
                is UiState.Error -> {
                    Text(
                        text = certificateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                is UiState.Success -> {
                    val cert = certificateState.data
                    if (cert == null) {
                        Text(
                            text = "No se encontró el certificado en el registro.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        val formatter = remember {
                            SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.getDefault()).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                        }
                        val issuedDate = cert.issuedAt?.toDate()?.let { formatter.format(it) } ?: "Pendiente"
                        val license = LicenseType.fromRaw(cert.licenseType)

                        CertificateFieldRow("Obra", cert.videoTitle)
                        CertificateFieldRow("Titular", cert.creatorName)
                        CertificateFieldRow("Fecha de Sello", issuedDate)
                        CertificateFieldRow("Originalidad IA", "${cert.originalityScore}/100")
                        CertificateFieldRow("Licencia", license.title)
                        CertificateFieldRow("Protección", "Descarga y captura bloqueadas")

                        Surface(
                            color = StudioObsidian,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "HUELLA SHA-256",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioAmber
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = cert.sha256Seal,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = { onCopyHash(cert.sha256Seal) },
                                    modifier = Modifier.testTag("copy_sha256_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copiar hash SHA-256",
                                        tint = NeonCyan
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Dictamen IA: ${cert.scanSummary}",
                            style = MaterialTheme.typography.bodySmall,
                            color = VerifiedEmerald
                        )
                    }
                }
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("close_certificate_button"),
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = StudioObsidian)
            ) {
                Text("Entendido", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CertificateFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Eliminar",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertCrimson,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_delete_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
