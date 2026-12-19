# ReserveOSAS: project context

Read this first. It describes the whole project (website + Android app), what is already done,
how the team works, and what comes next. Keep it up to date when something here changes.

## What ReserveOSAS is

A system for the University (UCC) Office of Student Affairs and Services (OSAS) to receive, review and
approve student activity requests:

1. A requester files an activity request (date, venue, details) with scanned PDF documents.
2. OSAS checks each document, then **pre-approves** or declines it.
3. The requester prints the request form, gets it wet-signed, and uploads the scan.
4. OSAS accepts the scan: the activity is **approved** and gets a **QR code**.
5. Guards scan the QR code at the venue to check the activity is authorized.

Also: reschedule requests, cancellations, drafts, notifications, notices, holidays/closed dates,
reports, and a Super Admin area (users, campuses, venues, activity types, settings, audit log).

- **SE1** (done): the website, PHP/MySQL.
- **SE2** (now): the Android app, built in Android Studio, covering **all roles with full parity**.

## Repositories and folders

| What | GitHub | Folder on the lead's PC |
| --- | --- | --- |
| Website + API (PHP) | https://github.com/Leanyrerueon/ReserveOSAS-Website | `C:\xampp\htdocs\ReserveOSAS-Website` (code in `htdocs\`) |
| Android app (Kotlin) | ReserveOSAS-Android (this repository) | `C:\Users\Lean\OneDrive\Desktop\KOTLIN\ReserveOSAS-Android` |

The API contract is **`htdocs/docs/API.md` in the website repository**. It is the single source of
truth for endpoints, fields and errors. Don't copy it here; link to it. If the app needs something
the API doesn't offer, change the website repository (and API.md) first.

## Live system

| | Address |
| --- | --- |
| Website | https://bscs-projects.com/ucc-reserveosas/ (the app itself is under `/public/`) |
| API base URL | `https://bscs-projects.com/ucc-reserveosas/public/api/v1/` |
| Health check | `GET` the base URL: `"ready": true` means the API is up |

Hosting: the class's shared Hostinger account, site in a sub-folder (`ucc-reserveosas`).
Deployed by FTP (WinSCP). The old InfinityFree site redirects everything to Hostinger.

## Android app: decisions and setup

- **Language:** Kotlin. **UI:** Jetpack Compose. **IDE:** Android Studio.
- **Package:** `com.ucc.reserveosas`. **Min SDK:** 26 (Android 8.0). Build files: Kotlin DSL.
- **Networking:** Retrofit 3.0.0 + Gson converter, OkHttp 4.12.0 (versions in `gradle/libs.versions.toml`).
- **Staying signed in:** DataStore Preferences 1.1.7; the token and the last known user are encrypted
  with an AES-GCM key in the Android Keystore (no extra security library).
- **Navigation:** a small back stack of our own (`nav/Navigator.kt`, a `Destination` per screen),
  no navigation library. `MainActivity` shows sign-in / forced password change from `SessionState`,
  then the top of the stack. To add a screen: add a `Destination`, a branch in `ReserveApp`, and
  set `opens` on its Home item.
- **Documents:** PDFs are downloaded with the token into the cache (`documents/`) and opened in
  the phone's PDF viewer through a FileProvider (`res/xml/file_paths.xml`); cleared on sign-out.
- **Forms:** no ExposedDropdownMenuBox (its API keeps changing); `DropdownField` uses the stable
  `DropdownMenu`. PDFs are picked with the system file picker (`OpenDocument`), no storage permission.
- **QR scanner:** Google's code scanner (`play-services-code-scanner`): Play services shows the camera
  screen, so there is no camera permission or camera code. Phones without Play services type the code.
- **PHP empty maps:** PHP sends an empty map as `[]`, not `{}`. Any map field that can be empty is typed
  `JsonElement` and read with a helper (`topTypes`, `countMap()`, `labelMap()`), or Gson fails the whole answer.
