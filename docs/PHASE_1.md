# Phase 1: Project setup, design system, sign-in and role layouts

*Completed 10 December 2026*

## Delivered

**Android project (`taleem-mob`)**
- Kotlin + Jetpack Compose (Material 3), using Gradle with a version catalog.
- Modules: `app` (TaleemERP) and `core` (shared with the future SMS Gateway).
- `minSdk 23` (Android 6), `targetSdk`/`compileSdk 36`.
- R8 shrinking for release builds; v2 + v3 signing from GitHub secrets.
- GitHub Actions on every push: unit tests, screenshot tests, debug APK, lint, optional signed release APK + AAB, screenshots published to the `screenshots` branch.

**Design system (`core/designsystem`)**
- TaleemERP colours from the website.
- Light, dark and system themes.
- Rounded shapes; the system font is used, so nothing is downloaded at start.
- Components: buttons with loading state, error notes, school logo with offline fallback, avatars, skeletons, empty states.

**Screens**
1. **Splash:** TaleemERP mark on brand navy, shown while the saved sign-in loads. There are no artificial delays.
2. **Find your school:**
   - search by name or city;
   - waits for typing to pause (one request, not one per letter);
   - skeletons while loading, plus "not found" and error states;
   - a school's link `taleemerp://school/<address>` opens its sign-in directly.
3. **Sign in:**
   - mobile number, CNIC, username or email; the field label adapts to what is typed;
   - show/hide password;
   - errors shown on each field, with throttling messages from the server.
4. **Choose your own password:** forced on first sign-in when the school gave the password. Normal password change is also available.
5. **Home:**
   - greeting in the school's time zone, name, role and school;
   - subscription notices;
   - parents and students see their children (photo or initials, class, admission no.);
   - quick-access tiles for the person's menu;
   - pull to refresh.
6. **Role-based menu:**
   - built from the server's permissions and the school's plan modules (parent, student, teacher and admin layouts);
   - phones get a bottom bar with 4 tabs + More;
   - tablets, foldables and landscape get a side rail.
7. **Screens arriving in later phases:** these show a clear "coming in an update" message with **Open on website**. They show no fake data.
8. **Profile:**
   - saved school accounts: switch between them or add another school;
   - theme;
   - change password;
   - signed-in phones, with sign-out of other phones;
   - sign out.
9. **Offline strip:** "Offline — showing saved information". The last profile is stored, so the home screen opens instantly without internet.

**Speed on slow networks**
- `/me` is cached with an ETag. When nothing changed, the server answers `304` with no body, a few hundred bytes.
- gzip, a 10 MB HTTP cache and a 30 MB image cache.
- Timeouts tuned for 2G, plus automatic retry on dropped connections.
- No dependency injection framework and no web fonts, for a fast cold start.

**Security**
- Token encrypted with an Android Keystore AES-GCM key.
- No cloud or device-transfer backup of app data.
- HTTPS-only network security config.
- When the server says the token is no longer valid (401), the app signs that account out and returns to sign-in, or to another saved school.

**Backend (TaleemERP repository, branch `mobile-1`)**
- `/api/v1`: schools, login, logout, password, me, devices, files.
- Laravel Sanctum.
- Signed-in devices page on the website.
- See `docs/MOBILE_API.md` there.

## Tested

| What | How | Result |
|---|---|---|
| Backend API | 11 new feature tests (`MobileApiAuthTest`): isolation between schools, throttling, ETag, password/device flows, every private route needs a token + school context | 255/255 backend tests pass |
| App logic | Unit tests: login input recognition, API error mapping with a mock server, role menus | Pass in CI |
| Layout on screen sizes | Screenshot tests: 360×640 phone, 411×891 phone, dark mode, 891×411 landscape, 1280×800 tablet | Rendered in CI; reviewed, see `screenshots` branch |
| Build | Debug APK, lint | Pass in CI |

## Not yet tested / limits

- **Not yet run on a real phone.** I have no device or emulator here. Please install the debug APK (checklist below).
- **The app needs the backend update first.** Until `mobile-1` is merged and `update.sh` has run on the server, sign-in in the app fails with "TaleemERP is having a problem" because the API does not exist on the live site yet.
- **The debug APK is large (~19 MB),** because it is unshrunk and includes all icons. The release build with R8 will be much smaller. The size will be measured once signing secrets are added.
- **Push notifications are Phase 4.** Firebase is not added yet, so the app has no notification permission yet.

## Your phone checklist

1. Merge **TaleemERP PR (mobile-1)** and run `bash ~/taleemerp/deploy/update.sh`.
2. Download `taleemerp-debug-apk` from the latest *Android build* run and install it.
3. Search for your school, then sign in as the owner, then as a parent with the mobile number, then with a CNIC.
4. Check the parent sees all their children.
5. Rotate the phone and try dark mode.
6. Turn on airplane mode and reopen the app: it should open instantly with "Offline".
7. Website → My account → Devices: the phone is listed. Sign it out there; the app returns to sign-in on its next refresh.
