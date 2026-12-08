package com.wa.beastclient.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wa.beastclient.R
import com.wa.beastclient.core.i18n.appString
import com.wa.beastclient.ui.theme.LocalWaColors
import com.wa.beastclient.ui.theme.contrastingContentColor
import com.wa.beastclient.ui.components.expressivePressScale

/**
 * The green send circle shown while the composer has text. Purely visual: the
 * caller owns what sending means, including clearing the draft afterwards.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChatSendButton(
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = LocalWaColors.current
    val sendInteraction = remember { MutableInteractionSource() }
    val sendPressed by sendInteraction.collectIsPressedAsState()
    val sendMorphShape = rememberFabMorphShape(
        active = sendPressed,
        endPolygon = androidx.compose.material3.MaterialShapes.SoftBurst,
    )

    Box(
        modifier = modifier
            .padding(bottom = 1.dp)
            .size(38.dp)
            .expressivePressScale(sendInteraction, pressedScale = 0.88f)
            .clip(sendMorphShape)
            .background(if (enabled) colors.brightGreen else colors.textSecondary)
            .combinedClickable(
                enabled = enabled,
                interactionSource = sendInteraction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.Send,
            contentDescription = appString(R.string.chat_sticker_send),
            tint = if (enabled) colors.brightGreen.contrastingContentColor() else Color.White,
            modifier = Modifier.size(18.dp),
        )
    }
}
