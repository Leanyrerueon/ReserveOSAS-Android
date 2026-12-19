package com.ucc.reserveosas

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.ucc.reserveosas.nav.Destination
import com.ucc.reserveosas.nav.Navigator
import com.ucc.reserveosas.newrequest.NewRequestViewModel
import com.ucc.reserveosas.notifications.NotificationsViewModel
import com.ucc.reserveosas.qr.QrViewModel
import com.ucc.reserveosas.requests.RequestsViewModel
import com.ucc.reserveosas.reschedule.RescheduleViewModel
import com.ucc.reserveosas.admin.CatalogViewModel
import com.ucc.reserveosas.admin.SystemAdminViewModel
import com.ucc.reserveosas.calendar.CalendarViewModel
import com.ucc.reserveosas.dashboard.DashboardViewModel
import com.ucc.reserveosas.ui.components.LocalShowBack
import com.ucc.reserveosas.ui.home.AppMenu
import com.ucc.reserveosas.ui.shell.AppShell
import com.ucc.reserveosas.ui.theme.ThemePrefs
import com.ucc.reserveosas.profile.ProfileViewModel
import com.ucc.reserveosas.push.Push
import com.ucc.reserveosas.admin.UsersViewModel
import com.ucc.reserveosas.reports.ReportsViewModel
import com.ucc.reserveosas.history.HistoryViewModel
import com.ucc.reserveosas.ui.history.HistoryScreen
import com.ucc.reserveosas.review.ReviewViewModel
import com.ucc.reserveosas.session.SessionState
import com.ucc.reserveosas.session.SessionViewModel
import com.ucc.reserveosas.ui.auth.ChangePasswordScreen
import com.ucc.reserveosas.ui.auth.SignInScreen
import com.ucc.reserveosas.ui.home.HomeScreen
import com.ucc.reserveosas.ui.newrequest.DraftsScreen
import com.ucc.reserveosas.ui.newrequest.NewRequestScreen
import com.ucc.reserveosas.ui.notifications.NotificationsScreen
import com.ucc.reserveosas.ui.qr.QrScannerScreen
import com.ucc.reserveosas.ui.requests.RequestDetailScreen
import com.ucc.reserveosas.ui.reschedule.RescheduleFormScreen
import com.ucc.reserveosas.ui.reschedule.ReschedulesScreen
import com.ucc.reserveosas.ui.admin.AuditLogScreen
import com.ucc.reserveosas.ui.calendar.CalendarScreen
import com.ucc.reserveosas.ui.profile.ProfileScreen
import com.ucc.reserveosas.ui.admin.CatalogScreen
import com.ucc.reserveosas.ui.admin.HolidaysScreen
import com.ucc.reserveosas.ui.admin.NoticesAdminScreen
import com.ucc.reserveosas.ui.admin.SettingsAdminScreen
import com.ucc.reserveosas.ui.admin.UserFormScreen
import com.ucc.reserveosas.ui.admin.UsersScreen
import com.ucc.reserveosas.ui.reports.ReportsScreen
import com.ucc.reserveosas.ui.review.BulkCancelScreen
import com.ucc.reserveosas.ui.review.ReviewQueueScreen
import com.ucc.reserveosas.ui.requests.RequestListScreen
import com.ucc.reserveosas.ui.theme.ReserveOSASTheme