- **JVM setter clash:** don't name a function `setX(...)` when the class has a `var x`: Kotlin already
  makes a `setX` for it and the build fails with "Platform declaration clash".
- **Push (screen 10):** Firebase Cloud Messaging without the google-services Gradle plugin (a risk with
  AGP 9): `app/build.gradle.kts` reads `app/google-services.json` (never committed) into the string
  resources Firebase looks for. Without the file the app builds and push is off. Code in `push/`.
  The server pushes only to devices whose API sign-in is still valid.
- **No icon library:** Material 3 no longer ships the icons; buttons use text ("Show", "Hide").
- **Theme:** the website's colours (`#16332a` green, `#f8f4ea` cream), dynamic colour off.

### Code layout (`app/src/main/java/com/ucc/reserveosas/`)

| File | What it does |
| --- | --- |
| `ReserveApi.kt` | Endpoints (`ReserveApi`), `Api` (base URL, token, OkHttp), `apiCall { … }` → `Outcome.Ok(data)` / `Outcome.Fail(status, code, message)`. `Fail.sessionEnded` = 401 except wrong password → back to sign-in |
| `model/Models.kt` | JSON classes (field names = JSON keys). Kept by R8 (`keepRules/rules.keep`) |
| `session/TokenStore.kt` | Saves, loads and clears the encrypted sign-in |
| `session/SessionViewModel.kt` | Sign in, restore on start (`GET me`), refresh on resume (max every 30 s), change password, sign out |
| `session/PasswordRules.kt` | Copy of the website's password rules (`AuthController::PASSWORD_RULES`), for the live checklist |
| `ui/auth/` | Sign-in and change-password screens |
| `ui/home/` | Home; `HomeMenu.kt` lists what each role sees, with the screen number that builds it |
| `ui/components/Common.kt` | Password field, button with spinner, message box |
| `nav/Navigator.kt` | `Destination`s and the back stack |
| `requests/RequestsViewModel.kt` | Requests list (search, status filter, paging) and details, opening documents, endorsing; requester actions: cancel, printable form, signed-form upload, withdraw reschedule; OSAS review actions: verify documents, pre-approve, decline, accept/return scan, revoke, cancel |
| `requests/DocumentFiles.kt` | Downloads a PDF (token sent to the API host only) and opens it |
| `ui/requests/` | List and details screens; `RequestFormat.kt` = the website's labels, dates and badge colours |
| `newrequest/NewRequestViewModel.kt` | New Request form (fields, checks like the website's, PDFs, submit), save/open/delete drafts, edit and resubmit a declined request |
| `newrequest/PickedPdf.kt` | Copies a chosen PDF into the cache, checks it is a real PDF within the size limit |
| `ui/newrequest/` | New Request and Drafts screens |
| `ui/components/FormFields.kt` | Dropdown field, date picker field (allowed range), time field (hour : minute AM/PM, 15-minute steps) |
| `reschedule/RescheduleViewModel.kt` | Reschedules list (eligible, pending, withdraw) and the reschedule form |
| `ui/reschedule/` | Reschedules and Reschedule form screens |
| `notifications/NotificationsViewModel.kt` | Notifications (paging, read, delete), recycle bin (restore, purge), Updates & Notices; unread counts feed the Home badges |
| `notifications/NotificationFormat.kt` | The website's NotificationPresenter: colour, date groups, "when" text, the request a notification names |
| `ui/notifications/` | Notifications, Recycle bin and Updates & Notices screens |
| `qr/QrViewModel.kt` | QR check: Google's code scanner, reads the code from the QR link, `GET qr/verify` |
| `ui/qr/QrScannerScreen.kt` | Scanner screen (big Authorized / Not Authorized / Expired result, code typed by hand as a fallback); from Home (OSAS) and from the sign-in screen (guards, no account) |
| `review/ReviewViewModel.kt` | OSAS Manage Requests: To review / For signing / Reschedules tabs, campus filter (Super Admin), reason lists, reschedule decisions, Home badge counts; bulk cancel (preview, select, cancel) |
| `ui/review/` | Queue and Bulk cancel screens; `ReasonDialog` (reason list + details, "Others" needs details) and the cancel dialog. Office filing reuses the New Request form (`office` mode in NewRequestViewModel) |
| `reports/ReportsViewModel.kt` | Monthly report (month, campus filter for the Super Admin), CSV export |
| `ui/reports/ReportsScreen.kt` | Report: totals and approval rate, counts by status, top activity types (plain bars, no chart library), the month's requests with a status filter, CSV share |
| `admin/UsersViewModel.kt` | Super Admin users: search and filters (role, campus, status), add, edit, activate/deactivate, reset password; temporary password shown once |
| `ui/admin/UsersScreens.kt` | Users list, add/edit form, temporary-password dialog with Copy |
| `admin/CatalogViewModel.kt` | Super Admin campuses, organizations, venues, activity types: lists, add/edit, on/off (`CatalogKind` per page; changes go through `POST admin/{action}`) |
| `ui/admin/CatalogScreen.kt` | One screen for the four pages, with an add/edit dialog per page |
| `admin/SystemAdminViewModel.kt` | Super Admin notices (post, edit, delete), holidays (per year, add, re-type, hide/remove, restore, feed settings, sync), system settings and the data clean-up, audit log (filters, paging) |
| `ui/admin/SystemScreens.kt` | Post notices, Holidays, System settings and Audit log screens |
| `calendar/CalendarViewModel.kt` | Activity calendar by month (GET calendar/events, website format read as raw JSON), campus filter for advisers and the Super Admin |
| `ui/calendar/CalendarScreen.kt` | Month grid (status dots, blocking holidays tinted), legend, the selected day's holiday and activities |
| `profile/ProfileViewModel.kt` | Name, email (with current password), profile picture upload/remove (not for OSAS) |
| `ui/profile/ProfileScreen.kt` | My profile; `Avatar` (picture or initials, address rebuilt from the app's own server address) |
| `push/Push.kt` | Push: channel, register/unregister this phone's token, show a notification (tap opens the request it names, or Notifications) |
| `push/ReserveMessagingService.kt` | Firebase service: new tokens, messages while the app is open |
| `ui/components/Terms.kt` | Terms of Agreement block (server text from form-options, built-in copy as fallback) |
| `ui/components/RemoteImage.kt` | Loads a server image (QR code) without an image library |
| `MainActivity.kt` | Chooses the screen from the session state and the back stack; calls `refresh()` in `onResume`; resets the stack and requests data on sign-out |

Screens call the API only through `apiCall`, and show `Outcome.Fail.message` as is.
- Setup guide for team members (GitHub, Android Studio, emulator/phone, first run):
  https://claude.ai/artifact/Rq2HQb6Fg9DNcvXduPwhBc

### Build gotcha (already fixed, keep it)

`gradle.properties` has `org.gradle.java.installations.auto-detect=false`. Without it Gradle picked
the Java runtime inside VS Code's Java extension, which has no `jlink`, and the build failed with
"jlink executable ... does not exist". If a member still gets that error: remove a `JAVA_HOME`
that points into `.vscode\extensions`, restart Android Studio, run `.\gradlew --stop`, sync again.

It came back in December 2026 with `JAVA_HOME` set correctly: VS Code's Java extension (1.59.0
bundles Java 25, the version this project asks for) had opened the project folder and started its
own Gradle background process (daemon) with its own Java, and Android Studio reused it. Fix: close
VS Code, run `.\gradlew --stop` (or end the leftover Java processes in Task Manager), then sync.
To avoid it, run git from Android Studio's terminal, or don't keep this folder open in VS Code while building.

## How the API works (summary; details in API.md)

- **Sign-in:** `POST auth/login` `{email, password, device_name}` returns a `token` (30 days).
  Send it on every call as `Authorization: Bearer <token>`. `POST auth/logout` ends it.
  `POST auth/change-password` returns a **new** token and signs out other devices.
- **Every answer:** `{"ok": true, "data": {...}}` or `{"ok": false, "error": {"code", "message"}}`.
  Show `error.message` to the user as is (same wording as the website).
- **Status codes:** 401 sign in again · 403 not allowed / email not verified / must change password ·
  404 not found (or not yours) · 409 status changed meanwhile, refresh · 422 invalid input ·
  429 too many tries · 503 API not ready.
- **Uploads** (requests, signed form, drafts, profile photo) are `multipart/form-data`;
  PDFs go in `documents[<key>]`, keys from `GET form-options`.
- **Permissions:** `GET requests/show` returns `permissions` (cancel, resubmit, reschedule,
  upload_signed_form, and OSAS actions): use them to show or hide buttons.
- **Push notifications:** every in-app notification is also pushed (FCM) to the user's signed-in
  phones. Badges still come from `unread_notifications` / `unread_notices` in `GET me`, read when
  the app opens or resumes. Server setup: `migration_2026_12_push.sql`, `FCM_PROJECT_ID` and
  `FCM_CREDENTIALS` in the hosting `.env`, the service-account key in `storage/` (never committed).
  Push problems are logged in `storage/logs/php-errors.log` as "PushService".

## Roles

| Role key | Shown as | Can do |
| --- | --- | --- |
| `student_rep`, `organizer`, `institutional` | Requester | file, track, reschedule, cancel, resubmit their own requests |
| `faculty_adviser` | Faculty Adviser | same as requesters, plus view and endorse requests that name them |
| `osas_staff` | Admin (OSAS) | review queue and every review action, own campus only |
| `osas_admin` | Super Admin | everything, every campus, plus the admin pages |

## Screen plan

| # | Screen | Who | Main endpoints | Status |
| --- | --- | --- | --- | --- |
| 0 | API test screen | dev | `auth/login`, `me` | replaced by screen 1 |
| 1 | Sign in, stay signed in (DataStore), change password, home by role | everyone | `auth/*`, `me` | done (tested on a phone) |
| 2 | Requests list and details, open PDFs, adviser endorsement (OSAS: browse all) | everyone | `requests`, `requests/show`, `documents/download`, `requests/endorse` | done (tested on a phone) |
| 3 | New request with PDFs, drafts | requesters | `form-options`, `requests`, `drafts` | done (tested on a phone) |
| 4 | Signed form upload, reschedule, cancel, resubmit | requesters | `requests/signed-form`, `reschedules`, `requests/cancel`, `requests/resubmit`, `requests/print` | done (tested on a phone) |
| 5 | Notifications (with recycle bin) and notices | everyone | `notifications/*`, `notices` | done (tested on a phone) |
| 6 | QR scanner | guards, OSAS | `qr/verify` (no sign-in) | done (tested on a phone) |
| 7 | Review queue and actions | OSAS staff | `review/*` (incl. office requests, bulk cancel) | done (tested on a phone) |
| 8 | Reports, Super Admin pages | OSAS, Super Admin | `reports`, `admin/*` | 8a reports done (tested on a phone); 8b users done (tested on a phone); 8c campuses/organizations/venues/activity types done (tested on a phone); 8d notices/holidays/settings/audit log done (tested on a phone). Backups stay on the website |
| 9 | Calendar, profile | everyone | `calendar/events`, `profile/*` | done (tested on a phone) |
| 10 | Push notifications (FCM) | everyone | `devices/register`, `devices/unregister` | done (tested on a phone) |

## Phase 2 (after the screens): match the website's mobile layout  **(done)**

Make each Android screen look and flow like the website's mobile view (same sections, order, labels,
colours and badges), screen by screen. Reference: the website's own files (no screenshots), mainly
`public/assets/css/mobile.css` (phone layout below 768px), `theme.css`, `components.css` and
`views/layouts/sidebar-header.php` (top bar, drawer, bottom tab bar).

