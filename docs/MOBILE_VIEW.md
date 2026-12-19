# ReserveOSAS: the website's mobile view, page by page

This is the reference for Phase 2 ("make the app look like the website on a phone"). For every
signed-in page of the website it records how the page looks on a phone, and which app screen
matches it. Use it when changing either side, so the two stay alike.

- **Source:** the website's own files (`htdocs/views/...` and `htdocs/public/assets/css/mobile.css`
  in the ReserveOSAS-Website repository). No screenshots were used.
- **"Website"** below means the website on a phone (narrower than 768px).
- **"App"** means the Android app (`app/src/main/java/com/ucc/reserveosas/`).
- When the website changes a page, update its section here and the app screen named in it.

---

## 1. How the website changes on a phone (`mobile.css`)

| Width | What changes |
| --- | --- |
| 992px and wider | Desktop: fixed sidebar on the left, page beside it. Nothing below applies. |
| Under 992px | The sidebar becomes a **slide-out drawer** (at most 300px or 85% of the screen), a **top bar** appears, and the whole page scrolls (not an inner box). |
| Under 768px (phones) | A **bottom tab bar** appears, **tables turn into cards**, form fields are 16px (so iPhones don't zoom in), and buttons get bigger tap targets. |

Phone rules that apply to every page:

- **Tables become cards.** Each table row becomes a card, with each cell shown as "Label … value".
  - The first cell is the card's title: full width, no label.
  - Cells that only hold buttons become one full-width row of buttons, side by side.
  - Icon-only links (details, PDF, ZIP) get a visible word, because a phone has no hover.
  - "No … found" rows fill the whole card.
- **Readable text:** nothing smaller than 12px. Buttons and links that were 16–31px tall get taller.
- **Tooltips** that open on hover on desktop open on tap.
- **Page header:** title and subtitle only. On a phone the bell moves into the tab bar and the clock
  is dropped. The campus pill stays on desktop only.
- **Forms:** Submit and "Save as draft" are stacked and full width. The "Date is too soon" pop-up
  becomes a bar above the tab bar.
- **"New updates" button** (live refresh) sits above the tab bar.

**In the app:** the same palette, the Inter font and the website's own icons
(`ui/theme/Color.kt`, `Theme.kt`, `Type.kt`, `ui/components/AppIcons.kt`). The website's
`.badge-*` colours are `Tone` / `Badge` in `ui/requests/RequestFormat.kt`. Buttons and cards come
from `ui/components/WebStyle.kt`. Tables are always shown as cards, as on a phone.

---

## 2. The frame around every page

### Top bar (`.m-topbar` in `layouts/sidebar-header.php`)

- **Website:** dark green bar. On the left, the menu button, then the logo mark and "ReserveOSAS".
  On the right, the user's round photo (or initials).
- **App:** `ui/shell/AppShell.kt`, the same bar and order. Tapping the picture opens My Profile.

### Drawer (the sidebar on a phone)

- **Website:** slides in from the left over a dark backdrop. It lists the **Workspace** menu, then
  **Support** (Notifications, User Guide), then the Light/Dark switch and **Log out** (which asks
  "Log out?" first).
- **App:** `AppShell.kt` (`ModalNavigationDrawer`). Menu items per role are in `ui/home/HomeMenu.kt`
  (`AppMenu`). The app adds a **More** section for pages the website only reaches by link or
  desktop (see the menus below). The phone's Back button closes the drawer.

### Bottom tab bar (`$mobileTabs`)

| Role | Tabs (website and app) |
| --- | --- |
| Requesters and faculty advisers | Home · Requests · New · Alerts (with the unread count) |
| OSAS staff and Super Admin | Home · Manage · Activities · Alerts (with the unread count) |

- **App:** the same four tabs, plus a fifth **Menu** tab that opens the drawer.
- **Root pages:** tabs and menu items open their page as a "root" page with no back arrow, like the
  website (`Navigator.openRoot`, `LocalShowBack`). Pages opened from them keep the back arrow.

### Menus per role (`$workspaceMenu`, `$supportMenu`)

| Role | Workspace (website) | App's extra "More" section |
| --- | --- | --- |
| Requesters (`student_rep`, `organizer`, `institutional`) | Home · My Requests · Activity Schedule (opens the request form) · History | Drafts · Reschedules |
| Faculty adviser | As requesters, plus Activities (requests that name them) | As requesters |
| OSAS staff (`osas_staff`) | Dashboard · Manage Requests · All Activities · Activity Schedule · History · Reports | QR Scanner · File for an Organizer · Bulk Cancel |
| Super Admin (`osas_admin`) | As staff, plus Campuses · User Management · Activity Types · Settings | As staff, plus Venues · Holidays · Post Notices · Audit Log |

Support (everyone): Notifications · User Guide (the app adds Updates & Notices).

**Not in the app yet:** User Guide, and the adviser's separate Activities list (the app's
My Requests already includes requests that name the adviser). **Manage Organizations** has no menu
link on the website either, so the app leaves it out of the menu too.

