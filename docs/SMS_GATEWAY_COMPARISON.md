# TaleemERP SMS phone app vs. open-source Android SMS gateways

Living document. Update the "Implemented" and "Remaining gaps" sections whenever the gateway changes.
Last reviewed: 25 Dec 2026.

## Projects compared

| | **TaleemERP SMS** (`:gateway`) | **SMS Gateway for Android** (capcom6/android-sms-gateway + android-sms-gateway/server) | **textbee** |
|---|---|---|---|
| Purpose | One school's own phone sends its SMS (alerts, fee reminders) | General-purpose gateway with a public API | General-purpose gateway with dashboard and API |
| License | Proprietary (ours) | Apache-2.0 | MIT |
| Android app | Kotlin, Jetpack Compose, OkHttp, kotlinx.serialization, WorkManager, Firebase Messaging | Kotlin, Ktor (local server), Room, Firebase | Kotlin, Jetpack Compose, WorkManager |
| Min / target Android | 5.0 (API 21) / 16 (API 36) | 5.0 | 7.0 |
| Server | Our Laravel app (MariaDB, no Redis, no workers, shared hosting) | Go + MySQL/MariaDB + Redis, separate worker, Docker/Helm | NestJS + MongoDB + Redis (BullMQ), Docker |
| How the phone gets work | Silent high-priority push wakes the phone; it fetches jobs over HTTPS. 15-minute check-in as backup. "Always on" mode polls. | Push (FCM) or server-sent events wake the phone; it fetches messages over HTTP. 15-minute polling as backup. | Push (FCM) to the phone, which reports states back |
| Pairing | 8-digit code / QR from the school's settings; per-phone key stored with Android Keystore | Username/password (local) or account (cloud) | API key / QR |

Facts about the other projects come from their READMEs and documentation (Dec 2026); nothing was copied from them.

## Feature comparison

