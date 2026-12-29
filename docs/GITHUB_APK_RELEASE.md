# GitHub APK Packaging & Release Guide

This repository ships with a GitHub Actions workflow (`.github/workflows/android-apk.yml`) that runs unit/Robolectric tests, runs Android lint checks, builds `app-debug.apk` (and signed `release` APK + AAB when signing secrets are set), generates SHA-256 checksums, and publishes tagged GitHub Releases.

AI Studio's built-in **Generate APK/AAB** menu remains fully intact and works independently of this workflow.

---

## 1. Required GitHub Repository Secrets

Navigate to **GitHub Repository → Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret Name | Purpose |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded contents of your release upload keystore (`.jks`) |
| `STORE_PASSWORD` | Password for the keystore file |
| `KEY_ALIAS` | Alias name for the signing key (currently `upload` in `app/build.gradle.kts`) |
| `KEY_PASSWORD` | Password for the signing key alias |

> **Never commit `.jks` keystore files, passwords, or `.env` files to Git.**

---

## 2. Generate & Encode an Upload Keystore (One-Time Setup)

```bash
# 1. Generate a 2048-bit RSA upload keystore (keep safely backed up!)
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload

# 2. Base64-encode the keystore for the KEYSTORE_BASE64 secret
# macOS:
base64 -i my-upload-key.jks | pbcopy
# Linux:
base64 -w 0 my-upload-key.jks
```

> **Note:** `app/build.gradle.kts` reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from the environment and defaults `keyAlias` to `"upload"`. If you choose a different alias, update `keyAlias` or keep `upload`.

---

## 3. Publish a Tagged Release

```bash
git tag v1.0.0
git push origin v1.0.0
```

The workflow will:
1. Run `:app:testDebugUnitTest` (unit + Robolectric UI tests).
2. Run `:app:lintDebug` (non-blocking report).
3. Build `app-debug.apk` + `app-debug.apk.sha256` and upload as an artifact.
4. If signing secrets are configured, decode `KEYSTORE_BASE64`, build signed release APK & AAB, generate checksums, and upload them.
5. Delete the temporary keystore in `if: always()`.
6. Create a GitHub Release for `v1.0.0` with auto-generated release notes and attached artifacts.

---

## 4. Pre-Release Checklist

- [ ] Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
- [ ] Confirm all tests pass locally (`./gradlew :app:testDebugUnitTest`).
- [ ] Confirm `app-debug.apk` builds cleanly (`./gradlew :app:assembleDebug`).
- [ ] Verify GitHub Secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) are set.
- [ ] Verify `google-services.json` is properly configured for your target Firebase project (if using online AI review).
- [ ] Verify the downloaded APK checksum: `sha256sum -c app-debug.apk.sha256`.
- [ ] Install and smoke-test on a physical Android device before announcing the release.
