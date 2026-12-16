package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ChannelProfile
import com.example.model.LicenseType
import com.example.model.PublishedVideo
import com.example.model.UiState
import com.example.model.VerifiedBadge
import com.example.model.VideoVisibility
import com.example.ui.components.Sha256SealChip
import com.example.ui.components.ShieldBadgePill
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.viewmodel.ChannelViewModel

@Composable
fun ChannelScreen(
    viewModel: ChannelViewModel,
    onOpenVideo: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val channelState by viewModel.channelState.collectAsStateWithLifecycle()
    val myVideosState by viewModel.myVideosState.collectAsStateWithLifecycle()
    val allChannelsState by viewModel.allChannelsState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var showEditDialog by remember { mutableStateOf(false) }
    var adminSearchQuery by remember { mutableStateOf("") }

    val channel = (channelState as? UiState.Success)?.data
    val myVideos = (myVideosState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ChannelHeaderCard(
                channel = channel,
                publishedCount = myVideos.size,
                onEditClick = { showEditDialog = true },
                onSignOut = onSignOut
            )
        }

        if (actionMessage != null) {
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
                            text = actionMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeonCyan
                        )
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            modifier = Modifier
                                .clickable { viewModel.clearMessage() }
                                .padding(4.dp)
                        )
                    }
                }
            }
        }

        if (viewModel.isVerifiedAdmin) {
            item {
                AdminBadgeManagerHeader(
                    searchQuery = adminSearchQuery,
                    onSearchChange = { adminSearchQuery = it },
                    channelsState = allChannelsState
                )
            }
            if (allChannelsState is UiState.Success) {
                val query = adminSearchQuery.trim().lowercase()
                val creators = (allChannelsState as UiState.Success<List<ChannelProfile>>).data.filter { creator ->
                    query.isBlank() ||
                        creator.displayName.lowercase().contains(query) ||
                        creator.handle.lowercase().contains(query)
                }
                items(creators, key = { "admin_${it.userId}" }) { creator ->
                    AdminCreatorBadgeRow(
                        creator = creator,
                        onToggleBlueBadge = { grantBlue ->
                            viewModel.toggleCreatorBadge(creator.userId, grantBlue)
                        }
                    )
                }
            }
        }

        item {
            Text(
                text = "Mis Obras Protegidas",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        when (myVideosState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = NeonCyan)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = (myVideosState as UiState.Error).message,
                        color = AlertCrimson,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            is UiState.Success -> {
                if (myVideos.isEmpty()) {
                    item {
                        Surface(
                            color = StudioSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, StudioOutline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = StudioAmber,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "Todavía no has publicado obras selladas.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                } else {
                    items(myVideos, key = { it.id }) { video ->
                        MyProtectedVideoRow(
                            video = video,
                            onOpen = { onOpenVideo(video.id) },
                            onDelete = { viewModel.deleteVideo(video.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog && channel != null) {
        EditChannelDialog(
            channel = channel,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, license ->
                viewModel.updateProfile(name, handle, bio, license)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun ChannelHeaderCard(
    channel: ChannelProfile?,
    publishedCount: Int,
    onEditClick: () -> Unit,
    onSignOut: () -> Unit
) {
    val license = LicenseType.fromRaw(channel?.defaultLicense)

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape),
                    color = NeonCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, NeonCyan)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = (channel?.displayName?.firstOrNull() ?: 'M').uppercase(),
                            style = MaterialTheme.typography.headlineSmall,
                            color = NeonCyan
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = channel?.displayName ?: "Canal mitube",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        VerifiedBadgeIcon(
                            badge = VerifiedBadge.fromRaw(channel?.verifiedBadge),
                            showLabel = true,
                            iconSize = 16.dp
                        )
                    }
                    Text(
                        text = channel?.handle ?: "@creador",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioAmber
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_channel_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Editar canal",
                        tint = NeonCyan
                    )
                }
            }

            if (!channel?.bio.isNullOrBlank()) {
                Text(
                    text = channel!!.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShieldBadgePill("$publishedCount obras selladas", VerifiedEmerald)
                ShieldBadgePill(license.badge, StudioAmber)
            }

            OutlinedButton(
                onClick = onSignOut,
                border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    tint = AlertCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.channel_sign_out),
                    color = AlertCrimson
                )
            }
        }
    }
}

@Composable
private fun MyProtectedVideoRow(
    video: PublishedVideo,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val vis = VideoVisibility.fromRaw(video.visibility)
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("my_video_row_${video.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ShieldBadgePill(vis.label, if (vis == VideoVisibility.PUBLIC) NeonCyan else StudioAmber)
                    ShieldBadgePill("IA ${video.originalityScore}%", VerifiedEmerald)
                }
                Sha256SealChip(sha256 = video.sha256Seal)
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_my_video_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Eliminar video",
                    tint = AlertCrimson
                )
            }
        }
    }
}

@Composable
private fun EditChannelDialog(
    channel: ChannelProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, LicenseType) -> Unit
) {
    var name by remember { mutableStateOf(channel.displayName) }
    var handle by remember { mutableStateOf(channel.handle) }
    var bio by remember { mutableStateOf(channel.bio) }
    var selectedLicense by remember { mutableStateOf(LicenseType.fromRaw(channel.defaultLicense)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Configurar Canal mitube") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Nombre del canal") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(35) },
                    label = { Text("Handle (@creador)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(240) },
                    label = { Text("Biografía") },
                    maxLines = 3
                )
                Text("Licencia predeterminada", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LicenseType.entries.forEach { lic ->
                        FilterChip(
                            selected = selectedLicense == lic,
                            onClick = { selectedLicense = lic },
                            label = { Text(lic.badge) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioAmber.copy(alpha = 0.2f),
                                selectedLabelColor = StudioAmber
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, bio, selectedLicense) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonCyan,
                    contentColor = StudioObsidian
                ),
                modifier = Modifier.testTag("save_channel_dialog_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
