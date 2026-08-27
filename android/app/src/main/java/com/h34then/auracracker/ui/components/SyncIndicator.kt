package com.h34then.auracracker.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.h34then.auracracker.ui.theme.AuraSemanticColors

@Composable
fun SyncIndicator(
    pendingCount: Int,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val (icon, label, tone) = when {
            !isOnline -> Triple(Icons.Default.CloudOff, "Offline", StatusChipTone.Warning)
            pendingCount > 0 -> Triple(Icons.Default.CloudQueue, "$pendingCount pending", StatusChipTone.Warning)
            else -> Triple(Icons.Default.Sync, "Synced", StatusChipTone.Success)
        }
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = when (tone) {
                StatusChipTone.Success -> AuraSemanticColors.success
                StatusChipTone.Warning -> AuraSemanticColors.warning
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(end = 4.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
