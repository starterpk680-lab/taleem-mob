# Releasing the apps

Merge a pull request into `main`. That's all.

The **Android build** then:
1. builds both apps, signed with the release key;
2. puts `taleemerp.apk`, `taleem-sms.apk` and their `.json` files into `public_html/downloads/` on the website, over SSH. The `.json` files go last, so phones only see the update once the new app file is there;
3. installed apps notice the new `.json` and offer the update.

## One-time setup (secrets in this repo)

| Secret | What |
|---|---|
| `TALEEM_KEYSTORE_BASE64`, `TALEEM_KEYSTORE_PASSWORD`, `TALEEM_KEY_ALIAS`, `TALEEM_KEY_PASSWORD` | Release signing key (made once by "Create signing key") |
| `HOSTINGER_SSH_HOST`, `HOSTINGER_SSH_PORT`, `HOSTINGER_SSH_USER`, `HOSTINGER_SSH_KEY` | SSH access to Hostinger (the same values as in the TaleemERP repo) |

Without the `HOSTINGER_SSH_*` secrets the upload step skips. Then download the `website-downloads` artifact from the run and upload its files to `public_html/downloads/` by hand.

To publish again without a code change: **Actions → Android build → Run workflow** (on `main`).
