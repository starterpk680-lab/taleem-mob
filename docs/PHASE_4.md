# Phase 4: Instant notifications

*Completed 10 December 2026*

## Delivered

- **Push notifications through Firebase Cloud Messaging.** This is Google Play's always-open connection, the same one chat apps use.
  - Diary, homework (new, checked, returned), notices and results arrive within seconds, even on 2G and with the app closed.
  - The app does not run in the background and uses no extra battery.
- **Channels** let people choose what makes a sound: Homework, Diary, Notices, Results, Fees, Attendance, Reminders, Other.
- **Tapping a notification** opens the right school (when the parent has two schools), the right child and the right screen.
- **Notifications screen** (in the menu, with an unread badge): the same list as the website bell, with "Mark all as read" and older items on demand.
- **Asking for permission (Android 13+):** asked once on Home, with the reason shown first. "Not now" is respected, and Profile and the Notifications screen can turn it on later.
- **Profile shows the real state:**
  - "Instant notifications are on";
  - "turned off on your phone" (opens settings);
  - "the school's server has not switched them on yet";
  - "this version was built without them".

  Nothing pretends to work.
- **Every school account gets pushes:** the phone's address is sent to each school the person is signed in to. It is sent again automatically when Firebase changes it, or when the server lost it (e.g. someone else used the phone).
- **Signed-in phones** in Profile show "Notifications on".
- **Privacy:** no analytics or advertising id is collected. Firebase settings come from the build (GitHub secrets), so no Firebase file is kept in Git.

## Setup needed (once)

1. **Firebase:** follow "Mobile Phase 4 upgrade notes" in TaleemERP `docs/DEPLOYMENT.md`.
2. **GitHub:** add these values to this repository's secrets: `FIREBASE_API_KEY`, `FIREBASE_APP_ID`, `FIREBASE_PROJECT_ID`, `FIREBASE_SENDER_ID`.
   - They come from the Android app `store.taleemerp.app` in Firebase.
   - The debug build is `store.taleemerp.app.debug`; add it as a second Android app in the same project if Firebase asks.
3. **Server:** put the service-account JSON on the server (never in Git or chat) and set `FCM_PROJECT_ID` and `FCM_CREDENTIALS` in `.env`.

Until then the app works normally and says notifications are off.

## Tests
- `PushLogicTest` (3): screen for each notification type, channel ids match the server, honest "why off" messages.
- `FormatsTest`: server times with time-zone offsets (Android 6 has no java.time).
- Screenshots 18–19: notifications list with the "Turn on" card, and dark/small phone with "server not set up yet".

## Real-phone check (recommended now)
One install on a real phone after the Firebase setup:
1. Sign in as a parent and allow notifications.
2. Lock the phone.
3. Publish a diary entry on the website.

It should arrive within a few seconds.