---

## 3. Signing in

### Log in (`views/auth/login.php`)

- **Website:** a centred card with the logo and title, Email and Password (with a show/hide toggle),
  "Remember my email" (kept only in this browser), and **Log in**. Below it: "Forgot password?" and "Register here". Errors show
  in the red alert box above the fields.
- **App:** `ui/auth/SignInScreen.kt`, the same card. "Remember my email" keeps only the email
  (never the password). The register and forgot-password links open the website.

### Change password / forced change (`views/auth/force-password-change.php`)

- **Website:** a card with Current password, New password and Confirm, plus the password rules list.
- **App:** `ui/auth/ChangePasswordScreen.kt`. Shown by itself when the account must change its
  password, and from My Profile.

---

## 4. Requester pages

### Home / Dashboard (`views/dashboard/index.php`, requester part)

- **Website:**
  - Title "Dashboard", subtitle "Welcome back, <name>!".
  - Stat tiles, two per row on a phone: My Pending Requests, My Upcoming Activities, Bring Form for Signatures.
  - Below: the **Availability Calendar** (the same calendar widget as Activity Schedule).
- **App:** `ui/home/HomeScreen.kt`, the same tiles (equal heights in a row) and the calendar
  (`CalendarContent`).

### My Requests (`views/requests/index.php`)

- **Website:**
  - Title "My Requests", subtitle "Your activity requests: open ones you can manage, and your full request history."
  - Underlined page tabs: **Open requests (n)** | **All requests**.
  - Stat tiles that filter, a search ("Search title, reference, or venue") and filters.
  - Each request as a card: date block, title, reference chip, venue, time, status badge, and the
    actions it allows (cancel, upload signed form, reschedule, resubmit).
- **App:** `ui/requests/RequestListScreen.kt` with `PageTabs`, `StatTiles` and `ActivityRow` from
  `RequestParts.kt`.

### Request details (`views/activities/details.php`)

- **Website:**
  - Title: the activity's name. Subtitle "Reference <code> · <type>".
  - A summary card (status, schedule, venue), then **Details** and **Description**.
  - **Required attachments** (n of m checked, each with View), **Request form** (download the PDF,
    upload the wet-signed scan), **Timeline** (who did what, when), and **QR verification** once approved.
  - The action buttons follow the request's permissions.
- **App:** `ui/requests/RequestDetailScreen.kt`, the same sections in the same order.

### New Activity Request (`views/activities/create.php`)

- **Website:**
  - Title "New Activity Request" (or "Edit and Resubmit Request").
  - Panels in order:
    1. **Check Availability & Pick a Date**: the calendar with booking dots, tinted holidays, closed
       days hatched, and days too soon or too far greyed out.
    2. **Details**: title "e.g. Sports Fest", organization "e.g. Supreme Student Council or BSCS-3A",
       type, venue, time, participants.
    3. **Terms**.
    4. **Attachments**.
  - Then a review dialog, and **Submit** / **Save as draft**, stacked on a phone.
