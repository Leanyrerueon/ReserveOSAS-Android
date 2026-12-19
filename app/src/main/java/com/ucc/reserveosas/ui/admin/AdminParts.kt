@file:OptIn(ExperimentalLayoutApi::class)

package com.ucc.reserveosas.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.theme.webColors

/*
 * Phase 2f-3: the pieces of the website's admin card pages (admin.css), shared by Users,
 * the catalog pages, Holidays, Notices and Settings.
 */

/** .admin-toolbar: the rounded box holding the search, filters, count and the "+ Add" button. */
@Composable
fun AdminToolbar(content: @Composable FlowRowScope.() -> Unit) {
    val web = MaterialTheme.webColors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(web.card)
            .border(1.dp, web.border, RoundedCornerShape(14.dp)).padding(10.dp),
        content = content,
    )
}

/** .admin-search: a search box with the magnifier inside. */
@Composable
fun AdminSearch(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val web = MaterialTheme.webColors
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(web.activeGreen),
        modifier = modifier,
        decorationBox = { field ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.background).border(1.dp, web.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp),
            ) {
                Icon(AppIcons.Search, null, tint = web.muted, modifier = Modifier.size(16.dp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, fontSize = 14.sp, color = web.muted)
                    field()
                }
                if (value.isNotEmpty()) {
                    Icon(AppIcons.Close, "Clear search", tint = web.muted, modifier = Modifier.size(16.dp).clickable { onChange("") })
                }
            }
        },
    )
}

/** .admin-count */
@Composable
fun AdminCount(text: String) {
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.webColors.muted)
}

/** .admin-clear: a small text link. */
@Composable
fun AdminLink(text: String, onClick: () -> Unit) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.webColors.activeText,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

/** .admin-card: body on top, the action buttons below a line. [inactive] greys the avatar or cover. */
@Composable
fun AdminCard(
    modifier: Modifier = Modifier,
    actions: (@Composable FlowRowScope.() -> Unit)? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    val web = MaterialTheme.webColors
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(web.card).border(1.dp, web.border, RoundedCornerShape(12.dp)),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = body)
        if (actions != null) {
            HorizontalDivider(color = web.border)
                        FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                content = actions,
            )
        }
    }
}

/** .admin-card-title / .admin-card-sub */
@Composable
fun AdminTitle(title: String, sub: String? = null, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        if (!sub.isNullOrBlank()) Text(sub, fontSize = 12.5.sp, color = MaterialTheme.webColors.muted)
    }
}

enum class AdminBtnStyle { Normal, Danger, Primary }

/** .admin-btn (compact, inside a card): plain, --danger or --primary. */
@Composable
fun AdminBtn(text: String, style: AdminBtnStyle = AdminBtnStyle.Normal, enabled: Boolean = true, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    val (bg, fg, line) = when (style) {
        AdminBtnStyle.Normal -> Triple(web.card, MaterialTheme.colorScheme.onSurface, web.border)
        AdminBtnStyle.Danger -> Triple(web.card, web.danger, web.danger)
        AdminBtnStyle.Primary -> Triple(web.activeGreen, Color.White, web.activeGreen)
    }
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = fg,
        modifier = Modifier.alpha(if (enabled) 1f else 0.5f).clip(RoundedCornerShape(7.dp)).background(bg)
            .border(1.dp, line, RoundedCornerShape(7.dp)).clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** .admin-chip: the small green pill (a role, a type). */
@Composable
fun AdminChip(text: String) {
    val web = MaterialTheme.webColors
    Text(
        text, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = web.activeText,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(web.activeLight).padding(horizontal = 8.dp, vertical = 1.dp),
    )
}

/** .admin-avatar: the grey circle with a person (greyed more when the account is inactive). */
@Composable
fun AdminAvatar(inactive: Boolean = false) {
    Box(
        Modifier.size(38.dp).alpha(if (inactive) 0.6f else 1f).clip(CircleShape).background(Color(0xFF3A3F44)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(AppIcons.User, null, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

/** One .admin-card-meta row: muted label on the left, the value on the right. */
@Composable
fun AdminMeta(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(label, fontSize = 12.5.sp, color = MaterialTheme.webColors.muted, modifier = Modifier.weight(1f))
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

/** .admin-empty: the dashed box shown when nothing matches. */
@Composable
fun AdminEmpty(text: String) {
    val web = MaterialTheme.webColors
    Text(
        text, fontSize = 14.sp, color = web.muted, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(web.card)
            .border(1.dp, web.border, RoundedCornerShape(14.dp)).padding(horizontal = 16.dp, vertical = 28.dp),
    )
}

/** _pagination.php / _pager.php: ‹ Prev 1 … 4 5 [6] 7 8 … 20 Next ›. Hidden with one page. */
@Composable
fun AdminPager(page: Int, pages: Int, onPage: (Int) -> Unit, enabled: Boolean = true) {
    if (pages <= 1) return
    val web = MaterialTheme.webColors
    val nums = listOf(1, page - 2, page - 1, page, page + 1, page + 2, pages).filter { it in 1..pages }.distinct().sorted()
    @Composable
    fun Btn(text: String, target: Int?, current: Boolean = false) {
        val on = target != null && enabled && !current
        Text(
            text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            color = when { current -> Color.White; target == null -> web.muted; else -> MaterialTheme.colorScheme.onSurface },
            modifier = Modifier.alpha(if (target == null && !current) 0.5f else 1f).clip(RoundedCornerShape(8.dp))
                .background(if (current) web.activeGreen else web.card)
                .border(1.dp, if (current) web.activeGreen else web.border, RoundedCornerShape(8.dp))
                .clickable(enabled = on) { target?.let(onPage) }
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Btn("‹ Prev", if (page > 1) page - 1 else null)
        var prev = 0
        nums.forEach { n ->
            if (n - prev > 1) Text("…", color = web.muted, modifier = Modifier.padding(top = 5.dp))
            Btn(n.toString(), n, current = n == page)
            prev = n
        }
        Btn("Next ›", if (page < pages) page + 1 else null)
    }
}
