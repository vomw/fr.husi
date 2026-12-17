# Android production CI

`.github/workflows/android-production-apks.yml` builds both Android production
flavors (`FossRelease` and `PlayRelease`). `androidApp` enables four ABI splits:
`arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`. Each split is signed and
uploaded as a separate artifact for each flavor/ABI combination. Each artifact
contains one APK named:

```
<application-id>-<version-name>-<version-code>-<abi>-<variant>.apk
```

Configure these GitHub Actions secrets:

* `ANDROID_KEYSTORE_BASE64`: base64-encoded contents of `release.keystore`.
* `LOCAL_PROPERTIES`: optional complete `local.properties` content (plain text
  or base64-encoded). If omitted, provide the three individual secrets below.
* `KEYSTORE_PASS`: keystore password.
* `ALIAS_NAME`: signing key alias.
* `ALIAS_PASS`: signing key password.

The workflow never commits the keystore or passwords. It restores the keystore
only on the ephemeral runner, writes the signing properties, runs the existing
`make libcore_android`, `make aboutlibraries_go aboutlibraries_android`, and
`make apk` targets, then copies APKs using Gradle's `output-metadata.json` so
the ABI in each artifact name matches the actual split.