| Step | What | Status |
| --- | --- | --- |
| 2a | Shared look: website colours (light and dark), Inter font, website icons, buttons, cards, badges, alerts, page heading | done |
| 2b | App shell like the website on phones: green top bar, bottom tab bar, slide-out menu (with the Light/Dark switch and Log out); sign-in like the website's login card; Home = the website's Dashboard (new API `GET dashboard`) | done |
| 2c | Requests list like the website: requesters get My Requests with "Open requests" (drafts, pending, active, reschedule) and "All requests" tabs; advisers and OSAS the Activities list (stat tiles, search, status/date/campus filters, date-leaf rows). Request details like the website's page: hero, Details card, Attachments checklist, request form and signed form, Timeline, QR verification. New API `GET requests/open`; `GET requests` gained `group`, `campus` and `stats`; `requests/show` more Details fields and `requirements` | done |
| 2d | New Request in the website's phone order (calendar date picker, attachments, details, off-campus card, "Review your request" dialog); Reschedule form the same way ("Pick a New Date", "Reschedule Details", review dialog). Date pickers show bookings and holidays and block regular holidays and closed dates (`ui/calendar/DatePickerCalendar.kt`, data from `calendar/CalendarSource.kt`) | done |
| 2e | Notifications as the website's one page with tabs (Notifications, Updates & Notices, Recycle bin; All/Unread and type chips); Activity Schedule calendar like the website's widget (shared day cells with the date picker, holiday legend, day panel); My Profile with the summary card and the "Account settings" card | done |
| 2f | OSAS pages, in three parts. **2f-1** Manage Requests like the website (Activity Requests / Reschedule Requests tabs, For review / Awaiting signatures, filters, table rows as cards with Pre-approve, Reject, Documents not ready, Mark as signed, Return scan, Revoke; Bulk Cancel wording): done. **2f-2** Reports like the website (Monthly Summary / Audit Logs tabs for the Super Admin, month and campus fields, Export CSV, letterhead, four headline cards, Most requested activity types chart with Combo / Line / Bar, Curricular vs Non-Academic, Activities for the month with Status / Category / Activity type filters, Requests by status with "Show N more statuses"; every number filters the list): done. Print stays on the website. **2f-3** Super Admin pages, in three parts: **3a** User Management (toolbar, pager, cards with Edit / Reset Password / Deactivate, the Add/Edit User form) and Audit Logs (as a Reports tab, filters, pager, entry cards), with the shared admin card pieces in `ui/admin/AdminParts.kt`: done. **3b** Manage Campuses (green cover cards), Manage Organizations (type / adviser / status filters), Venues and Activity Types (table rows as cards with Order, Requests, Shown/Hidden), website dialogs and confirm wording: written. The API's catalog lists have no Users / Members / Activity requests counts, so those card rows are left out (Manage Organizations stays out of the menu, as on the website). **3c** Calendar & Holidays (Holiday source, Add a date, Holidays in <year> with the type picker and Show / Hide / Remove), Notices & Update Log (form on top, All notices cards), System Settings (link cards, Backup & maintenance, grouped number fields with units and one Save Settings; backups stay on the website): done | done |
| 2g | `docs/MOBILE_VIEW.md`: a compiled description of every website page's mobile view (layout, sections, labels) and the matching app screen, for future reference | done |

