# TaleemERP Mobile — Phase 0: Audit and Technical Plan

*10 December 2026 · Status: **waiting for approval** (no app code written yet)*

This covers two Android apps that share one codebase in this repository:

1. **TaleemERP**: the main app for owners/admins, teachers, parents and students. It is a real native app, not the website inside a WebView.
2. **TaleemERP SMS Gateway**: turns a school's Android phone into an SMS sender using its own SIM card(s). It detects the phone and its SIMs automatically.

Both apps talk to the **existing TaleemERP backend** (`starterpk680-lab/TaleemERP`). They share the same database, accounts, permissions and business rules. There is no second database.

---

## 1. Decisions I need you to approve

| # | Decision | My recommendation | Why |
|---|---|---|---|
| D1 | App technology | **Native Android: Kotlin + Jetpack Compose** | Fastest on low-end phones, smallest download, full control of offline storage, background work, notifications and SIM/SMS APIs (needed for the gateway). React Native or Flutter would add 10–25 MB and a JavaScript/Dart layer. Trade-off: an iPhone app later is separate work (Kotlin Multiplatform can share the logic then). |
| D2 | App sign-in | **Laravel Sanctum device tokens** (one token per phone, revocable) | The website uses browser sessions; phones need tokens. Sanctum is Laravel's official package and needs nothing extra on Hostinger. |
| D3 | New school features needed by the app | Build **Diary** and **Homework submissions** in the backend, usable from **both website and app** | They do not exist today (details in §3). The website gets the same screens, so both stay identical. |
| D4 | Push notifications | **Firebase Cloud Messaging (free)**, sent from PHP | Works when the app is closed. No paid service or server software needed. |
| D5 | Reminder defaults | Instant on publish, **8:00 PM**, **6:00 AM** (school's time zone), changeable per school and per class | As you described. |
| D6 | Distribution | Main app: **Google Play**. SMS Gateway: **APK download from your website** | Google Play does not allow background SMS-sending apps (SEND_SMS is a restricted permission). Putting SMS in the main app would get the whole app rejected. |
| D7 | Minimum Android | Main app **Android 6.0 (API 23)**; Gateway **Android 5.0 (API 21)** | Covers almost all phones in use in Pakistan; old spare phones can be gateways. |
| D8 | Parent with children in two different schools | The app lets a parent **add a second school account** and switch between them | Accounts belong to one school on the backend (strict school isolation). The app joins them on the phone, never on the server. |

---

## 2. What exists today: audit of the TaleemERP backend

**Stack:**
- Laravel 13 (PHP 8.3), MariaDB, Inertia + React on the website.
- Hosted on Hostinger shared hosting.
- **No** `proc_open`, Redis, WebSockets, Docker or long-running workers.
- Background jobs run through a database queue that the cron (every minute) drains.
- Installed PHP extensions include `gd`, `exif`, `openssl` and `curl`, so image thumbnails and the Firebase signing step can be done in plain PHP.

**Multi-school safety (reused as is):**
- Every row belongs to an institution, and many to a branch.
- `TenantContext` and `BelongsToTenant`/`BelongsToBranch` scopes filter all queries automatically.
- Validation uses `TenantRules::exists`.
- The school is **always taken from the signed-in user, never from the request**, and the API keeps this rule.

**Accounts and roles:**
- One `users` table with types: super admin, staff, student, parent.
- Owners have every permission of their plan's modules.
- Staff get permissions from roles: Principal, Vice Principal, Accountant, Admission Officer, Teacher, Class Teacher, Exam Controller, HR Manager, Librarian, Receptionist.
- Parents and students get `portal.access` only.
- Module access depends on the plan (`module:` middleware), and the subscription gate locks expired schools.
- Sign-in already accepts email, username, mobile (03… / +92…) or CNIC/B-Form.

**Parents and children:**
- `guardians` are linked to students. One parent login sees all their children in that school.
- `PortalService::children()` / `child()` already prevent seeing someone else's child (returns 404).

**Existing JSON endpoints:** only a few, built for the website's own widgets:
- student search for fee collection;
- fee-generation progress;
- marks entry autosave;
- notifications bell;
- SMS delivery webhook;
- iCal calendar feed;
- health check.

There is **no public/mobile API yet**. Everything else is server-rendered Inertia pages.

### Feature-by-feature

| Area | What the backend has | Reusable service | What the app needs |
|---|---|---|---|
| Sign-in | Session login, 4 login types, throttling, forced first password change | `LoginRequest`, `TenantLoginController` logic | Token API (new), school finder (new) |
| Dashboard (staff) | Role-aware widgets: today's schedule, my work, fees, notices, events | `DashboardController::roleWidgets` | Extract into a service and return compact JSON |
| Parent portal | Family summary, timetable, attendance and missed periods, homework, results, report card, fees and receipts, notices | `PortalService`, `PortalController` | JSON versions (new controllers, same queries) |
| Students | Full CRUD, guardians, documents, promotion, ID cards | `AdmissionService` etc. | Read + key actions |
| Attendance | Daily and period modes, lock after submit, late/leave, absence SMS | `AttendanceService`, `PeriodAttendanceService` | Mark/save API with offline queue |
| Homework | Teacher posts homework (class/section/subject, attachments, due date). Teacher ticks done/late/not done per student. Portal shows it to parents. | `HomeworkController` (logic in the controller) | **Missing:** parent/student submissions, review/return, submission types, drafts/scheduling, reminders → new |
| Diary / classwork | **Does not exist** | — | **New module** |
| Exams | Exams, papers, marks entry, results, report cards, question papers | `ExamService`, `ResultController::render` | Schedules, marks entry, results |
| Fees | Invoices, payments, receipts, concessions, defaulters | `InvoiceService`, `PaymentService` | View, collect (admin), parent fee status |
| HR / payroll | Staff, salary, payroll, staff leave | `SalaryService` etc. | Phase 7 (read-mostly) |
| Communication | Notices, SMS/WhatsApp via drivers, in-app notifications (`user_notifications`) | `NotificationService`, `MessagingService` | Push delivery (new), deep-link data (small change) |
| Files | Private storage, permission-checked `/files/{uuid}` | `FileStorage` | Upload API, thumbnails, signed short-lived URLs |
| Student leave | **Not present** (staff leave only) | — | Optional later (parent applies for leave) |
| Chat | **Not present** | — | Notices + optional teacher↔parent messages (push + polling, no WebSockets) |

---

## 3. Backend work needed in the TaleemERP repository

All of it is added next to the website without changing how the website works. The existing 244 tests guard against breaking anything.

**3.1 API foundation**
- `laravel/sanctum`, with routes under `/api/v1`.
- Middleware chain: `auth:sanctum` → tenant from the token's user → `subscription` → `module:` → `permission:`. These are the same permission names as the website.
- JSON Resources keep responses compact (summary vs detail).
- Pagination by cursor.
- `ETag` / `304 Not Modified` responses.
- gzip compression.
- Throttling per token.
- **Idempotency:** every write from the app carries an `Idempotency-Key` (a UUID made on the phone). The server stores it for 7 days, so a retried request on a bad connection never creates a duplicate homework, payment or submission.
- **Logic stays in services:** where logic currently lives inside a website controller (e.g. homework, dashboard widgets), it moves into a service that both the website and the API call. The behaviour stays identical.

**3.2 New and extended features (website and app together)**
- **Diary (daily classwork):**
  - an entry per class/section/subject/date, with text and attachments;
  - draft or published, with optional scheduled publish time.
- **Homework v2:**
  - submission type: none (notebook check) / text / photo / document / multiple;
  - optional "selected students only";
  - drafts and scheduled publishing.
- **Submissions:**
  - one per student, with history;
  - statuses: *Not submitted → Submitted → Reviewed → Returned for correction → Resubmitted → Completed*;
  - teacher feedback;
  - resubmission when the teacher allows it.
  - Notification status is stored **separately** from submission status.
- **Teacher view (website and app):** totals for assigned, not submitted, submitted, reviewed, returned and completed.
- **Reminder settings:**
  - per school: evening time, morning time, on/off;
  - optional per-class overrides;
  - holidays are skipped automatically (uses the existing Calendar *Holiday* events).
- **Device registry and push log:**
  - `devices`: user, FCM token, platform, app version, last seen;
  - `push_messages`: idempotent key, status, attempts, last error.
- **Notification preferences:** per category. Essential/security categories cannot be turned off.
- **Deep links:** `user_notifications` gets a `data` JSON column (screen and ids), so tapping a notification opens the exact homework, result or receipt.

**3.3 SMS gateway backend**
- A new driver `taleem_gateway`, next to the existing HTTP and third-party Android gateway drivers.
- `sms_devices`: paired phone, model, Android version, SIMs (carrier, slot), battery, signal, last seen, per-SIM daily limit.
- **Pairing:** SMS settings → "Add Android phone" shows a QR code (server address + one-time code, valid 10 minutes).
- **Pull API:** the phone fetches queued messages (claimed with a lease, so two phones never send the same SMS) and reports sent/delivered/failed.

---

## 4. How sign-in works in the app

1. **First launch: "Find your school".**
   - The user types the school name and sees name + logo + city only.
   - Search is rate limited and only lists active schools.
   - A school can also share a link or QR code that opens the app with the school already chosen.
2. **Sign in** with mobile number, CNIC, username or email, plus password, using the exact same rules as the website.
   - The first-time password change is handled inside the app.
3. **The server returns a Sanctum token** named after the device. The app stores it encrypted (Android Keystore).
   - Access lasts until sign-out or until the token is revoked.
   - Website → Account → "Signed-in devices" will list phones and allow sign-out.
   - Changing the password signs out all devices.
4. **Sign-out** deletes the token and removes the device's FCM token on the server, so the old phone stops getting notifications.

---

## 5. Push notifications

**Flow:**
- The app gets an FCM token after sign-in and registers it with `/api/v1/devices`.
- When a teacher publishes homework, the backend works out the students → parents (+ students with logins).
- It writes one in-app notification each, which keeps the website bell and the app identical.
- Then it sends FCM messages.

**"Instant" on shared hosting:**
- Sending happens right after the teacher's request finishes, using Laravel's `defer()`, which runs after the response.
- The teacher never waits, and the parent's phone is notified within seconds.
- Anything that fails is retried by the every-minute cron (up to 1 minute later).
- No Redis or worker process is needed.

**Firebase credentials:**
- The Firebase service-account key stays **only on the server**, outside the web folder.
- It is never in the APK or in Git.
- PHP signs a short-lived Google access token with `openssl` (cached 55 minutes) and calls the FCM HTTP v1 API with the normal HTTP client.

**Message content and behaviour:**
- Each message has: school name, child's name, title, short text, class/subject, time.
- It carries a deep link to the exact screen.
- Messages are grouped per child on the phone.
- A unique key prevents duplicates.
- Invalid tokens are removed automatically.

**Honest limits:**
- FCM "accepted" does not mean "seen". The app reports "opened", and only these statuses are stored: *queued → sent to Google → opened*.
- Some phone brands (Xiaomi, Oppo, Vivo, Infinix, Tecno) stop background apps aggressively. The app shows a one-time guide to allow notifications/battery for TaleemERP. Delivery can still be delayed on those phones when battery saver is on.

---

## 6. Evening and 6 AM reminders

- **Created at publish time:** when homework is published, the server creates reminder records for each student who still has to submit, e.g. *(homework 55, Ahmed, evening, 10 Dec 20:00)*.
  - Each record is **unique**, so a reminder can never be sent twice.
- **Cron sends due reminders:** the every-minute cron picks reminders that are due, then checks again just before sending.
- **Skipped or cancelled when:**
  - the student has submitted, or the work is reviewed or completed;
  - the homework was cancelled;
  - the school has turned reminders off;
  - it is a holiday;
  - the deadline already passed.
- **Deadline changes:** pending reminders are deleted and recalculated.
- **Submissions in between:** submitting cancels that child's remaining reminders immediately.
- **Several children:** one parent with several children pending gets one combined message ("2 homework pending: Ahmed – Maths, Sara – English"), with each child listed.
- **Time zone:** reminders use the school's time zone (Asia/Karachi by default).

---

## 7. Offline-first and 2G performance

**On the phone:**
- A local database (Room/SQLite) stores everything the user has seen: children, dashboard, homework, diary, attendance, results, notices, fees.
- **Screens open from the local copy instantly** and then refresh in the background.
- No blank screens: skeletons are shown only when nothing is stored yet.

**Sync:**
- Each list is fetched with `updated_since=<last sync time>`, so only changes travel.
- Unchanged data returns `304` with no body.
- Deleted items arrive as small "tombstones".

**Offline actions:**
- These are saved in an **outbox table**: attendance, homework/diary drafts, parent submissions with photos, marks.
- WorkManager uploads them when the internet returns, with retry and back-off.
- The idempotency key prevents duplicates.
- Each item shows *Waiting to sync / Syncing / Failed – retry*. Nothing is ever dropped silently.

**Conflicts:**
- The server's rules decide. For example, attendance locked after submission stays locked; the app shows the server's message and keeps the user's copy so nothing is lost.

**Data saver (on by default on 2G):**
- smaller thumbnails;
- attachments download only when tapped;
- background sync only every few hours.

**Images:** photos are compressed on the phone before upload (around 1600 px long side, JPEG ~75%, usually 150–300 KB instead of 3–5 MB). The server makes thumbnails with GD.

**Connection indicator:** Online / Connecting / Offline / Syncing / Sync failed.

**Targets** (measured and reported in Phase 10; I will not claim them before testing):

| Measure | Target |
|---|---|
| Cold start to cached dashboard on a low-end phone (2 GB RAM) | under 1.5 s |
| Dashboard refresh on 2G (~50 kbps, high latency) | under 3 s, data under 15 KB |
| Homework list page | under 10 KB gzip |
| Text submission on 2G | under 3 s; with one photo, under 20 s, with progress shown |
| Main app download size | under 10 MB |

---

## 8. Hostinger compatibility

Everything above runs on your current hosting:

| Need | How it runs on Hostinger |
|---|---|
| API | Normal PHP requests |
| Instant push | `defer()` after the response, with the cron as backup |
| Reminders | The existing every-minute cron |
| SMS gateway | Polling by the phone, plus an FCM "wake-up" ping |
| Chat-like updates | Push + polling |

There are **no WebSockets, Redis, workers, Docker or VPS**.

**New costs:** none required.
- Firebase FCM is free.
- Google Play has a one-time $25 developer fee.

**Load:**
- The API is lighter than the website pages: small JSON, cached by ETag.
- Background sync is spaced out, so shared-hosting limits (entry processes, CPU) are respected.
- The slow-page monitor added in Phase 12c will show any heavy endpoint.

---

## 9. SMS Gateway app: auto-detects the phone and SIMs

**Pairing (one minute):**
1. Install the APK from your website.
2. Open it and scan the QR code shown in TaleemERP → SMS settings → "Add Android phone". No typing of servers, usernames or passwords.

**Auto-detect:**
- On pairing and every few minutes, the app reports:
  - phone model and Android version;
  - **each SIM: slot, carrier (Jazz/Zong/Telenor/Ufone), number when the phone reveals it;**
  - battery, charging status and signal.
- The school sees this live on the SMS settings page ("Samsung A12 · SIM 1 Jazz · SIM 2 Zong · Online · Battery 82%").

**Sending:**
- The server queues messages as today.
- An FCM ping wakes the phone right away, and the phone also checks every few minutes as backup.
- It claims a batch and sends through the chosen SIM (or alternates SIMs).
- It reports *sent* and *delivered* using Android's delivery reports.

**Keeping going:**
- Runs as a foreground service with a small permanent notification ("TaleemERP Gateway: 12 sent today").
- Restarts after a reboot.
- Asks to be excluded from battery optimisation.

**Safety limits:**
- Spacing between messages, a per-SIM daily cap, and pause/resume.
- Android itself warns after about 30 SMS in 30 minutes. Mobile networks may block SIMs that send too much too fast, so limits are adjustable and clearly explained.

**Security:**
- Each phone has its own revocable device token, scoped to sending SMS only. It cannot read student data.
- The phone only receives the message text and number it must send.
- Removing the phone on the website stops it immediately.

**Works on:** Android 5 and newer, including dual SIM.

---

## 10. App technology and structure

```
taleem-mob/
  app/                 # TaleemERP main app
  gateway/             # TaleemERP SMS Gateway app
  core/
    network/           # API client (Retrofit + OkHttp: gzip, ETag cache, timeouts, retry, idempotency)
    database/          # Room database, outbox, sync engine
    designsystem/      # Theme (TaleemERP teal/green, light/dark/system), components, icons
    auth/              # Token storage (Keystore), school accounts
    notifications/     # FCM handling, channels, grouping, deep links
  docs/
  .github/workflows/   # Builds debug/release APKs on every push
```

**Libraries (all free and open source):**
- Kotlin, Jetpack Compose (Material 3), Navigation;
- Room;
- WorkManager;
- Retrofit/OkHttp, kotlinx.serialization;
- Coil (images);
- Firebase Messaging;
- CameraX/photo picker.

**Design:**
- TaleemERP colours, rounded cards, dark mode.
- Light native animations: screen transitions, bottom bar, pull-to-refresh, skeletons.
- No fake delays.
- Bottom navigation per role, exactly as in your brief, filtered by the user's real permissions from the server.

**Security:**
- Encrypted token storage.
- HTTPS only.
- No secrets in the APK.
- Release signing key kept outside Git (GitHub Actions secret).

---

## 11. How I can build and test from here (being honest)

- **My workspace is blocked from Android build servers:** Google's Android SDK and Maven repositories, and Gradle downloads.
- **So APKs are built by GitHub Actions** for this repository on every push (free for your account's limits). You download the APK from the Actions run or the Releases page.
- **What I test myself:**
  - unit tests and backend API tests (run in CI and here);
  - performance budgets: payload sizes, query counts.
- **What needs your phones:** real-phone checks on a low-end Android, notifications, the SIM gateway. I'll give a short checklist each phase.
- **Optional:** if you allow these domains for this workspace in claude.ai → Settings → Capabilities, I can also build here and catch build errors faster:
  - `dl.google.com`
  - `maven.google.com`
  - `repo1.maven.org`
  - `services.gradle.org`
  - `plugins.gradle.org`

---

## 12. Feature parity: website vs app

**Key:** ✅ in the app · 🔜 later phase (number) · 🌐 website only (documented, link opens the website)

| Module | Parent | Student | Teacher | Admin/Owner |
|---|---|---|---|---|
| Sign-in (all 4 ways), password change, devices | ✅ P1 | ✅ P1 | ✅ P1 | ✅ P1 |
| Dashboard | ✅ P2 | ✅ P7 | ✅ P6 | ✅ P7 |
| Children / child switcher (incl. second school) | ✅ P2 | — | — | — |
| Diary | ✅ view P2 | ✅ view P7 | ✅ create P6 | ✅ monitor P7 |
| Homework + submissions + review | ✅ P2–P3 | ✅ P7 | ✅ P3/P6 | ✅ monitor P7 |
| Reminders (evening/6 AM) | ✅ P5 | ✅ P5 | — | ✅ settings P5 |
| Push notifications | ✅ P4 | ✅ P4 | ✅ P4 | ✅ P4 |
| Attendance | ✅ view P2 | ✅ view P7 | ✅ mark P6 (offline) | ✅ P7 |
| Timetable | ✅ P2 | ✅ P7 | ✅ P6 | ✅ P7 |
| Exams, marks, results, report card PDF | ✅ results P2 | ✅ P7 | ✅ marks P6 | ✅ P7 |
| Fees: status, invoices, receipts | ✅ P2 | — | — | ✅ collect + reports P7 |
| Notices / announcements | ✅ P2 | ✅ P7 | ✅ P6 | ✅ create P7 |
| Students (profiles, admission) | — | — | ✅ view P6 | ✅ P7 (admission form P9) |
| Staff, payroll, leave | — | — | own leave 🔜 P9 | ✅ view P7, payroll 🔜 P9 |
| Reports hub | — | — | — | ✅ view P7, exports 🔜 P9 |
| Teacher↔parent messages | 🔜 P9 | — | 🔜 P9 | 🔜 P9 |
| Library, inventory, certificates, events | 🔜 P9 | 🔜 P9 | 🔜 P9 | 🔜 P9 |
| Settings, roles, subscription/billing, imports, Super Admin | — | — | — | 🌐 website |

---

## 13. Phase plan

This keeps your 0–11 numbering and adds the gateway. Every phase ends with tests, a report, a PR and a stop.

| Phase | Mobile repo (`taleem-mob`) | Backend repo (`TaleemERP`) |
|---|---|---|
| 0 | This audit ✔ | — |
| 1 | Project setup, CI APK builds, design system, navigation, school finder, sign-in, role layouts | Sanctum, `/api/v1` foundation, auth + school finder + "me/permissions" endpoints, signed-in devices page |
| 2 | Parent app: children, dashboard, diary/homework viewing, attendance, results, fees, notices (with local cache) | Diary module (website + API), portal JSON endpoints |
| 3 | Submissions with photos/files, upload progress/retry; teacher review | Homework v2 + submissions + review (website + API), uploads/thumbnails |
| 4 | FCM, channels, grouping, deep links | Devices, push sender (deferred + cron), preferences |
| 5 | Pending-work screens | Reminder engine + settings |
| 6 | Teacher app: classes, offline attendance, diary/homework creation, marks | Teacher endpoints |
| 7 | Admin + student apps | Admin/student endpoints |
| 8 | Full offline outbox, sync engine, data saver | Incremental sync, tombstones, idempotency everywhere |
| **8G** | **SMS Gateway app** (QR pairing, SIM detection, foreground sender) | `taleem_gateway` driver, pairing, pull API, live device status |
| 9 | Remaining parity, messages | Matching endpoints |
| 10 | Security, performance and low-network testing with measured results | Load checks |
| 11 | Signed release APKs, Play Store listing prep, gateway APK download page, docs | Download page, release notes |

---

## 14. What I need from you

1. **GitHub access to `taleem-mob`:** this session can read the repo but **cannot push to it yet**. Install/extend the Claude GitHub App for this repository: <https://github.com/apps/claude/installations/select_target> → choose `starterpk680-lab` → add `taleem-mob`.
2. **Approval** of D1–D8 (or your changes), then "GO PHASE 1".
3. **Later (Phase 4):** a free Firebase project (I'll guide you).
4. **Later (Phase 11):** a Google Play developer account.
5. **For testing:** one low-end Android phone (and an old spare phone with a SIM for the gateway).

## 15. Risks and limits we cannot fully remove

- Some phone brands delay or kill background apps when battery saver is on. This can delay notifications and the gateway. We mitigate with an in-app battery guide and foreground service, but cannot fully remove it.
- FCM delivery is "as fast as the phone's connection allows", not guaranteed.
- Phone-SIM SMS sending is limited by Android and by operators. Large SMS volumes are better served by an SMS company.
- 2G targets depend on the real network. Final numbers come from Phase 10 tests.
