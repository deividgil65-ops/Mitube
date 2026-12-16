package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.findActivity
import com.example.model.ColorFilterPreset
import com.example.model.LicenseType
import com.example.model.UiState
import com.example.model.VerifiedBadge
import com.example.model.VideoCategory
import com.example.model.WatermarkMode
import com.example.ui.components.CertificateBottomSheet
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.Sha256SealChip
import com.example.ui.components.ShieldBadgePill
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.components.VideoPlayerSurface
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.viewmodel.WatchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchScreen(
    viewModel: WatchViewModel,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val videoState by viewModel.videoState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val commentDraft by viewModel.commentDraft.collectAsStateWithLifecycle()
    val isPostingComment by viewModel.isPostingComment.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val videoDeleted by viewModel.videoDeleted.collectAsStateWithLifecycle()
    val certState by viewModel.certificateState.collectAsStateWithLifecycle()
    val likedLocally by viewModel.likedLocally.collectAsStateWithLifecycle()
    var showDeleteVideoDialog by remember { mutableStateOf(false) }

    LaunchedEffect(videoDeleted) {
        if (videoDeleted) {
            Toast.makeText(context, "Video eliminado de mitube", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    LaunchedEffect(actionMessage) {
        if (actionMessage != null) {
            Toast.makeText(context, actionMessage, Toast.LENGTH_SHORT).show()
            viewModel.clearActionMessage()
        }
    }

    // Anti-capture / anti-screen-recording FLAG_SECURE while Watch Theater is open
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val loadedVideo = (videoState as? UiState.Success)?.data
    val canDeleteCurrentVideo = loadedVideo != null &&
        (viewModel.isVerifiedAdmin || loadedVideo.creatorId == viewModel.currentUserId)

    Scaffold(
        containerColor = StudioObsidian,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Modo Teatro Blindado", style = MaterialTheme.typography.titleMedium)
                        ShieldBadgePill("FLAG_SECURE", StudioAmber)
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("watch_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    if (canDeleteCurrentVideo) {
                        IconButton(
                            onClick = { showDeleteVideoDialog = true },
                            modifier = Modifier.testTag("watch_delete_video_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Eliminar video",
                                tint = AlertCrimson
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = StudioObsidian,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        when (val state = videoState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NeonCyan)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                val video = state.data
                if (video == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Video no encontrado.")
                    }
                } else {
                    val license = LicenseType.fromRaw(video.licenseType)
                    val category = VideoCategory.fromRaw(video.category)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(StudioObsidian),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            VideoPlayerSurface(
                                uriString = video.playbackUri,
                                colorFilter = ColorFilterPreset.fromRaw(video.colorFilter),
                                watermarkText = video.watermarkText,
                                watermarkMode = WatermarkMode.fromRaw(video.watermarkMode),
                                watermarkOpacity = video.watermarkOpacity.toFloat(),
                                downloadLocked = video.downloadLocked
                            )
                        }

                        item {
                            Surface(
                                color = StudioAmber.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = StudioAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.watch_download_locked),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StudioAmber
                                    )
                                }
                            }
                        }

                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = video.title,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = video.creatorName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    VerifiedBadgeIcon(
                                        badge = VerifiedBadge.fromRaw(video.creatorBadge),
                                        showLabel = true,
                                        iconSize = 14.dp
                                    )
                                    Text(
                                        text = "${video.creatorHandle} · ${category.label} · ${video.viewsCount} vistas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (video.description.isNotBlank()) {
                                    Text(
                                        text = video.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { viewModel.likeVideo() },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (likedLocally) NeonCyan else StudioSurface,
                                        contentColor = if (likedLocally) StudioObsidian else NeonCyan
                                    ),
                                    border = BorderStroke(1.dp, NeonCyan),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("watch_like_button")
                                ) {
                                    Icon(
                                        imageVector = if (likedLocally) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = "Me gusta",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Apoyar (${video.likesCount})")
                                }

                                OutlinedButton(
                                    onClick = { viewModel.openCertificate(video.certificateId) },
                                    border = BorderStroke(1.dp, StudioAmber),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("watch_certificate_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = null,
                                        tint = StudioAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.watch_certificate_button),
                                        color = StudioAmber
                                    )
                                }
                            }
                        }

                        // Anti-Download & Copyright Telemetry Card
                        item {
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
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ShieldBadgePill(license.badge, StudioAmber)
                                        ShieldBadgePill("Originalidad ${video.originalityScore}%", VerifiedEmerald)
                                    }
                                    Text(
                                        text = license.title,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = license.legalSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Escáner IA: ${video.scanSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VerifiedEmerald
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Block,
                                            contentDescription = null,
                                            tint = StudioAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Descarga de archivo original deshabilitada por política mitube.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Sha256SealChip(sha256 = video.sha256Seal)
                                }
                            }
                        }

                        // Comments & Moderation Section
                        item {
                            WatchCommentsComposer(
                                commentsState = commentsState,
                                draft = commentDraft,
                                isPosting = isPostingComment,
                                isVerifiedAdmin = viewModel.isVerifiedAdmin,
                                isVideoCreator = video.creatorId == viewModel.currentUserId,
                                onDraftChange = viewModel::updateCommentDraft,
                                onPostComment = viewModel::postComment
                            )
                        }

                        if (commentsState is UiState.Success) {
                            val comments = (commentsState as UiState.Success).data
                            items(comments, key = { it.id }) { comment ->
                                val canDeleteComment = viewModel.isVerifiedAdmin ||
                                    video.creatorId == viewModel.currentUserId ||
                                    comment.authorId == viewModel.currentUserId
                                VideoCommentCard(
                                    comment = comment,
                                    videoCreatorId = video.creatorId,
                                    canDelete = canDeleteComment,
                                    onDelete = { viewModel.deleteComment(comment.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteVideoDialog && loadedVideo != null) {
        ConfirmDeleteDialog(
            title = "¿Eliminar este video?",
            message = if (viewModel.isVerifiedAdmin && loadedVideo.creatorId != viewModel.currentUserId) {
                "Como administrador (verificado amarillo), eliminarás \"${loadedVideo.title}\" de ${loadedVideo.creatorName} y todos sus comentarios."
            } else {
                "Se eliminará tu video \"${loadedVideo.title}\" del feed de mitube."
            },
            confirmLabel = "Eliminar video",
            onConfirm = {
                showDeleteVideoDialog = false
                viewModel.deleteCurrentVideo()
            },
            onDismiss = { showDeleteVideoDialog = false }
        )
    }

    val activeCertState = certState
    if (activeCertState != null) {
        CertificateBottomSheet(
            certificateState = activeCertState,
            onDismiss = viewModel::dismissCertificate,
            onCopyHash = { hash ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("SHA-256 mitube", hash))
                Toast.makeText(context, "Hash SHA-256 copiado", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