### After Phase 2

| Step | What | Status |
| --- | --- | --- |
| History | The website's History page (`GET history`, new in the API): staff tabs with counts, search, Previous / Next pages, decided requests as cards. Menu: Workspace > History, every role. | written |
| User Guide | The website's User Guide page | next |

### To do (after Phase 2)

- **Feedback button (website and app):** a button that opens a Google Form where users report
  improvements, their experience, and bugs. Needed first: the form's link (from the team).
  Website: a link in the menu or footer for every role. App: the same link, opened in the browser.

**Reference:** [`docs/MOBILE_VIEW.md`](docs/MOBILE_VIEW.md) describes every website page's phone
layout and the app screen that matches it. Update it whenever a page changes on either side.

How 2a works (keep using it):
- Colours: `ui/theme/Color.kt` and `Theme.kt` hold the website's palette; website colours with no
  Material slot (top bar, muted text, borders, danger) are `MaterialTheme.webColors.*`.
- Font: Inter, one variable font file `app/src/main/res/font/inter_variable.ttf` (Google Fonts, OFL).
- Icons: `ui/components/AppIcons.kt` holds the website's own SVG icons (`Icon(AppIcons.Bell, …)`).
- Buttons and cards: screens import `Button`, `OutlinedButton`, `DangerButton` and `Card` from
  `ui.components` (`WebStyle.kt`), not from `androidx.compose.material3`.
