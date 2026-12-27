# Android release signing

The repository is configured to sign the release APK in GitHub Actions when all four repository Actions secrets are present. The keystore and passwords must never be committed to Git.

## Required repository secrets

Open **Settings → Secrets and variables → Actions → New repository secret** and add:

- `MYLOVEAPP_UPLOAD_KEYSTORE_BASE64`: the Base64-encoded contents of the PKCS12 upload keystore.
- `MYLOVEAPP_UPLOAD_STORE_PASSWORD`: the keystore password.
- `MYLOVEAPP_UPLOAD_KEY_ALIAS`: the key alias.
- `MYLOVEAPP_UPLOAD_KEY_PASSWORD`: the private-key password.

The signing setup bundle supplied separately contains the keystore and the values needed for these secrets. Keep that bundle private. Store an independent backup of the keystore and passwords in a password manager or other secure offline storage. Do not regenerate the keystore for future updates.

## Build a signed release

After all four secrets are saved, open **Actions → Android build → Run workflow** and run the workflow on `feat/menstrual-module`. The workflow validates the keystore, builds the debug and release variants, removes the temporary keystore from the runner, and uploads `signed-release-apk`.

If the secrets are absent, CI deliberately produces an **unsigned** release artifact instead. A partially configured set of secrets fails the workflow rather than silently producing an unsigned release.

## App signing and updates

The release APK uses the same application ID as the existing app. Android will only install it as an update when its signing certificate matches the installed app's certificate. A debug-signed installation cannot normally be updated in place with this release key; uninstalling it may erase local app data. Back up app data before removing any existing installation.

Keep using the same upload key for every future APK update. Losing it can prevent updates signed with the same certificate. For Google Play distribution, use Play App Signing and retain the upload key separately.

## Version

The first formal release is configured as version name `1.0.0`, version code `1`. Increase the version code for every subsequent release.
