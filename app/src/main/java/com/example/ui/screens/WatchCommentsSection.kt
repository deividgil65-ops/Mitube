package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.UiState
import com.example.model.VerifiedBadge
import com.example.model.VideoComment
import com.example.ui.components.ShieldBadgePill
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SpecialYellowBadge
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated

@Composable
fun WatchCommentsComposer(
    commentsState: UiState<List<VideoComment>>,
    draft: String,
    isPosting: Boolean,
    isVerifiedAdmin: Boolean,
    isVideoCreator: Boolean,
    onDraftChange: (String) -> Unit,
    onPostComment: () -> Unit
) {
    val count = (commentsState as? UiState.Success)?.data?.size ?: 0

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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChatBubbleOutline,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Comentarios ($count)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (isVerifiedAdmin) {
                    ShieldBadgePill("ADMIN MOD", SpecialYellowBadge)
                } else if (isVideoCreator) {
                    ShieldBadgePill("MODERAS TU VIDEO", NeonCyan)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    placeholder = { Text("Escribe un comentario...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = StudioOutline,
                        focusedContainerColor = StudioSurfaceElevated,
                        unfocusedContainerColor = StudioSurfaceElevated
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )

                Surface(
                    color = if (draft.isNotBlank() && !isPosting) NeonCyan else StudioSurfaceElevated,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = onPostComment,
                        enabled = draft.isNotBlank() && !isPosting,
                        modifier = Modifier.testTag("send_comment_button")
                    ) {
                        if (isPosting) {
                            CircularProgressIndicator(
                                color = NeonCyan,
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Publicar comentario",
                                tint = if (draft.isNotBlank()) StudioObsidian else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (commentsState is UiState.Loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(24.dp))
                }
            } else if (commentsState is UiState.Error) {
                Text(
                    text = commentsState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertCrimson
                )
            } else if (commentsState is UiState.Success && commentsState.data.isEmpty()) {
                Text(
                    text = "Sé el primero en comentar este video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun VideoCommentCard(
    comment: VideoComment,
    videoCreatorId: String,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    val badge = VerifiedBadge.fromRaw(comment.authorBadge)
    val isCreator = comment.authorId == videoCreatorId

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (badge == VerifiedBadge.GOLD) SpecialYellowBadge.copy(alpha = 0.45f) else StudioOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("comment_card_${comment.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape),
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, if (badge == VerifiedBadge.GOLD) SpecialYellowBadge else StudioOutline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = (comment.authorName.firstOrNull() ?: 'M').uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (badge == VerifiedBadge.GOLD) SpecialYellowBadge else NeonCyan
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedBadgeIcon(badge = badge, iconSize = 14.dp)
                    if (isCreator) {
                        Surface(
                            color = NeonCyan.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "CREADOR",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = comment.authorHandle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_comment_${comment.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Eliminar comentario",
                        tint = AlertCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
