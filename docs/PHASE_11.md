# Phase 11: Release from the website, self-update

Both apps are downloaded from **taleemerp.net/download** (not Play Store for now) and update themselves.

## One time: the signing key
Every release must be signed with the **same key**. Otherwise phones say "package conflicts with an existing package" and refuse to update. CI test builds use a temporary key, which is why installing them over each other failed.

1. GitHub → **taleem-mob → Actions → "Create signing key (run ONCE)" → Run workflow**, and type `YES`.
2. When it finishes, open the run and download the artifact **signing-key-PRIVATE-delete-after-use**.
3. **Settings → Secrets and variables → Actions → New repository secret**, four times. Each file name is the secret's name and the file's content is its value:
   - `TALEEM_KEYSTORE_BASE64`
   - `TALEEM_KEYSTORE_PASSWORD`
   - `TALEEM_KEY_ALIAS`
   - `TALEEM_KEY_PASSWORD`
4. Save `release.jks` and the four files somewhere safe offline. **If this key is lost, installed apps can never update.** Then delete the artifact from the run page.

Never run that workflow again once the secrets exist.

## Every release
1. Merge to `main`. The **Android build** run then also makes **website-downloads**, which contains:
   ```
   downloads/taleemerp.apk     downloads/taleemerp.json
   downloads/taleem-sms.apk    downloads/taleem-sms.json
   ```
2. Upload the four files to **public_html/downloads/** on Hostinger (replace the old ones).
3. Done:
   - the website's Download page shows the new version;
   - the SMS settings pairing steps link to it;
   - phones see **Update available** (checked when the app opens, at most once an hour, or with Profile → Check for updates; asked again when **Update** or **Try again** is tapped, because the website keeps only the newest file).

Each build gets a higher version (`1.0.<run number>`), so the new APK always installs over the old one and keeps sign-in and data. The `.json` holds the file's SHA-256, and the app refuses a damaged or changed download.

## On the phone
- **First install:**
  1. Open taleemerp.net/download on the phone and tap Download.
  2. Allow "install from Chrome/Files" once.
  3. Tap Install.
- **Updates:**
  1. Tap **Update**. The app downloads the new version and checks it.
  2. The first time only, Android asks to allow "install unknown apps" for TaleemERP; the app guides this.
  3. Tap **Install**.
- Android never lets apps from outside Play Store install silently, so that final tap is required.
- Test builds (`…-debug`, from CI artifacts marked *testing-only*) have a different app id. They install next to the real app and never update it.
