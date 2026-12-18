# Crash-risk report

This report is based on static inspection of the current Android/JVM/Common source tree. It does not claim that every path has crashed in production; each item identifies a concrete exception mechanism, the triggering condition, and a fix that can be verified with a focused test. No live daemon, Android process, or Gradle build was run during this audit.

## High-confidence risks

### CR-1 — VPN permission activity can dereference a missing system service or intent

**Evidence:** [`VpnRequestActivity.kt:33`](../composeApp/src/androidMain/kotlin/fr/husi/ui/VpnRequestActivity.kt:33) force-unwraps `getSystemService<KeyguardManager>()`; [`VpnRequestActivity.kt:80`](../composeApp/src/androidMain/kotlin/fr/husi/ui/VpnRequestActivity.kt:80) force-unwraps `cachedIntent` in `createIntent`.

**Failure:** A test/embedded device without the expected keyguard service causes `NullPointerException`. A lifecycle or activity-result ordering change can call `createIntent` without `getSynchronousResult` having cached a VPN preparation intent, also causing `NullPointerException`.

**Fix:** Treat the keyguard service as nullable and default to the unlocked path when unavailable. Make `StartService` carry the prepared intent as an explicit request value, or return a checked error from `createIntent` instead of using `!!`. Add tests for non-VPN mode, missing keyguard service, and a direct `createIntent` call with no cached intent.

### CR-2 — Installed-app metadata is force-unwrapped during app-list/VPN scanning

**Evidence:** [`VPNScannerScreenViewModel.kt:100`](../composeApp/src/androidMain/kotlin/fr/husi/ui/tools/VPNScannerScreenViewModel.kt:100), [`VPNScannerScreenViewModel.kt:146`](../composeApp/src/androidMain/kotlin/fr/husi/ui/tools/VPNScannerScreenViewModel.kt:146), [`AppManagerViewModel.kt:75`](../composeApp/src/androidMain/kotlin/fr/husi/ui/AppManagerViewModel.kt:75), [`AppManagerViewModel.kt:153`](../composeApp/src/androidMain/kotlin/fr/husi/ui/AppManagerViewModel.kt:153), and [`AppManagerViewModel.kt:166`](../composeApp/src/androidMain/kotlin/fr/husi/ui/AppManagerViewModel.kt:166) use `packageInfo.applicationInfo!!`.

**Failure:** Package metadata can be absent for an uninstalled, partially-installed, archived, or mocked package. Icon loading, UID extraction, or APK inspection then crashes the worker/UI coroutine instead of skipping that package.

**Fix:** Replace every unwrap with `val applicationInfo = packageInfo.applicationInfo ?: return@mapNotNull/continue`. Treat a missing APK path as a skipped scan result and report it in the existing error state. Test package lists containing null `applicationInfo`, missing split APKs, and deleted package paths.

### CR-3 — Route editor assumes a database row still exists

**Evidence:** [`RouteSettingsViewModel.kt:140`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/RouteSettingsViewModel.kt:140) calls `getById(id)!!` after a blocking database read.

**Failure:** The route may be deleted by another screen, a migration may remove it, or a stale navigation entry may contain an old ID. The editor then throws `NullPointerException` while opening.

**Fix:** Make the DAO result nullable in the state machine: emit a not-found UI state, show an error, and navigate back. Remove `runBlocking` from UI initialization and load asynchronously in the ViewModel. Test deletion between navigation and load, and a missing ID on cold start.

### CR-4 — Tailscale peer screen assumes every peer has an address

**Evidence:** [`TailscalePeerScreenBinding.kt:112`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/tailscale/TailscalePeerScreenBinding.kt:112) calls `peer.tailscaleIps.first()`.

**Failure:** A peer record can legitimately have no advertised address while it is offline, incomplete, or being updated. `first()` throws `NoSuchElementException` and crashes the screen.

**Fix:** Use `firstOrNull()` and render a disabled/unavailable address state; do not start a ping until an address exists. Add a test with an empty `tailscaleIps` list.

### CR-5 — Alert dialogs dereference mutable state after the null check

**Evidence:** [`RuleSetMatchScreen.kt:244`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/tools/RuleSetMatchScreen.kt:244) and [`GetCertScreen.kt:325`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/tools/GetCertScreen.kt:325) render `Text(alert!!)` inside dialogs whose state can change between recomposition and content evaluation.