- Badges: `Tone` / `Badge` in `ui/requests/RequestFormat.kt` use the website's `.badge-*` colours.

How 2b works:
- `ui/shell/AppShell.kt` draws the top bar, tab bar and menu around every signed-in screen.
  The menu items and tabs per role are in `ui/home/HomeMenu.kt` (`AppMenu`), copied from
  `$workspaceMenu`, `$supportMenu` and `$mobileTabs` in the website's `sidebar-header.php`;
  app-only pages (drafts, QR scanner, holidays, audit log...) are under "More".
- Tabs and menu items call `Navigator.openRoot()` (Home + that page). Those pages have no back
  arrow (`LocalShowBack`), like the website; screens opened from them keep it.
- Not in the app yet (website menu items): User Guide, and the adviser's separate
  "Activities" list (the app's My Requests already includes requests that name the adviser).

How 2d works:
- `AvailabilityCalendar` is the website's calendar picker (calendar.js "dots" mode with
  blockHolidays): dots for bookings, tinted holidays, closed days hatched and not pickable, days
  outside the lead time and the furthest month greyed. `CalendarDateField` opens it in a dialog
  (end dates, reschedule end dates). Months are kept 5 minutes in `CalendarSource`.
- Form pieces shared by the forms: `ui/components/FormPanel.kt` (`FormPanel`, `LabeledField`,
  `FormHint`, `TimeRangeSummary`).

