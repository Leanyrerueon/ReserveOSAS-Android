package com.ucc.reserveosas.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.R
import com.ucc.reserveosas.model.User
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.RemoteImage
import com.ucc.reserveosas.ui.home.AppMenu
import com.ucc.reserveosas.ui.home.MenuItem
import com.ucc.reserveosas.ui.theme.webColors
import kotlinx.coroutines.launch

/**
 * Phase 2b: the website's phone layout around every signed-in page (mobile.css below 768px):
 * a dark green top bar (menu, logo, profile picture), a bottom tab bar (four pages + Menu)
 * and a slide-out menu (the website's sidebar).
 */
@Composable
fun AppShell(
    user: User,
    active: Destination,
    darkMode: Boolean,
    signingOut: Boolean,
    onOpenPage: (Destination) -> Unit,
    onOpenProfile: () -> Unit,
    onDarkMode: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    content: @Composable () -> Unit,
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var confirmLogout by remember { mutableStateOf(false) }
    val unread = (user.unread_notifications ?: 0) + (user.unread_notices ?: 0)

    fun closeThen(action: () -> Unit) {
        scope.launch { drawer.close() }
        action()
    }

    // White status bar icons on the dark green top bar; back to the theme's when signed out.
    val view = androidx.compose.ui.platform.LocalView.current
    val dark = MaterialTheme.webColors.isDark
    androidx.compose.runtime.DisposableEffect(dark) {
        val window = (view.context as? android.app.Activity)?.window
        val bars = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        bars?.isAppearanceLightStatusBars = false
        onDispose { bars?.isAppearanceLightStatusBars = !dark }
    }

    // Back closes the open menu first.
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,   // Opened with the buttons, like the website; swipe closes it.
        drawerContent = {
            Drawer(
                user = user,
                active = active,
                unread = unread,
                darkMode = darkMode,
                onOpen = { d -> closeThen { onOpenPage(d) } },
                onProfile = { closeThen(onOpenProfile) },
                onDarkMode = onDarkMode,
                onLogout = { confirmLogout = true },
            )
        },
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { TopBar(user, onMenu = { scope.launch { drawer.open() } }, onHome = { onOpenPage(Destination.Home) }, onProfile = onOpenProfile) },
            bottomBar = {
                TabBar(
                    tabs = AppMenu.tabs(user.role),
                    active = active,
                    unread = unread,
                    onOpen = onOpenPage,
                    onMenu = { scope.launch { drawer.open() } },
                )
            },
        ) { padding ->
            // The bars already cover the system bars: screens' own systemBarsPadding() adds nothing more.
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                content()
            }
        }
    }

    if (confirmLogout) {
        // The website's "Log out?" dialog.
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Log out?") },
            text = { Text("You'll need to sign in again to access your account.") },
            confirmButton = {
                TextButton(onClick = { confirmLogout = false; closeThen(onSignOut) }, enabled = !signingOut) {
                    Text("Log out", color = MaterialTheme.webColors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Cancel") } },
        )
    }
}

/** .m-topbar: 56px, dark green, menu button, logo + "ReserveOSAS", profile picture on the right. */
@Composable
private fun TopBar(user: User, onMenu: () -> Unit, onHome: () -> Unit, onProfile: () -> Unit) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(web.topBar)
            .statusBarsPadding()
            .height(56.dp)
            .padding(start = 4.dp, end = 8.dp),
    ) {
        IconButton(onClick = onMenu) { Icon(AppIcons.Menu, "Open menu", tint = Color.White) }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onHome).padding(horizontal = 4.dp, vertical = 6.dp),
        ) {
            Image(painterResource(R.drawable.logo_mark), contentDescription = null, modifier = Modifier.size(30.dp))
            Text("ReserveOSAS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onProfile) { UserPicture(user, 34.dp) }
    }
}

/** .m-avatar / .user-avatar: the profile picture, or a person icon on the active green. */
@Composable
fun UserPicture(user: User, size: Dp) {
    val file = user.photo_url?.substringAfterLast('/')?.substringBefore('?')?.takeIf { it.isNotBlank() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size).clip(CircleShape).background(MaterialTheme.webColors.activeGreen),
    ) {
        if (file != null) {
            RemoteImage(Api.WEB_URL + "uploads/avatars/" + file, "My profile", size)
        } else {
            Icon(AppIcons.User, "My profile", tint = Color.White, modifier = Modifier.size(size * 0.6f))
        }
    }
}