- **App:** `ui/newrequest/NewRequestScreen.kt` with `AvailabilityCalendar`
  (`ui/calendar/DatePickerCalendar.kt`) and `FormPanel`.
  - **Known difference (chosen by the team):** Attachments comes **before** Terms in the app.
  - The time field's AM/PM picker is labelled "AM/PM" so the three fields line up.

### Reschedule (inside `views/requests/index.php`)

- **Website:** "Pick a New Date" (the calendar), then "Reschedule Details" (new time, reason, details
  "e.g. Speaker is unavailable on the original date"), then a review dialog.
- **App:** `ui/reschedule/RescheduleScreens.kt` ("Request a Reschedule"), the same two panels and
  review dialog. The app's More > Reschedules lists the user's reschedule requests.

### Drafts

- **Website:** drafts are reached from the request form and My Requests.
- **App:** `ui/newrequest/DraftsScreen.kt` (More > Drafts).

---

## 5. Pages for everyone

### Notifications (`views/notifications/index.php`)

- **Website:**
  - Title "Notifications", subtitle "Updates on your requests, schedules, and account."
  - One page with three tabs: **Notifications** | **Updates & Notices** | **Recycle bin**.
  - **Notifications tab:** All / Unread, type chips, and "Mark all as read" / "Clear all" (on their
    own row). Each card has a coloured dot, a NEW pill and a left bar while unread, plus View request / Dismiss / ×.
  - **Empty states:** "You're all caught up", "No updates yet", "The recycle bin is empty".
- **App:** `ui/notifications/NotificationScreens.kt` (`NotificationsScreen`), the same three tabs and
  rows. The app also has push notifications (Firebase), which the website does not.

### Activity Schedule (`views/calendar/index.php`)

- **Website:**
  - Title "Activity Schedule", subtitle "Approved and rescheduled activities across campuses. Use the campus filter to narrow it down."
  - The calendar card with ← Today → and coloured booking dots, the holiday legend and availability legend.
  - A day panel: "Available" / "Not available" / "n activities scheduled", with each event.
- **App:** `ui/calendar/CalendarScreen.kt` (`CalendarContent`). The day cells are shared with the
  date picker.

### My Profile (`views/profile/index.php`)

- **Website:**
  - Title "My Profile".
  - A summary card: large photo with a + to change it (not for OSAS), name, role pill, Remove photo, Email, Campus.
  - A collapsible **Account settings** card: name fields, change email (needs the current password),
    **Change password**, and "Forgot password".
- **App:** `ui/profile/ProfileScreen.kt`, the same two cards. The initials avatar is drawn on the
  active green.

### History (`views/history/index.php`)

- **Website:**
  - Title "History". Subtitle for OSAS: "Activity requests that have been approved, rejected, or
    rescheduled."; for requesters: "Your activity requests that have been approved."
  - OSAS only: pill tabs **All · Approved · Rejected · Rescheduled**, each with its count.
  - Search: "Search title, reference, organization, submitter…" (requesters: without submitter), with Clear.
  - "Showing a–b of n" with **Previous · Page n of m · Next** (15 a page).
  - Table rows as cards: Activity (title, reference · type), Organization, Submitted by (OSAS),
    Campus (Super Admin), Activity date (a rescheduled one shows the new date and time, the original
    struck through), Venue, Status badge (OSAS), Decision / Approved on (with "by <name>" and the
    remarks for OSAS), details link.
  - Empty states: "No results for "…"", "Nothing here yet", "No approved activities yet".