| Feature | Ours (before) | capcom6 | textbee | Ours (now) |
|---|---|---|---|---|
| Multi-part (long / Urdu) SMS | ✓ `divideMessage` + multipart | ✓ | ✓ | ✓ |
| Choose SIM (dual SIM) | ✓ per phone | ✓ | ✓ | ✓ |
| Sent / delivered / failed reports | ✓ | ✓ | ✓ | ✓ |
| Daily limit per phone, gap between SMS | ✓ (2.5 s gap) | ✓ rate limit per period, delay setting | ✓ paced bulk | ✓ |
| Several phones per school | ✓ | ✓ | ✓ | ✓ |
| Wake-up by push, sleep otherwise | ✓ | ✓ | ✓ | ✓ |
| **Never sends the same SMS twice** | ✗ a failed report was dropped and the SMS re-queued after 10 min | not documented | not documented | ✓ outbox + sent ledger + late-report acceptance |
| **Results survive a bad connection** | ✗ 4 tries, then lost | keeps messages in a local Room database | not documented | ✓ persistent outbox |
| **Working / sending hours** | ✗ | ✓ "working hours" | ✗ | ✓ "Do not send at night" |
| Diagnostics of why a phone does not send | partial | health endpoint, logs | dashboard heartbeat | ✓ last wake-up, blocked background internet, checklist per phone maker |
| Phone-maker battery guidance (TECNO, Infinix, Xiaomi…) | ✓ | advice in docs | advice in docs | ✓ |
| Background internet blocked (Data Saver) detection | ✗ | ✗ | ✗ | ✓ |
| **Sends even when the phone blocks the app's internet** | ✗ | ✗ (push only wakes; messages are fetched over HTTP) | not documented | ✓ SMS travel inside the wake-up, encrypted |
| End-to-end encryption of message content | — (content goes over HTTPS to the phone only; never through Google) | ✓ optional | ✗ | — (see note) |
| Receive SMS / replies, webhooks | ✗ | ✓ | ✓ | ✗ (gap) |
| MMS / data SMS | ✗ | ✓ | ✗ | ✗ (not needed by schools) |
| Local LAN server on the phone | ✗ | ✓ | ✗ | ✗ (not needed: the school's website is online) |
| Scheduled send / cancel queued | website side (cancel batch) | ✓ | ✓ scheduled | website side |
| SSE fallback without Google Play services | ✗ ("Always on" polling instead) | ✓ | ✗ | ✗ ("Always on" polling) |

Note on encryption: in competitors, E2E protects message text from **their own cloud server**. In TaleemERP the server is the school's own system, which writes the SMS, so E2E between them adds nothing. Wake-up pushes carry no message content, only `{"type":"sms_wake"}`.

## Audit findings (19 Dec 2026)

| # | Severity | Finding | Status |
|---|---|---|---|
| 1 | **High** | A report that failed 4 times was dropped (only "delivered" was kept). The website re-queued unconfirmed SMS after 10 minutes and the parent got the same SMS twice. | Fixed: `DeliveryLedger` outbox; website waits 30 min and accepts late reports |
| 2 | **High** | If the same SMS was handed out again, the phone sent it again. | Fixed: sent ledger (7 days) answers "sent" without texting |
| 3 | Medium | After hours of Doze the first call ran before the internet was back; stuck on "Starting…". | Fixed earlier (PR #31): wait for network, fast retries |
| 4 | Medium | Background internet blocked by Data Saver / phone settings looked like "Connecting" forever. | Fixed earlier (PR #32): detected, shown in the app and on the website, one-tap fix |
| 5 | Low | No sending hours: a phone coming online at night sent the backlog at night. | Fixed: optional sending hours |
| 6 | Low | 15-minute check-in cancelled by some phone makers while asleep. | Fixed earlier: re-scheduled on every wake |
| — | OK | PendingIntents are explicit, `FLAG_IMMUTABLE` / `FLAG_ONE_SHOT`; receivers not exported; Android 14+ rules met. | — |
| 7 | Low | The SMS app had no network security config: Android 9+ blocks plain HTTP by default, but Android 5–8 would allow it. (The app only uses an https address, so no live risk.) | Fixed: HTTPS-only config like the main app; debug builds may reach a local test server |
| — | OK | Key encrypted with the Keystore (RSA fallback on Android 5); backups disabled; pairing rate-limited (10/min). | — |
| — | OK | Foreground service type `specialUse` with subtype property (Android 14+). | — |

## Implemented in this round

- `DeliveryLedger` (app): persistent outbox of results, flushed before every job request and by the background check-in; sent ledger so an SMS is never texted twice. Unit-tested.
- Website: unconfirmed SMS re-queued after 30 minutes (was 10). A late "sent"/"delivered" report for an SMS that was put back in the queue counts it as sent, but only for this school's own messages that no other phone has taken. Tested, including across schools.
- HTTPS-only network security config for the SMS app.
- Sending hours (website setting, app shows "Night hours: N SMS wait until 7:00 AM"). No jobs and no wake-ups inside the window; the minute sweep wakes the phone when it ends. Tested, including windows that run past midnight.

## Implemented: SMS inside the wake-up (19 Dec 2026)

- **How it works:** the website puts up to 10 waiting SMS (as many as fit in about 3 KB) inside the Firebase wake-up, encrypted with AES-256-GCM using a key the phone made for itself (sent once over HTTPS, stored encrypted on both sides). Google carries only ciphertext.
- **Why it matters:** pushes are delivered by Google Play services even when the phone blocks this app's background internet, and sending an SMS needs no internet. So the phone sends without anyone opening the app, and reports when the internet works.
- **Claiming:** the SMS are claimed for that phone. If the push is lost or cannot be read, the normal job collection hands them out again after 2 minutes (the sent ledger prevents a second SMS). If Google rejects the push, they go straight back to the queue.
- **Without a key** (older app versions): plain wake-ups as before.
- **Still impossible for any app:** a phone that is switched off, or an app the phone maker has fully force-stopped. Android delivers nothing to a force-stopped app; only the auto-start step in the checklist prevents that.

## Implemented: the phone stays connected (25 Dec 2026, part 2 of the fix brief)

- **Not disconnected by one refusal.** The school is forgotten only when the website answers 401 `phone_removed` twice, at least 10 minutes apart. A 401 without a `code` (an older website, or the hosting) needs 24 hours of nothing else. The time is added up between answers, at most an hour each, so a clock that jumps after a restart proves nothing. Every other 401/403 (`school_paused`, `key_missing`) keeps the connection, shows the reason and is asked again every 15 minutes.
- **A Keystore that cannot be read for a moment** is no longer "not connected": the service and the check-in try again, a notification comes after 15 minutes, and neither the connection nor the key for pushed SMS is replaced. Reading never creates a new Keystore key (also true for the main app's sign-in tokens).
- **"Always on" and Android refuses the service:** the check-in sends a batch itself (up to 30 SMS every 15 minutes) and the app's screen says why.
- **Second wake-up path (`Watchdog`):** an alarm every 15 minutes, set again at every start, wake-up, restart and check-in. It starts sending when "Always on" is not running, when pushed SMS wait on the phone, or when nobody asked the school for 25 minutes. Exact alarms: free up to Android 11, `SCHEDULE_EXACT_ALARM` on 12, `USE_EXACT_ALARM` from 13 (Play Store limits it to clock and calendar apps; **if the app ever goes to Play Store, this must be removed**). Otherwise an inexact alarm.
- **Firebase address:** asked for at every service start and once a day; `push_token_bad` from the website deletes it and reports the new one in the same check-in.
- **Reports carry `reason`** (`no_signal`, `radio_off`, `no_permission`, `limit`, `unconfirmed`), and SMS of a stopped batch that were never started are `not_tried`. A newer result replaces an unreported "try later" of the same SMS.
- **Not yet tried on real phones** (needs a person): Infinix, TECNO and Xiaomi with the screen off for 1 hour, a whole night, after a restart, on mobile data only and on Wi-Fi only.

## Implemented: Android's own SMS limit (25 Dec 2026, A4 of the fix brief)

- **Counting (`SmsPace`):** Android lets one app send about 30 SMS in 30 minutes, and every part of a long SMS counts. The phone counts the parts it really makes (`divideMessage`), keeps the count across restarts and stays at 28 in any 30 minutes. What does not fit is reported `not_tried` with `wait_seconds`; `parts` in the jobs request says how many may come.
- **Limit reached anyway** (a phone maker may use a smaller number): nothing goes for 30 minutes, and the SMS never fails.
- **The speed is fixed at 28 and cannot be raised.** Above its limit Android shows a question and holds the SMS. The app gets no answer, so it can only report `unconfirmed`, not `limit`. The SMS is tried again later, and the parent can get it twice. A higher number saved by a test version is ignored.
- **`unconfirmed` close to the limit counts as the limit:** when 20 or more parts were already sent in the last 30 minutes, the phone pauses for 30 minutes and tells the website (`wait_seconds`). Below 20 parts it stays an ordinary "try later". Known gap: if someone taps "Allow" on Android's question later, that SMS goes out although the website may send it again.
- **"Sending slowly: 142 waiting, done at about 11:40 AM"** on the screen and in the notification; the time comes from the website, which knows all phones, sending hours and daily limits.
- **A key that cannot be read for 24 hours:** the app now says to disconnect and connect again, with a new notification. Connecting again replaces a Keystore key that went bad; before, it would have refused every new connection.
- **Not yet tried on a real phone.**

## Implemented: tell people the truth (25 Dec 2026, part 4 of the fix brief)

- **Delayed wake-ups (B6, `WakeCounts`):** the app compares the priority of each wake-up with the one the website asked for and reports both counts of the last 7 days. The sending notification now shows at once: Android 12+ hid it for the first 10 seconds, and a wake-up is often finished by then. Google slows down wake-ups that show nothing. SMS sent without the service show a notification too.
- **After a restart (B7):** a checklist line says to unlock the phone once. Only when it has a screen lock.
- **Clear status (C2, C3, `PhoneStatus`):** Connected, Asleep and ready, Not confirmed since …, Phone blocks the app, School paused, Needs your attention (with the reason), with the last contact time. "Asleep and ready" only when the website says that the last wake-up was answered.
- **Daily self-test (C4):** the website sends the wake-up; the app names it in the next heartbeat, at once.
- **"Always on" is recommended (C5)** once, while the phone is charging.
- **Log on the phone (C6, `EventLog`):** the last 100 events with "Share log". Numbers show only their last 3 digits; message texts are never kept.
- **Stopped completely:** on Android 11+ the app says afterwards that it was force-stopped and opens the maker's settings. Swiping it away and app updates are left out. The app cannot prevent a force stop.
- **Not yet tried on a real phone.** Whether Google really stops lowering the wake-ups can only be seen there.

## Implemented: the phone says which SMS it still has (26 Dec 2026)

- **`held` in every question for SMS (`HeldSms`):** the ids of SMS that wait from a wake-up, are being sent, or are sent but not reported yet. The website gives back every other SMS at once, so an SMS inside a wake-up that could not be opened goes out within seconds. The list must be complete, or a parent gets an SMS twice; so only `HeldSms.collect` asks for SMS, one question at a time. When the phone cannot read what it keeps, it sends no list and the website waits its two minutes.
- **Wake-ups that come late:** an SMS collected over the internet is remembered for 30 minutes and not taken again from a wake-up. One that arrives both ways at the same moment is sent once.
- **The log says why SMS from a wake-up were not sent ("SMS not sent", `WakeUp`):** the key cannot be read, another key (or damaged), too late (with this phone's clock), Android refused to start sending, or SMS permission is off.
- Needs the website with `held` (TaleemERP #95) to be faster; with an older website it works as before.
- **Not yet tried on a real phone.**

## Remaining gaps (prioritised)

1. **Replies from parents (incoming SMS).** Needs the `RECEIVE_SMS` permission, which Google Play restricts. The app is installed from our website, so this is possible, but parents' replies would need a place in the website (inbox). Decide product-wise first.
2. ~~Message expiry~~: done on the website (absence alerts end with their day, others after 3 days).
3. ~~Jobs inside the push~~: done (see below).
4. **Phones without Google Play services**: they need "Always on" today. A server-sent-events channel (as capcom6 has) is possible, but shared hosting limits long connections.
5. **On-device send log** screen (last 50 SMS with status) for staff troubleshooting without the website.
