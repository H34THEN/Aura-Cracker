package com.h34then.auracracker.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.h34then.auracracker.ui.theme.AuraSemanticColors

enum class StatusChipTone {
    Neutral,
    Success,
    Warning,
    Error,
}

@Composable
fun StatusChip(
    label: String,
    tone: StatusChipTone = StatusChipTone.Neutral,
    modifier: Modifier = Modifier,
) {
    val containerColor = when (tone) {
        StatusChipTone.Neutral -> MaterialTheme.colorScheme.surface
        StatusChipTone.Success -> AuraSemanticColors.success.copy(alpha = 0.2f)
        StatusChipTone.Warning -> AuraSemanticColors.warning.copy(alpha = 0.2f)
        StatusChipTone.Error -> MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
    }
    val labelColor = when (tone) {
        StatusChipTone.Neutral -> MaterialTheme.colorScheme.onSurface
        StatusChipTone.Success -> AuraSemanticColors.success
        StatusChipTone.Warning -> AuraSemanticColors.warning
        StatusChipTone.Error -> MaterialTheme.colorScheme.error
    }
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(label) },
        modifier = modifier.padding(end = 4.dp),
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = containerColor,
            disabledLabelColor = labelColor,
        ),
        border = AssistChipDefaults.assistChipBorder(
            enabled = false,
            borderColor = Color.Transparent,
        ),
    )
}