- **App:** `ui/history/HistoryScreen.kt` and `history/HistoryViewModel.kt`, from `GET history`
  (the website's own query, `HistoryController::fetch()`).

### QR verification (`views/qr/verify.php`, no sign-in)

- **Website:** opened from the QR code. A card says whether the activity is authorized (title,
  schedule, venue, status) or "Invalid QR Code".
- **App:** `ui/qr/QrScannerScreen.kt` scans with the camera and shows the same answer from `qr/verify`.

---

## 6. OSAS pages (staff and Super Admin)

### Dashboard (`views/dashboard/index.php`, OSAS part)

- **Website:**
  - Title "Dashboard", subtitle "Welcome back, <name>! Here's what's happening today."
  - Stat tiles: Pending Requests, Awaiting Signatures, Pending Reschedules, Approved This Month,
    Registered Users (Super Admin).
  - **Recent Activity & Reschedule Requests** and **Pending Reschedule Requests** lists.
- **App:** `ui/home/HomeScreen.kt`, the same tiles and lists, using `GET dashboard`.

### Manage Requests (`views/approvals/index.php`, `views/reschedule/index.php`)

- **Website:**
  - Title "Manage Requests". Subtitle "Activity requests waiting for your review." or, on the
    reschedules tab, "Review and decide on reschedule requests for approved activities."
  - Page tabs: **Activity Requests (n)** | **Reschedule Requests (n)**.
  - Pill sub-tabs: **For review (n)** | **Awaiting signatures (n)**.
  - Filters: "Search reference, title, or venue", Campus (Super Admin), activity type (Reason for
    reschedules), and a date range.
  - **For review** cards: Ref. Code, Venue, Date & Time, Submitted, Documents ("n/m verified").
    Buttons: **Pre-approve** (or the "Documents not ready" dialog listing what's missing) and **Reject**.
  - **Awaiting signatures:** a note, then cards with Pre-approved, Upload due (Overdue), Signed form
    (Not uploaded / Returned / Uploaded). Buttons: **Mark as signed** and **Return scan**, locked until
    a scan is uploaded.
  - **Reschedules:** Current Schedule, Requested New Schedule, Reason. Buttons: **Approve** / **Reject**.
- **App:** `ui/review/ReviewQueueScreen.kt` with `ReasonDialog.kt`; the actions are in
  `review/ReviewViewModel.kt`.
  - The filters run in the app, because the queue comes down whole.
  - The app also offers **Revoke** on Awaiting signatures, and a **Details** link on each card.

### All Activities (`views/activities/index.php`, `_list.php`)

- **Website:** every request on the campus (every campus for the Super Admin), with search
  ("Search title, reference, or venue"), group, date and campus filters, as cards.
- **App:** `ui/requests/RequestListScreen.kt` in OSAS mode (the "Activities" tab).

### Bulk Cancel (`views/activities/bulk-cancel.php`)

- **Website:**
  - Title "Bulk Cancel", subtitle "Cancel several activities at once, such as when classes are suspended."
  - From / To / Campus with **Preview**, then the list to tick.
  - Reason category, and "Explanation (sent to every requester)" ("e.g. Classes suspended due to Typhoon Pepito").
  - **Cancel selected activities**, then a confirm ("Each requester is notified by email, and each
    QR code will show "Not Authorized". This cannot be undone.", **Yes, cancel them** / Go back).
- **App:** `ui/review/BulkCancelScreen.kt` (More > Bulk Cancel), same wording.

### File a Request (OSAS) (`views/activities/create.php`, office mode)

- **Website:** title "File a Request (OSAS)". The lead-time rule does not apply, and the request
  starts as Pre-approved.
- **App:** `NewRequestScreen.kt` in office mode (More > File for an Organizer).

### Reports (`views/reports/index.php`)

- **Website:**
  - Title "Reports", subtitle "Monthly summary of activity requests, split into Curricular and Non-Academic."
  - Super Admin tabs: **Monthly Summary** | **Audit Logs**.
  - Toolbar: Month, Campus (Super Admin), Print, Export CSV.
  - The report card:
    - **Letterhead:** "Office of Student Affairs and Services · University of Caloocan City",
      "Monthly Activity Report: <month>", campus.
    - **Four headline cards** (two per row): Total requests, Approved (incl. rescheduled), Still
      pending review, Approval rate.
    - **Most requested activity types:** a chart with Combo / Line / Bar.
    - **Curricular vs Non-Academic:** split bar and two rows.
    - **Activities for <month>:** Status / Category / Activity type filters and a list.
    - **Requests by status:** a table with "Show N more statuses".
  - Every number filters the activities list and scrolls to it.
- **App:** `ui/reports/ReportsScreen.kt` and `reports/ReportsViewModel.kt`, the same order.
  - The chart is tapped instead of hovered.
  - **Print stays on the website.** "Generated <time>" isn't shown, because the API doesn't send it.

### Audit Logs (`views/audit-logs/index.php`, Super Admin)

- **Website:**
  - Title "Reports", subtitle "Audit log — a record of significant actions taken across the system.", Audit Logs tab.
  - Filters: Search ("Name, email or details"), Action, From, To, Reset.
  - "n entries", the pager, and the table: Date & Time, User, Action, Details, IP Address, details link.
- **App:** `AuditLogScreen` in `ui/admin/SystemScreens.kt`. The table rows are cards, with a
  "Details ›" link when a request is attached.

---

## 7. Super Admin pages

The app's admin pages share the website's card pieces (`.admin-toolbar`, `.admin-card`,
`.admin-btn`, `.admin-chip`, `.admin-empty`, the pager) through `ui/admin/AdminParts.kt`.

### User Management (`views/admin/users/index.php`)

- **Website:**
  - Title "User Management", subtitle "Create staff/admin accounts, edit existing users, and manage account status."
  - Toolbar: "Search name or email…", All roles, All campuses (+ No campus), All statuses,
    "Showing a–b of n users", Clear, **+ Add User**. The pager sits above the cards.
  - Cards: avatar, name, email, Active/Inactive badge, role chip, Campus.
    Buttons: **Edit / Reset Password / Deactivate** (no Deactivate on your own card).
  - **Add/Edit User modal:** First Name, Middle Name (optional), Last Name, Email, Role, Campus
    ("required except for Faculty Adviser and Super Admin"), and a temporary-password note.
- **App:** `ui/admin/UsersScreens.kt` (`UsersScreen`, `UserFormScreen` for the modal) and
  `admin/UsersViewModel.kt`. The temporary password is shown once, with a Copy button.
  **Difference:** the avatar is always the grey placeholder, because the user list has no photos.

### Manage Campuses (`views/admin/campuses/index.php`)

- **Website:**
  - Title "Manage Campuses", subtitle "Add, edit, or deactivate campuses used throughout the system."
  - Toolbar: "Search name or code…", All statuses, the count, **+ Add Campus**.
  - Cards with a picture cover (status badge and code), the name, Users and Activity requests
    counts, **Edit / Deactivate**.
  - Modal: Campus Name, Campus Code.
- **App:** `ui/admin/CatalogScreen.kt` (`CatalogKind.Campuses`). The cover is the dark green.
  **Difference:** no Users / Activity requests counts (the API's list doesn't send them).

### Manage Organizations (`views/admin/organizations/index.php`, no menu link)

- **Website:**
  - Title "Manage Organizations", subtitle "Add, edit, or deactivate student organizations."
  - Toolbar: "Search name, type or adviser…", All types, Any / Has / No adviser, All statuses,
    the count, **+ Add Organization**.
  - Cards: name, type (or "No type set"), badge, Adviser, Members, Activity requests, Edit / Deactivate.
  - Modal: Organization Name, Type (optional), Adviser (optional).
- **App:** `CatalogScreen.kt` (`CatalogKind.Organizations`), no menu link either. No Members or
  Activity requests counts.

### Venues (`views/admin/venues/index.php`)

- **Website:**
  - Title "Venues", subtitle "The rooms and places of each campus. Requesters pick from this list…".
  - **+ Add venue**, then the table: Venue, Campus, Capacity, Order, Requests, Status (Shown/Hidden),
    **Edit / Hide**. The note "Venues are never deleted…" sits below.
  - Modal: Venue name ("e.g. AVR 1, Gymnasium"), Campus, Capacity (people, optional), Order on the form.
- **App:** `CatalogScreen.kt` (`CatalogKind.Venues`), with the rows as cards. The app adds a Campus
  filter when there's more than one campus.

### Activity Types (`views/admin/activity-types/index.php`)

- **Website:**
  - Title "Activity Types", subtitle "The types offered on the request form. The category decides where a request is counted in Reports…".
  - **+ Add type**, then the table: Order, Type, Category, Needs end date, Requests, Status,
    **Edit / Hide**. The note "Types are never deleted…" sits below.
  - Modal: Type name, Category (for Reports), Order on the form, "Multi-day (requires an end date)".
- **App:** `CatalogScreen.kt` (`CatalogKind.ActivityTypes`), with the rows as cards.

### Calendar & Holidays (`views/admin/holidays/index.php`)

- **Website:**
  - Title "Calendar & Holidays", subtitle "Philippine holidays from Google Calendar, plus OSAS closed dates…".
  - **Holiday source:** the booking rule, the "Show Philippine holidays" switch, "Google holiday feed
    (.ics link)", "Last synced …", **Sync now**, **Save settings**.
  - **Add a date:** "Date range (several days)", Date / To, Name ("e.g. Semestral break"), Type, **Add date**.
  - **Holidays in <year>:** year links, then Date, Name (Hidden), Type (a picker with a colour dot),
    Source (Google / OSAS, "type set by OSAS"), **Show / Hide / Remove**.
- **App:** `HolidaysScreen` in `ui/admin/SystemScreens.kt` (More > Holidays). The same three cards;
  the table rows are cards.

### Notices & Update Log (`views/admin/notices/index.php`)

- **Website:**
  - Title "Notices & Update Log", subtitle "Post system updates, maintenance windows and office notices…".
  - **Post a notice / Edit notice** form on top: Title, Message, Type, Who sees it, Version, Show until,
    Pin to the top, Published, and "Show as new to everyone again" when editing.
  - **All notices:** Posted, Title (Pinned), Type, Audience, Status (Shown / Draft / Expired), Seen by,
    **Edit / Delete**.
- **App:** `NoticesAdminScreen` in `SystemScreens.kt` (More > Post Notices). Edit scrolls up and
  fills the form.

### System Settings (`views/admin/settings/index.php`)

- **Website:**
  - Title "System Settings", subtitle "Configure system-wide rules used throughout ReserveOSAS."
  - Link cards: Activity types, Venues, Calendar & holidays, Notices & update log.
  - **Backup & maintenance:** Database backup (.sql), Uploaded documents (.zip), "Clean up old data now" (**Run now**).
  - Setting groups with number fields and units: Request rules; Approvals & wet signatures; QR codes;
    File uploads; Lists & display; Data retention; Sign-in & sessions; Other.
  - "Changes apply right away…" and **Save Settings**.
- **App:** `SettingsAdminScreen` in `SystemScreens.kt` and `admin/SystemAdminViewModel.kt`.
  - **Backups stay on the website:** the app opens the website for the downloads.
  - The link cards don't show the website's "n type(s)" / "n venue(s)" counts.

---

## 8. Website pages not in the app (yet)

| Website page | Why |
| --- | --- |
| User Guide (`views/guide`) | Not built yet. |
| Adviser's Activities list | The app's My Requests already includes requests that name the adviser. |
| Print request form / print report | Printing stays on the website; the app downloads the request form PDF. |
| Landing page, Register, Forgot / Reset password | Public pages; the app links to them in the browser. |
| Error pages (403, 404, 500) | The app shows the API's error message in its own alert box instead. |

## 9. To do

- **Feedback button** on the website and in the app, opening a Google Form for improvements,
  experience and bugs (needs the form's link). See PROJECT_CONTEXT.md, "To do (after Phase 2)".
