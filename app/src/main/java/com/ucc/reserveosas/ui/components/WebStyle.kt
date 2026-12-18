package com.ucc.reserveosas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ucc.reserveosas.ui.theme.webColors
import androidx.compose.material3.Button as M3Button
import androidx.compose.material3.Card as M3Card
import androidx.compose.material3.OutlinedButton as M3OutlinedButton

/*
 * Phase 2a: the website's buttons and cards, as drop-in replacements for Material's
 * Button / OutlinedButton / Card (same parameter names). Screens import these from
 * ui.components instead of androidx.compose.material3.
 */

/** The website's 0.6rem corners (buttons, inputs, alerts). */
val WebButtonShape = RoundedCornerShape(10.dp)

/** The website's cards: 14px corners, a 1px border, no shadow. */
val WebCardShape = RoundedCornerShape(14.dp)

private val ButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)

/** .btn-submit / .reschedule-btn-approve: green fill, white text, in light and dark. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val web = MaterialTheme.webColors
    M3Button(
        onClick = onClick,
        enabled = enabled,
        shape = WebButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = web.activeGreen,
            contentColor = Color.White,
            disabledContainerColor = web.border,
            disabledContentColor = web.muted,
        ),
        contentPadding = contentPadding,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
        content = content,
    )
}

/** .reschedule-btn-outline: green border and text, no fill. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val web = MaterialTheme.webColors
    M3OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = WebButtonShape,
        border = BorderStroke(1.dp, if (enabled) web.activeText else web.border),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = web.activeText,
            disabledContentColor = web.muted,
        ),
        contentPadding = contentPadding,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
        content = content,
    )
}

/** .reschedule-btn-reject: red border and text, for declining or cancelling. */
@Composable
fun DangerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val web = MaterialTheme.webColors
    M3OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = WebButtonShape,
        border = BorderStroke(1.dp, if (enabled) web.danger else web.border),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = web.danger, disabledContentColor = web.muted),
        contentPadding = ButtonPadding,
        modifier = modifier.defaultMinSize(minHeight = 44.dp),
        content = content,
    )
}

/** .stat-card and the phone layout's table cards: white, 14px corners, thin border, flat. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    colors: CardColors = CardDefaults.cardColors(containerColor = MaterialTheme.webColors.card),
    content: @Composable ColumnScope.() -> Unit,
) {
    M3Card(
        modifier = modifier,
        shape = WebCardShape,
        colors = colors,
        border = BorderStroke(1.dp, MaterialTheme.webColors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content,
    )
}