class MainActivity : ComponentActivity() {
    private val session: SessionViewModel by viewModels()
    private val nav: Navigator by viewModels()
    private val requests: RequestsViewModel by viewModels()
    private val newRequest: NewRequestViewModel by viewModels()
    private val reschedule: RescheduleViewModel by viewModels()
    private val notifications: NotificationsViewModel by viewModels()
    private val qr: QrViewModel by viewModels()
    private val review: ReviewViewModel by viewModels()
    private val reports: ReportsViewModel by viewModels()
    private val users: UsersViewModel by viewModels()
    private val catalog: CatalogViewModel by viewModels()
    private val system: SystemAdminViewModel by viewModels()
    private val calendar: CalendarViewModel by viewModels()
    private val profile: ProfileViewModel by viewModels()
    private val dashboard: DashboardViewModel by viewModels()
    private val history: HistoryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Push.createChannel(this)
        readDeepLink(intent)
        ThemePrefs.load(this)
        setContent {
            // The menu's Light/Dark switch; until it is used, the phone's setting.
            ReserveOSASTheme(darkTheme = ThemePrefs.darkMode ?: isSystemInDarkTheme()) {
                ReserveApp(
                    session, nav, requests, newRequest, reschedule, notifications, qr, review, reports, users, catalog, system,
                    calendar, profile, dashboard, history,
                    deepLink = deepLink.value,
                    onDeepLinkHandled = { deepLink.value = null },
                )
            }
        }
    }

    /** A tapped push notification: (open, ref) from its extras, handled once signed in. */
    private val deepLink = androidx.compose.runtime.mutableStateOf<Pair<String?, String?>?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readDeepLink(intent)
    }

    private fun readDeepLink(intent: Intent?) {
        val open = intent?.getStringExtra(Push.EXTRA_OPEN)
        val ref = intent?.getStringExtra(Push.EXTRA_REF)
        if (open != null || ref != null) {
            deepLink.value = open to ref
            intent?.removeExtra(Push.EXTRA_OPEN)   // Not again after rotation.
            intent?.removeExtra(Push.EXTRA_REF)
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the user and unread counts whenever the app returns (push may be off or declined).
        session.refresh()
    }
}

