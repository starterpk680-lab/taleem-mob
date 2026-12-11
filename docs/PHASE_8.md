# Phase 8: Works without internet, plus the school's own SMS phone

## 1. Offline outbox (main app)

If something is saved where there is no signal, it is kept on the phone and sent by itself once there is internet. This works even if the app is closed or the phone restarts.

| Who | What is kept for later |
|---|---|
| Teacher | Attendance, diary (with photos), homework (with photos/PDF), marking notebook homework, checking or returning a hand-in |
| Owner / admin | Notices |
| Parent / student | Homework hand-ins (text, photos, PDF) |

How it works:
- `Outbox` (core) stores each save in the app's private folder, per school account. Photos and files are copied there, so later clean-up cannot lose them.
- `OfflineSaver` tries to send first. Only "no internet" and "connection too slow" go to the outbox. A mistake the person must fix (for example a missing class) is shown straight away, as before.
- `OutboxWorker` (WorkManager) runs as soon as there is a connection. While sending keeps failing it backs off (30 s, 1 min, 2 min … up to a few hours).
- Each item is sent with its own school account's sign-in and branch, and with the same **Idempotency-Key** it had at the first try. The school never gets it twice, even if the first try had arrived.
- If the school refuses an item (for example the register was locked meanwhile), it is not retried forever. It stays in the list with the school's message, and the person can **Try again** or **Delete**.
- A strip under the top bar shows "N saved on this phone", and tapping it opens the list. When items are sent, a quiet notification says so, and open screens refresh.
- Signing out of a school removes what was waiting for that school.
- A request that brings its own sign-in can never sign out the account on screen.

## 2. TaleemERP SMS: the school's SMS phone (`:gateway`)

This is a second, small app for an Android phone with a SIM and an SMS package. It sends the school's SMS (absence alerts, fee reminders, bulk messages) from that SIM. No SMS company is needed.

- It is installed from the website: the APK goes into `public_html/downloads/`, with `SMS_APP_URL` set in `.env`. It is not on Play Store, because Google does not allow apps that send SMS in the background.
- It works on Android 5.0 and newer (minSdk 21), so an old spare phone is fine.
- **Pairing:**
  1. Website: SMS settings → School phone → Connect a phone. This shows a 6-digit code (single use, 10 minutes).
  2. In the app, type the school address and the code.
  3. The app reads the phone's make, model, Android version and **SIM cards** (network name, number if the SIM has it) by itself.
- **Sending:**
  - A foreground service asks for waiting SMS every 5 seconds when there is work, and every 30 seconds when idle.
  - It sends them one by one, 2.5 seconds apart, so the network does not block the SIM.
  - It uses the SIM chosen on the website and reports sent / delivered / failed.
- **Problems are told in plain words:** no signal, airplane mode, no SMS balance, paused on the website, daily limit reached.
- **When something goes wrong:**
  - With no signal, messages go back to the website and are tried again.
  - If the phone dies before confirming, the website puts its messages back after 10 minutes.
- **Keeps running:** restarts after a reboot or update, and asks to be excused from battery saving.
- **Security:**
  - Each phone gets its own key, stored encrypted with the Android Keystore (AES on Android 6+, RSA on Android 5).
  - App backup is off, so the key cannot be copied to another phone.
  - Removing the phone on the website stops it at once; the app then shows "disconnected".
- CI builds `taleem-sms-debug-apk`, and a signed release when the signing key is configured.

## Tests
- `OutboxTest` (8):
  - saved items survive a restart;
  - the same save tapped twice is kept once;
  - each account's sign-in, branch and key are used;
  - files are copied and sent;
  - no signal keeps everything;
  - a refusal keeps the school's message;
  - a signed-out account is not sent;
  - only "no signal" is queued.
- `GatewayLogicTest` (5): school address parsing, Android result codes, website state messages, pair/jobs/report requests, wrong code and removed phone.
- Screenshots:
  - 40–42: outbox strip and list, including a small phone with large text and dark mode;
  - 90–94: SMS app on a small phone at 150% text, a tall phone, dark mode and a tablet.

## Update: QR pairing, a simpler SMS app, help with SMS permission

- **Connect by QR:**
  - The website's "Connect a phone" shows a QR code and an 8-digit code.
  - The app's **Scan QR code** uses Google's code scanner: no camera permission, and almost no app size, because Play services supplies the scanning screen.
  - **The code alone identifies the school**, so nobody types a school address. The app shows the school or academy name once connected.
  - Typing the code still works when the scanner is not available.
  - Scanning the QR with the normal phone camera opens the app if it is installed. Otherwise a small help page on the website explains what to do and offers the download.
- **SMS permission:**
  - Connecting no longer waits for permission. Android asks right after connecting.
  - If SMS is still off, a red card shows "Allow SMS", with steps for when Allow is missing or does nothing: App info → ⋮ → Allow restricted settings → Permissions → SMS → Allow. It also lists the common reasons the permission is off.
  - Tapping **Start sending** without permission says so and opens these steps.
  - The phone never collects SMS while permission is off, so they stay safe on the website.
  - The website's phone card shows "SMS permission is off on this phone".
- **Look:** one big status (Sending / Needs attention / Stopped) with numbers, plus clearer sections. Plain Compose only, so it stays light on old phones.
- Website: `bacon/bacon-qr-code` makes the QR on the server as a ~3 KB SVG (installed by `composer install` in `update.sh`).