## Team workflow

- **Git identity:** commits are made by the user in their own terminal (VS Code / Android Studio)
  under their own GitHub account. The assistant edits files but does not commit or push, and
  commit messages carry **no** "Co-Authored-By" or session lines.
- Branches per feature (`feature/<screen>`), merged into `main` through pull requests.
- **Never commit:** `local.properties`, `build/`, `.gradle/`, `.kotlin/`, `.idea/`, keystores
  (`*.jks`, `*.keystore`) and their passwords, real account emails or passwords,
  `google-services.json`. The API base URL is not secret.
- Test with **test accounts** only, typed into the app at run time.
- On the lead's second PC the assistant has file access but no shell: the user runs git and Gradle.
- Another PC (`C:\Users\Johnlean\Desktop\KOTLIN\ReserveOSAS-Android`): the assistant has a
  Linux shell on the folders (no Android SDK, so no builds; git there doesn't see Windows'
  `core.autocrlf`, so use `git -c core.autocrlf=true status`). Still only the user commits.

## Website side: things to know before changing it

- PHP 8.2, no framework; routes in `htdocs/routes/web.php`; API controllers `htdocs/app/controllers/Api*.php`.
- Many API actions reuse the website's own form actions through `WebFlow::redirect()` /
  `ApiBridge`, so the website and the app always follow the same rules.
- Hostinger's firewall blocks SQL sent through the web database tool (Adminer); database changes
  are applied with migration files (`htdocs/database/migrations/`).
- Website files are uploaded to Hostinger by FTP after each change; there is no automatic deploy.
- Upload `vendor/` **whole** (about 540 files, 12 MB) whenever it changes: a partial copy broke the
  request-form PDF on Hostinger ("Class Dompdf\Options not found") while every other page worked.
- Server errors (a 500, "Something went wrong") are logged to `storage/logs/php-errors.log` on the
  host (set in `config/errors.php`; `storage/` is blocked from the web). Download it with WinSCP and
  read the newest "Uncaught" / "Fatal" line.
