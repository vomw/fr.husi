# Play versus FOSS Android variants

This report describes the differences observable in the current repository. It is based on the Gradle configuration, build logic, manifests, and source/resource overlays; it does not infer store-policy differences that are not represented in code.

## Executive summary

`FossRelease` and `PlayRelease` are two product-flavor variants of the same `androidApp` module. The repository does not currently contain Play-only source code, Play-only resources, Google Play Services dependencies, billing code, or separate manifests. Therefore, the two release APKs have the same application behavior and native payload based on the checked-in configuration; their main distinction is the flavor/build identity and the output artifact name.

## Evidence

### 1. Both variants are created from the same application module

[`build-logic/src/main/kotlin/Helpers.kt:264-268`](../build-logic/src/main/kotlin/Helpers.kt:264) adds one `vendor` flavor dimension and creates only `foss` and `play`. [`androidApp/build.gradle.kts`](../androidApp/build.gradle.kts) applies the same `com.android.application` plugin, the same `composeApp` dependency, the same ABI split list, and the same Android settings for both variants.

The repository has no `androidApp/src/foss`, `androidApp/src/play`, `composeApp/src/androidFoss`, or `composeApp/src/androidPlay` source/resource overlay directories. The checked-in manifest is only [`androidApp/src/main/AndroidManifest.xml`](../androidApp/src/main/AndroidManifest.xml), so both variants inherit the same permissions, components, providers, authorities, and intent filters.

### 2. No Play-specific dependency or API integration is configured

The application dependencies listed in [`androidApp/build.gradle.kts`](../androidApp/build.gradle.kts) are the same for every flavor: `composeApp`, AppCompat, Room runtime, and core-library desugaring. Repository-wide searches found no Play Services, Play Billing, licensing, in-app update, or Play Integrity dependency/code guarded by the `play` flavor.

The strings `foss` and `play` occur in the build workflow and flavor declarations, but no Kotlin source branches on a flavor value. The app therefore has no evidence-based runtime feature difference between the two variants.

### 3. Release build settings are shared

[`Helpers.kt:135-142`](../build-logic/src/main/kotlin/Helpers.kt:135) enables resource shrinking for all release builds and configures the same debug build behavior. [`Helpers.kt:236-260`](../build-logic/src/main/kotlin/Helpers.kt:236) assigns the same application ID, version name, version code, ABI split policy, release ProGuard configuration, and signing setup to the application before flavors are created.

Both variants are assembled by [`Makefile:12`](../Makefile:12):

```text
BUILD_PLUGIN=none ./gradlew androidApp:assembleFossRelease androidApp:assemblePlayRelease
```

The production workflow also builds both variants and uploads them separately, as shown by the Foss and Play artifact steps in [`.github/workflows/android-production-apks.yml`](../.github/workflows/android-production-apks.yml).

### 4. Signing behavior is not a feature distinction

[`Helpers.kt:200-216`](../build-logic/src/main/kotlin/Helpers.kt:200) contains an explicit missing-keystore abort for `FossRelease`. When a keystore and all three passwords are supplied, [`Helpers.kt:160-198`](../build-logic/src/main/kotlin/Helpers.kt:160) creates one release signing configuration and applies it to release builds. This is packaging policy, not a different app implementation. The workflow supplies the same keystore/properties before building both variants.

The explicit Foss-only guard should not be interpreted as evidence that Play is intentionally unsigned; the final signing outcome still depends on the Android Gradle Plugin's release-signing validation. CI should verify both `validateSigningFossRelease` and `validateSigningPlayRelease`.

### 5. APK naming is the visible build-output difference

The shared APK renamer in [`Helpers.kt:271-296`](../build-logic/src/main/kotlin/Helpers.kt:271) normalizes the generated APK name using the project name and version. The workflow then labels artifacts as `android-foss-*` or `android-play-*`. These names identify the flavor but do not establish different runtime functionality.

## Comparison

| Area | FOSS release | Play release | Evidence-based conclusion |
|---|---|---|---|
| Product flavor | `foss` | `play` | Separate Gradle variants only |
| Kotlin/Compose source | Same | Same | No flavor source overlays or branches found |
| Android manifest | `main` manifest | `main` manifest | Same permissions/components/providers |
| Dependencies | Same | Same | No Play SDK/Billing/Integrity dependency found |
| ABI outputs | arm64-v8a, armeabi-v7a, x86_64, x86 | Same | Same `splits.abi` configuration |
| Release shrinking/ProGuard | Same | Same | Shared `setupAppCommon`/`setupApp` logic |
| Signing | Shared release keystore when configured; explicit missing-keystore Foss guard | Shared release keystore when configured | Packaging difference, not feature behavior |
| Install identity | Same `PACKAGE_NAME` | Same `PACKAGE_NAME` | They are not side-by-side installs by flavor alone |
| CI artifact label | `android-foss-*` | `android-play-*` | Output naming only |

## Important installation implication

Because both flavors use the same `PACKAGE_NAME` from `husi.properties` via [`Helpers.kt:230-237`](../build-logic/src/main/kotlin/Helpers.kt:230), installing one flavor over the other is an update/replacement operation, not a side-by-side installation. A side-by-side fork requires a distinct application ID and corresponding isolated provider/permission authorities; the flavor declaration alone does not provide that isolation.

## Verification gaps

This static report cannot prove that a future dependency is injected by CI, a private Gradle convention plugin, or a store-side transformation. To verify the built artifacts, compare the merged manifests, dependency trees, signing certificates, application IDs, and ABI/native library sets for `FossRelease` and `PlayRelease` using the same commit and signing inputs.
