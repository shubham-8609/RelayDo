package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAppAppearance

/**
 * Official Material 3 / Android Adaptive Window Width Class breakpoints:
 *  - COMPACT  : < 600dp (phones in portrait)
 *  - MEDIUM   : 600dp..839dp (foldables, small tablets, landscape phones)
 *  - EXPANDED : >= 840dp (tablets, desktops, ChromeOS)
 */
enum class RelayWindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED;

    companion object {
        fun fromWidth(width: Dp): RelayWindowWidthClass = when {
            width >= 840.dp -> EXPANDED
            width >= 600.dp -> MEDIUM
            else -> COMPACT
        }
    }
}

@Immutable
data class RelayAdaptiveLayout(
    val widthClass: RelayWindowWidthClass = RelayWindowWidthClass.COMPACT,
    val availableWidth: Dp = 390.dp
) {
    val isCompact: Boolean get() = widthClass == RelayWindowWidthClass.COMPACT
    val isMediumOrExpanded: Boolean get() = widthClass != RelayWindowWidthClass.COMPACT
    val useNavigationRail: Boolean get() = availableWidth >= 680.dp

    val horizontalPadding: Dp
        get() = when (widthClass) {
            RelayWindowWidthClass.COMPACT -> 16.dp
            RelayWindowWidthClass.MEDIUM -> 24.dp
            RelayWindowWidthClass.EXPANDED -> 32.dp
        }

    val contentMaxWidth: Dp
        get() = when (widthClass) {
            RelayWindowWidthClass.COMPACT -> 600.dp
            RelayWindowWidthClass.MEDIUM -> 720.dp
            RelayWindowWidthClass.EXPANDED -> 860.dp
        }
}

val LocalAdaptiveLayout = staticCompositionLocalOf { RelayAdaptiveLayout() }

/**
 * Responsive Header Action implementing Google's Material 3 Adaptive & Tooltip guidelines:
 *  - On Compact screens (phones): renders a crisp 48dp accessible tonal icon button wrapped in
 *    an official Material 3 TooltipBox + PlainTooltip (long-press / hover reveals the label),
 *    eliminating horizontal crowding or vertical letter wrapping at any font scale.
 *  - On Medium / Expanded screens (tablets & foldables): renders a full single-line icon + label
 *    button with softWrap = false so labels remain effortlessly scannable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdaptiveHeaderAction(
    icon: ImageVector,
    label: String,
    tooltipText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false,
    forceCompact: Boolean = false
) {
    val layout = LocalAdaptiveLayout.current
    val appearance = LocalAppAppearance.current
    val compactMode = forceCompact || layout.isCompact

    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val containerColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
    }

    if (compactMode) {
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip {
                    Text(tooltipText)
                }
            },
            state = rememberTooltipState(),
            modifier = modifier
        ) {
            FilledTonalIconButton(
                onClick = onClick,
                shape = if (appearance.isMiui) RoundedCornerShape(12.dp) else CircleShape,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = containerColor,
                    contentColor = contentColor
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tooltipText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    } else {
        TextButton(
            onClick = onClick,
            shape = if (appearance.isMiui) RoundedCornerShape(12.dp) else CircleShape,
            colors = ButtonDefaults.textButtonColors(
                containerColor = containerColor.copy(alpha = 0.45f),
                contentColor = contentColor
            ),
            border = BorderStroke(
                width = 0.75.dp,
                color = contentColor.copy(alpha = 0.28f)
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = modifier.heightIn(min = 40.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