/** Picks the top-level screen from the session state, then from the back stack. */
@Composable
fun ReserveApp(
    session: SessionViewModel,
    nav: Navigator,
    requests: RequestsViewModel,
    newRequest: NewRequestViewModel,
    reschedule: RescheduleViewModel,
    notifications: NotificationsViewModel,
    qr: QrViewModel,
    review: ReviewViewModel,
    reports: ReportsViewModel,
    users: UsersViewModel,
    catalog: CatalogViewModel,
    system: SystemAdminViewModel,
    calendar: CalendarViewModel,
    profile: ProfileViewModel,
    dashboard: DashboardViewModel,
    history: HistoryViewModel,
    deepLink: Pair<String?, String?>? = null,
    onDeepLinkHandled: () -> Unit = {},
) {
    val state by session.state.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var guestScanner by rememberSaveable { mutableStateOf(false) }

    // Signed out: forget the previous user's screens and data.
    LaunchedEffect(state is SessionState.SignedOut) {
        if (state is SessionState.SignedOut) {
            nav.reset()
            requests.reset()
            newRequest.reset()
            reschedule.reset()
            notifications.reset()
            qr.clear()
            review.reset()
            reports.reset()
            users.reset()
            catalog.reset()
            system.reset()
            calendar.reset()
            profile.reset()
            dashboard.reset()
            history.reset()
        }
    }

    // The PDF size limit comes with the form options; the signed-form upload uses it too.
    LaunchedEffect(newRequest.options) {
        newRequest.options?.rules?.document_max_size_mb?.let { requests.maxUploadMb = it }
    }

    // Unread counts changed on the notification screens: update the Home badges right away.
    LaunchedEffect(notifications.unread) {
        notifications.unread?.let { session.updateUnread(notifications = it) }
    }
    LaunchedEffect(notifications.unreadNotices) {
        notifications.unreadNotices?.let { session.updateUnread(notices = it) }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (val s = state) {
            SessionState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            is SessionState.SignedOut -> if (guestScanner) {
                // QR check without an account (guards).
                BackHandler { guestScanner = false }
                QrScannerScreen(vm = qr, onBack = { guestScanner = false })
            } else {
                SignInScreen(
                    busy = session.busy,
                    error = session.signInError,
                    notice = s.notice,
                    onSignIn = session::signIn,
                    onScanQr = { qr.clear(); guestScanner = true },
                )
            }

            is SessionState.MustChangePassword -> ChangePasswordScreen(
                forced = true,
                busy = session.busy,
                error = session.passwordError,
                onSubmit = session::changePassword,
                onCancel = {},
                onSignOut = session::signOut,
            )

            is SessionState.SignedIn -> if (session.showChangePassword) {
                BackHandler { session.closeChangePassword() }
                ChangePasswordScreen(
                    forced = false,
                    busy = session.busy,
                    error = session.passwordError,
                    onSubmit = session::changePassword,
                    onCancel = session::closeChangePassword,
                    onSignOut = session::signOut,
                )
            } else {
                BackHandler(enabled = nav.stack.size > 1) { nav.back() }

                // A tapped push notification: its request if it names one, otherwise Notifications.
                LaunchedEffect(deepLink) {
                    val link = deepLink ?: return@LaunchedEffect
                    onDeepLinkHandled()
                    val ref = link.second
                    if (ref != null) {
                        requests.openDetailByRef(
                            ref,
                            onFound = { nav.open(Destination.RequestDetail(it)) },
                            onError = { nav.open(Destination.Notifications) },
                        )
                    } else {
                        nav.open(Destination.Notifications)
                    }
                }
                NotificationPermissionOnce()
                val role = s.user.role
                val isOsas = role == "osas_staff" || role == "osas_admin"
                // OSAS: the reason lists for the review actions, and the queue counts.
                LaunchedEffect(isOsas, nav.current) {
                    if (isOsas) {
                        review.loadOptions()
                        if (nav.current == Destination.Home) review.refreshCounts()
                    }
                }
                // Faculty advisers pick a campus on the Home calendar: the campuses come with the form options.
                LaunchedEffect(role) { if (role == "faculty_adviser") newRequest.loadOptions() }

                // Phase 2b: the website's phone layout around every page (top bar, tabs, menu).
                AppShell(
                    user = s.user,
                    active = AppMenu.activePage(nav.stack),
                    darkMode = ThemePrefs.darkMode ?: isSystemInDarkTheme(),
                    signingOut = session.busy,
                    onOpenPage = nav::openRoot,
                    onOpenProfile = { nav.open(Destination.Profile) },
                    onDarkMode = { ThemePrefs.set(context, it) },
                    onSignOut = session::signOut,
                ) {
                CompositionLocalProvider(
                    // Pages from the menu or tabs have no back arrow, like the website's pages.
                    LocalShowBack provides !(nav.stack.size <= 2 && AppMenu.isRootPage(role, nav.current)),
                ) {
                when (val dest = nav.current) {
                    Destination.Home -> HomeScreen(
                        user = s.user,
                        offline = s.offline,
                        message = session.homeMessage,
                        onDismissMessage = session::clearHomeMessage,
                        onRetry = { session.refresh(force = true) },
                        vm = dashboard,
                        calendar = calendar,
                        calendarCampuses = if (role == "faculty_adviser") newRequest.options?.campuses.orEmpty() else emptyList(),
                        onOpen = nav::open,
                    )

                    Destination.Requests -> RequestListScreen(
                        vm = requests,
                        newRequest = newRequest,
                        role = role,
                        campuses = if (role == "osas_admin") review.options?.campuses.orEmpty() else emptyList(),
                        onBack = { nav.back() },
                        onOpen = { nav.open(Destination.RequestDetail(it)) },
                        onOpenDraft = { nav.open(Destination.NewRequest(it)) },
                        onNewRequest = { nav.open(Destination.NewRequest(null)) },
                        onReschedule = { nav.open(Destination.Reschedules) },
                    )

                    is Destination.RequestDetail -> RequestDetailScreen(
                        vm = requests,
                        id = dest.id,
                        userEmail = s.user.email,
                        terms = newRequest.options?.rules?.terms,
                        onBack = { nav.back() },
                        onReschedule = { nav.open(Destination.RescheduleForm(it)) },
                        onResubmit = { nav.open(Destination.Resubmit(it)) },
                        reviewOptions = if (isOsas) review.options else null,
                        onOpenPage = nav::openRoot,
                    )

                    Destination.OfficeRequest -> NewRequestScreen(
                        vm = newRequest,
                        draftId = null,
                        office = true,
                        // Staff file for their own campus; the Super Admin for any.
                        officeCampusId = if (role == "osas_staff") s.user.campus_id else null,
                        onBack = { nav.back() },
                        onDone = { requestId, message ->
                            requests.markStale()
                            requests.openDetail(requestId, message)
                            nav.replace(Destination.RequestDetail(requestId))
                        },
                    )

                    Destination.BulkCancel -> BulkCancelScreen(vm = review, onBack = { nav.back() })

                    Destination.Users -> UsersScreen(
                        vm = users,
                        campuses = review.options?.campuses.orEmpty(),
                        currentUserId = s.user.id,
                        onBack = { nav.back() },
                        onOpenUser = { nav.open(Destination.UserForm(it)) },
                    )

                    is Destination.Catalog -> CatalogScreen(vm = catalog, kind = dest.kind, onBack = { nav.back() })

                    Destination.AdminNotices -> NoticesAdminScreen(vm = system, onBack = { nav.back() })
                    Destination.Holidays -> HolidaysScreen(vm = system, onBack = { nav.back() })
                    Destination.SystemSettings -> SettingsAdminScreen(
                        vm = system,
                        onBack = { nav.back() },
                        // The website's settings cards link to these pages.
                        onOpenTypes = { nav.open(Destination.Catalog(com.ucc.reserveosas.admin.CatalogKind.ActivityTypes)) },
                        onOpenVenues = { nav.open(Destination.Catalog(com.ucc.reserveosas.admin.CatalogKind.Venues)) },
                        onOpenHolidays = { nav.open(Destination.Holidays) },
                        onOpenNotices = { nav.open(Destination.AdminNotices) },
                    )
                    Destination.Calendar -> {
                        // Faculty advisers and the Super Admin can pick a campus; everyone else sees their own.
                        val canPickCampus = role == "faculty_adviser" || role == "osas_admin"
                        LaunchedEffect(canPickCampus) { if (role == "faculty_adviser") newRequest.loadOptions() }
                        CalendarScreen(
                            vm = calendar,
                            campuses = when (role) {
                                "osas_admin" -> review.options?.campuses.orEmpty()
                                "faculty_adviser" -> newRequest.options?.campuses.orEmpty()
                                else -> emptyList()
                            },
                            onBack = { nav.back() },
                            onOpenRequest = if (isOsas) ({ id: Int -> nav.open(Destination.RequestDetail(id)) }) else null,
                        )
                    }

                    Destination.Profile -> ProfileScreen(
                        vm = profile,
                        user = s.user,
                        onBack = { nav.back() },
                        onUser = session::replaceUser,
                        onChangePassword = session::openChangePassword,
                    )

                    Destination.AuditLog -> AuditLogScreen(
                        vm = system,
                        onBack = { nav.back() },
                        onOpenReports = { nav.replace(Destination.Reports) },   // The "Monthly Summary" tab.
                        onOpenRequest = { nav.open(Destination.RequestDetail(it)) },
                    )

                    is Destination.UserForm -> UserFormScreen(
                        vm = users,
                        userId = dest.userId,
                        currentUserId = s.user.id,
                        campuses = review.options?.campuses.orEmpty(),
                        onBack = { nav.back() },
                    )

                    Destination.Reports -> ReportsScreen(
                        vm = reports,
                        campuses = review.options?.campuses.orEmpty(),   // Super Admin only; staff get none.
                        onBack = { nav.back() },
                        // The website's "Monthly Summary | Audit Logs" tabs are for the Super Admin only.
                        onOpenAuditLog = if (role == "osas_admin") ({ nav.replace(Destination.AuditLog) }) else null,
                        onOpenRequest = { nav.open(Destination.RequestDetail(it)) },
                    )

                    is Destination.ReviewQueue -> ReviewQueueScreen(
                        vm = review,
                        startTab = dest.tab,
                        onBack = { nav.back() },
                        onOpenRequest = { nav.open(Destination.RequestDetail(it)) },
                    )

                    is Destination.NewRequest -> NewRequestScreen(
                        vm = newRequest,
                        draftId = dest.draftId,
                        onBack = { nav.back() },
                        onDone = { requestId, message ->
                            requests.markStale()
                            newRequest.markDraftsStale()
                            requests.openDetail(requestId, message)
                            nav.replace(Destination.RequestDetail(requestId))
                        },
                    )

                    is Destination.Resubmit -> NewRequestScreen(
                        vm = newRequest,
                        draftId = null,
                        resubmitId = dest.requestId,
                        onBack = { nav.back() },
                        onDone = { requestId, message ->
                            requests.markStale()
                            requests.openDetail(requestId, message, force = true)
                            nav.finishTo(Destination.RequestDetail(requestId))   // Its details, with the new status.
                        },
                    )

                    Destination.QrScanner -> QrScannerScreen(vm = qr, onBack = { nav.back() })

                    // Phase 2e: one page with three tabs, like the website; each destination opens its tab.
                    Destination.Notifications, Destination.Notices, Destination.NotificationBin -> NotificationsScreen(
                        vm = notifications,
                        startTab = when (dest) { Destination.Notices -> 1; Destination.NotificationBin -> 2; else -> 0 },
                        onBack = { nav.back() },
                        onOpenRequest = { ref ->
                            requests.openDetailByRef(
                                ref,
                                onFound = { nav.open(Destination.RequestDetail(it)) },
                                onError = notifications::showError,
                            )
                        },
                    )

                    Destination.Reschedules -> ReschedulesScreen(
                        vm = reschedule,
                        onBack = { nav.back() },
                        onReschedule = { nav.open(Destination.RescheduleForm(it)) },
                        onOpenRequest = { nav.open(Destination.RequestDetail(it)) },
                    )

                    is Destination.RescheduleForm -> RescheduleFormScreen(
                        vm = reschedule,
                        requestId = dest.requestId,
                        onBack = { nav.back() },
                        onDone = { requestId ->
                            requests.markStale()
                            requests.openDetail(
                                requestId,
                                "Your reschedule request was sent. The activity keeps its current schedule until OSAS approves the new one.",
                                force = true,
                            )
                            nav.finishTo(Destination.RequestDetail(requestId))
                        },
                    )

                    Destination.History -> HistoryScreen(
                        vm = history,
                        isOsas = role == "osas_staff" || role == "osas_admin",
                        onBack = { nav.back() },
                        onOpenRequest = { nav.open(Destination.RequestDetail(it)) },
                    )

                    Destination.Drafts -> DraftsScreen(
                        vm = newRequest,
                        onBack = { nav.back() },
                        onOpen = { nav.open(Destination.NewRequest(it)) },
                        onNew = { nav.replace(Destination.NewRequest(null)) },
                    )
                }
                }
                }
            }
        }
    }
}

/**
 * Android 13+: asks once (per install) for permission to show push notifications, after sign-in and
 * only when push is set up in this build. Declining is fine: the in-app list and badges still work.
 */
@Composable
private fun NotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = androidx.compose.ui.platform.LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!Push.isAvailable(context)) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val prefs = context.getSharedPreferences("push", Context.MODE_PRIVATE)
        if (!granted && !prefs.getBoolean("asked", false)) {
            prefs.edit().putBoolean("asked", true).apply()
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
