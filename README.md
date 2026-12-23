# TaleemERP Mobile

Android apps for [TaleemERP](https://taleemerp.net):

- **`app/`**: TaleemERP, for owners, teachers, parents and students. Native Kotlin + Jetpack Compose.
- **`core/`**: shared design system, API client, secure sign-in storage.
- **`gateway/`**: SMS Gateway app (planned, Phase 8G).

The apps use the TaleemERP backend's API (`/api/v1`, see `docs/MOBILE_API.md` in the TaleemERP repository). They use the same accounts, permissions and data as the website.

## Get the APK

Every push is built by **GitHub Actions** (*Actions → Android build*):

| Artifact | What it is |
|---|---|
| `taleemerp-debug-apk` | Test build (package `store.taleemerp.app.debug`). It installs next to the real app. Android asks to allow "Install unknown apps" once. |
| `taleemerp-release` | Signed release APK + Play Store bundle (`.aab`). Built only when the signing secrets below exist. |

The **`screenshots`** branch shows the main screens on a small phone, a tall phone, a tablet, in landscape and in dark mode. It is regenerated on every push.

## Build locally

Needs Android Studio (or JDK 17 + Android SDK 36).

```bash
./gradlew :app:assembleDebug            # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest             # unit + screenshot tests
./gradlew :app:assembleDebug -PtaleemApiUrl=http://10.0.2.2:8000/   # emulator → local server
```

## Release signing (one-time setup)

1. Create a key (keep it **forever**, because Google Play and Play Protect identify the app by it):
   ```bash
   keytool -genkeypair -v -keystore taleemerp-release.jks -alias taleemerp -keyalg RSA -keysize 4096 -validity 10000
   ```
2. In GitHub → repository → *Settings → Secrets and variables → Actions*, add:
   - `TALEEM_KEYSTORE_BASE64` (output of `base64 -w0 taleemerp-release.jks`)
   - `TALEEM_KEYSTORE_PASSWORD`
   - `TALEEM_KEY_ALIAS` (`taleemerp`)
   - `TALEEM_KEY_PASSWORD`
3. Store the `.jks` file and passwords safely offline. **Never** commit them; `.gitignore` blocks them.

## Trust and safety (Play Protect)

- Targets the latest Android (API 36) and is signed with v2 + v3 signatures.
- Release builds are shrunk with R8.
- Asks only for internet permission. Notification, camera and file permissions are added in the phases that need them, and asked only when used.
- HTTPS only, enforced by the network security config. Plain HTTP is allowed only in debug builds, for a developer's local server, and in the `benchmark` build used to record the Baseline Profile (never given to anyone).
- The sign-in token is encrypted with a key in the Android Keystore. It is excluded from cloud backups and phone transfers.
- No secrets in the APK. Firebase server keys stay on the TaleemERP server.

The Play Store version is scanned and trusted automatically. The sideloaded SMS Gateway APK will be submitted to Google for Play Protect review (see `docs/PHASE_0_AUDIT_AND_PLAN.md` §9).

## Smoothness

Rules for lists, the main thread, redraws and the Baseline Profile: `docs/SMOOTHNESS.md`.

## Phases

See `docs/PHASE_0_AUDIT_AND_PLAN.md` for the full plan and `docs/PHASE_1.md`, `docs/PHASE_2.md`, `docs/PHASE_3.md`, `docs/PHASE_4.md`, `docs/PHASE_5.md`, `docs/PHASE_6.md` and `docs/PHASE_7.md` for what each phase delivered.