**Failure:** A dismissal or asynchronous update can set `alert` to null after the outer condition was evaluated. The dialog content then throws `NullPointerException`.

**Fix:** Capture the value before rendering: `val message = alert; if (message != null) AlertDialog(... Text(message))`. Test rapid dismissal while an alert is being shown.

### CR-6 — Crash-report parser force-unwraps an input line

**Evidence:** [`CrashReport.android.kt:61`](../composeApp/src/androidMain/kotlin/fr/husi/utils/CrashReport.android.kt:61) passes `line!!` to the regex matcher.

**Failure:** A truncated or unexpectedly terminated crash-log reader can yield a null line. The crash-reporting path then throws while handling an earlier crash, losing diagnostic data and potentially causing a second process failure.

**Fix:** Use a null-safe loop (`while (true) { val line = reader.readLine() ?: break }`) and ignore incomplete property lines. Add a parser test for an empty file, a file without a trailing newline, and a null/EOF line.

## Medium-confidence risks requiring targeted tests

### CR-7 — Package cache initialization can fail outside the normal application startup

**Evidence:** [`PackageCache.kt:29-30`](../composeApp/src/androidMain/kotlin/fr/husi/utils/PackageCache.kt:29) declares `lateinit` services; [`PackageCache.kt:107`](../composeApp/src/androidMain/kotlin/fr/husi/utils/PackageCache.kt:107) calls `first()` on a nullable snapshot; [`PackageCache.kt:115`](../composeApp/src/androidMain/kotlin/fr/husi/utils/PackageCache.kt:115) explicitly throws when `register` was not called.

**Failure:** A background receiver, preview, test, or early activity access before registration can produce `UninitializedPropertyAccessException`, `NoSuchElementException`, or the explicit `IllegalStateException`.

**Fix:** Replace `lateinit` reads with an initialized state object, make `awaitLoad` return an empty snapshot on registration failure, and make callers handle an unavailable cache. Add startup-order tests for every entry point that accesses `PackageCache`.

### CR-8 — DNS strategy preference values can index outside the labels list

**Evidence:** [`DnsSettingsGroup.kt:146-148`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/settings/DnsSettingsGroup.kt:146) and [`DnsSettingsGroup.kt:168-170`](../composeApp/src/jvmMain/kotlin/fr/husi/ui/settings/DnsSettingsGroup.kt:168) derive an index from a preference and index `domainStrategyEntries` without checking that both lists have equal size.

**Failure:** A persisted/forward-compatible strategy value or a code change that changes the arrays independently can produce `IndexOutOfBoundsException`.

**Fix:** Resolve by value (`entries.getOrNull(index) ?: unknownLabel`) and validate the values/labels pair at construction time. Test unknown persisted values and mismatched list lengths.

### CR-9 — Android framework services are assumed non-null in auxiliary paths

**Evidence:** [`PreviewRepository.android.kt:51-54`](../composeApp/src/androidMain/kotlin/fr/husi/ui/PreviewRepository.android.kt:51) force-unwraps four `getSystemService()` calls; [`AboutScreenPlatform.android.kt:16`](../composeApp/src/androidMain/kotlin/fr/husi/ui/AboutScreenPlatform.android.kt:16) casts `getSystemService` directly to `PowerManager`.

**Failure:** These paths crash in previews, restricted profiles, vendor devices, or test contexts that omit a service or return an unexpected implementation.

**Fix:** Resolve services with nullable checks and expose an unavailable capability to the UI instead of throwing. Add fake-context tests with missing and wrong-type services.

## Prioritization

1. Fix CR-1 through CR-6 first because each contains a direct, reachable exception mechanism.
2. Add regression tests before changing shared lifecycle/database code.
3. Address CR-7 through CR-9 as defensive hardening, especially for previews, background entry points, and vendor-specific Android behavior.

## Validation boundary

This is a source-based risk assessment. It does not replace `make apk_debug`, Android instrumentation tests, or reproduction against the supplied crash log. Any item marked fixed should be removed only after a code change and a focused test (or an equivalent hosted build/test result) confirm the behavior.