/** .m-tabbar: white bar with a top border, four pages + Menu; the active one in green. */
@Composable
private fun TabBar(tabs: List<MenuItem>, active: Destination, unread: Int, onOpen: (Destination) -> Unit, onMenu: () -> Unit) {
    val web = MaterialTheme.webColors
    Column(Modifier.fillMaxWidth().background(web.card)) {
        HorizontalDivider(color = web.border)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().height(64.dp)) {
            tabs.forEach { tab ->
                Tab(tab.label, tab.icon, selected = tab.opens == active, badge = if (tab.badge) unread else 0, modifier = Modifier.weight(1f)) {
                    onOpen(tab.opens)
                }
            }
            Tab("Menu", AppIcons.Menu, selected = false, badge = 0, modifier = Modifier.weight(1f), onClick = onMenu)
        }
    }
}

@Composable
private fun Tab(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, badge: Int, modifier: Modifier, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    val color = if (selected) web.activeText else web.muted
    Box(contentAlignment = Alignment.Center, modifier = modifier.fillMaxHeight().clickable(onClick = onClick)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(23.dp))
            Text(label, color = color, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badge > 0) {
            // .m-tab-badge: red pill at the icon's top right.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(x = 14.dp, y = 6.dp)
                    .height(18.dp)
                    .widthIn(min = 18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(web.danger)
                    .padding(horizontal = 5.dp),
            ) {
                Text(if (badge > 99) "99+" else badge.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The website's sidebar, as the phone's slide-out menu. */
@Composable
private fun Drawer(
    user: User,
    active: Destination,
    unread: Int,
    darkMode: Boolean,
    onOpen: (Destination) -> Unit,
    onProfile: () -> Unit,
    onDarkMode: (Boolean) -> Unit,
    onLogout: () -> Unit,
) {
    val web = MaterialTheme.webColors
    ModalDrawerSheet(
        drawerContainerColor = web.topBar,
        drawerContentColor = web.onTopBar,
        drawerShape = RectangleShape,
        windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),   // Padded below instead.
        modifier = Modifier.width(300.dp),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 16.dp),
        ) {
            BrandMark()
            AppMenu.sections(user.role).forEach { section ->
                Text(
                    section.label.uppercase(),
                    color = web.onTopBarMuted,
                    fontSize = 11.sp,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                )
                section.items.forEach { item ->
                    DrawerItem(item, selected = item.opens == active, badge = if (item.badge) unread else 0) { onOpen(item.opens) }
                }
            }

            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(Modifier.height(16.dp))

            // .user-profile: picture, name and role; opens Profile.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .clickable(onClick = onProfile)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                UserPicture(user, 30.dp)
                Column(Modifier.weight(1f)) {
                    Text(user.full_name, color = Color(0xFFE7EFE9), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(user.role_label ?: user.role, color = web.onTopBarMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(AppIcons.ChevronRight, null, tint = web.onTopBarMuted, modifier = Modifier.size(16.dp))
            }

            // .theme-toggle: "Light Mode" / "Dark Mode" and a switch.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(if (darkMode) "Dark Mode" else "Light Mode", color = Color(0xFFE7EFE9), fontSize = 14.sp, modifier = Modifier.weight(1f))
                Switch(
                    checked = darkMode,
                    onCheckedChange = onDarkMode,
                    colors = SwitchDefaults.colors(checkedTrackColor = web.activeGreen, checkedThumbColor = Color.White),
                )
            }

            // .logout-btn
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onLogout).padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Icon(AppIcons.Logout, null, tint = Color(0xFFE7EFE9), modifier = Modifier.size(18.dp))
                Text("Log out", color = Color(0xFFE7EFE9), fontSize = 14.sp)
            }

            Text(
                "Version 1.0\n© 2026 University of Caloocan City",
                color = web.onTopBarMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                modifier = Modifier.padding(start = 12.dp, top = 8.dp),
            )
        }
    }
}

/** The sidebar logo: "Reserve" [emblem] "SAS", with the tagline under it. */
@Composable
private fun BrandMark() {
    Column(Modifier.padding(start = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reserve", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Image(painterResource(R.drawable.logo_mark), contentDescription = "O", modifier = Modifier.size(44.dp).offset(y = (-4).dp))
            Text("SAS", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("Permission to conduct activities", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
    }
}

/** .sidebar-menu li a: icon and label; the current page filled with the active green. */
@Composable
private fun DrawerItem(item: MenuItem, selected: Boolean, badge: Int, onClick: () -> Unit) {
    val web = MaterialTheme.webColors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) web.activeGreen else Color.Transparent)
            .clickable(onClick = onClick)
            .height(44.dp)
            .padding(horizontal = 12.dp),
    ) {
        Icon(item.icon, null, tint = if (selected) Color.White else Color(0xFFE7EFE9), modifier = Modifier.size(18.dp))
        Text(
            item.label,
            color = if (selected) Color.White else Color(0xFFE7EFE9),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (badge > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(20.dp)
                    .widthIn(min = 20.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) Color.White.copy(alpha = 0.25f) else web.activeGreen)
                    .padding(horizontal = 6.dp),
            ) {
                Text(if (badge > 99) "99+" else badge.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
