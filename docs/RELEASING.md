# Releasing PaisaFlow

Pushing a tag such as `v1.1.0` makes GitHub check it, run the tests, build a signed APK and publish a release.

## One time: make the signing key

Android only installs an update that is signed with the same key as the installed app.
**If you lose this key or its password, you can never update the installed app again.**
Keep the file and password somewhere safe, outside the repository.

1. In Android Studio choose **Build > Generate Signed App Bundle or APK**, pick **APK**, then **Create new**.
2. Key store path: somewhere outside the project, for example `Documents\PaisaFlow-keys\paisaflow-release.jks`.
3. Set a password, key alias `paisaflow`, the same password for the key, validity 30 years, and your name.
4. Press **OK**. You can then close the wizard without building.

## One time: add the key to GitHub

1. In PowerShell, copy the key file to the clipboard as text:

   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\Documents\PaisaFlow-keys\paisaflow-release.jks")) | Set-Clipboard
   ```

2. On GitHub open the repository, then **Settings > Secrets and variables > Actions > New repository secret**.
3. Add these four secrets:

| Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | paste the clipboard |
| `KEYSTORE_PASSWORD` | the key store password |
| `KEY_ALIAS` | `paisaflow` |
| `KEY_PASSWORD` | the key password |

## Each release

1. In `app/build.gradle.kts` set `versionName` (for example `1.2.0`) and raise `versionCode` by one.
2. Commit and push.
3. Tag that commit and push the tag:

   ```powershell
   git tag v1.2.0
   git push origin v1.2.0
   ```

4. Watch the **Actions** tab. When it is green, the APK is under **Releases**.

If the run fails before publishing, fix the problem, then move the tag:

```powershell
git tag -d v1.2.0
git push origin :refs/tags/v1.2.0
git tag v1.2.0
git push origin v1.2.0
```

## Moving from a test build

Builds installed by hand so far use a test key, so the first released APK cannot install over them.
In the old app choose **Settings > Export CSV**, uninstall it, install the released APK, then **Import CSV**.
The file holds entries, accounts, categories and opening balances, but not your theme or currency.
Set the currency before importing.
