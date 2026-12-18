package com.ucc.reserveosas.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/**
 * One line of a card on the website's phone layout (tables turned into cards, mobile.css): the
 * column name on the left in small muted capitals, the value on the right.
 */
@androidx.compose.runtime.Composable
fun CardField(label: String, modifier: Modifier = Modifier, showDivider: Boolean = true, value: @androidx.compose.runtime.Composable () -> Unit) {
    val web = MaterialTheme.webColors
    androidx.compose.foundation.layout.Column(modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Row(
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
        ) {
            androidx.compose.material3.Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = androidx.compose.ui.unit.TextUnit(0.24f, androidx.compose.ui.unit.TextUnitType.Sp),
                color = web.muted,
                modifier = Modifier.fillMaxWidth(0.38f).padding(top = 2.dp),
            )
            androidx.compose.foundation.layout.Box(Modifier.weight(1f), contentAlignment = androidx.compose.ui.Alignment.TopEnd) {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.bodyMedium.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End),
                ) { value() }
            }
        }
        if (showDivider) androidx.compose.material3.HorizontalDivider(color = web.border)
    }
}
