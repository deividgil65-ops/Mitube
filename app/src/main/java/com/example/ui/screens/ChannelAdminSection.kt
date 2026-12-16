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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChannelProfile
import com.example.model.UiState
import com.example.model.VerifiedBadge
import com.example.ui.components.VerifiedBadgeIcon
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.SpecialYellowBadge
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.VerifiedBlue

@Composable
fun AdminBadgeManagerHeader(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    channelsState: UiState<List<ChannelProfile>>
) {
    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SpecialYellowBadge.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Panel exclusivo de insignias",
                    tint = SpecialYellowBadge,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Control de Insignias Verificadas",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SpecialYellowBadge
                )
            }

            Text(
                text = "Solo tu cuenta (deividgil65@gmail.com) posee la insignia amarilla especial y puede elegir quién obtiene la insignia azul.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Buscar creador por nombre o @handle...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Buscar creador",
                        tint = VerifiedBlue
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SpecialYellowBadge,
                    unfocusedBorderColor = StudioOutline,
                    focusedContainerColor = StudioSurfaceElevated,
                    unfocusedContainerColor = StudioSurfaceElevated
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_badge_search_input")
            )

            when (channelsState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = SpecialYellowBadge, modifier = Modifier.size(24.dp))
                    }
                }
                is UiState.Error -> {
                    Text(
                        text = channelsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertCrimson
                    )
                }
                is UiState.Success -> {
                    if (channelsState.data.isEmpty()) {
                        Text(
                            text = "Aún no hay otros canales registrados en mitube.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCreatorBadgeRow(
    creator: ChannelProfile,
    onToggleBlueBadge: (Boolean) -> Unit
) {
    val badge = VerifiedBadge.fromRaw(creator.verifiedBadge)
    val isBlue = badge == VerifiedBadge.BLUE

    Surface(
        color = StudioSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isBlue) VerifiedBlue.copy(alpha = 0.55f) else StudioOutline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_creator_row_${creator.userId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
                color = if (isBlue) VerifiedBlue.copy(alpha = 0.16f) else StudioSurfaceElevated,
                border = BorderStroke(1.dp, if (isBlue) VerifiedBlue else StudioOutline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = (creator.displayName.firstOrNull() ?: 'C').uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (isBlue) VerifiedBlue else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = creator.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    VerifiedBadgeIcon(badge = badge, iconSize = 16.dp)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (isBlue) "${creator.handle} · Verificado azul" else "${creator.handle} · Sin insignia",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isBlue) VerifiedBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = isBlue,
                onCheckedChange = onToggleBlueBadge,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioObsidian,
                    checkedTrackColor = VerifiedBlue,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = StudioSurfaceElevated
                ),
                modifier = Modifier.testTag("toggle_badge_${creator.userId}")
            )
        }
    }
}
