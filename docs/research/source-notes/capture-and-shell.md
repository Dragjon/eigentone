# Source notes: capture, mono and shell access

[← Back to the research index](../README.md)

The reading notes behind [System-wide audio and shell access](../system-wide-audio-and-shell-access.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer.

## Why an app can't write Android's mono setting

*Read 2026-12-18.*

URLs read:
- https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/packages/SettingsProvider/src/com/android/providers/settings/SettingsProvider.java (first 39,832 of 319,727 chars verbatim, then a model summary of the rest)
- https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/core/java/android/provider/Settings.java (chars 0-39,874 and 139,874-179,748 read; the rest was not read, and the MASTER_MONO finding comes from the model summary of the second chunk, not verbatim text)
- https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/media/java/android/media/AudioManager.java (first 39,872 of 438,461 chars verbatim, then a model summary of the rest)

Note on sourcing: the three methods in question (mutateSystemSetting, enforceRestrictedSystemSettingsMutationForCallingPackage, warnOrThrowForUndesiredSecureSettingsMutationForTargetSdk) are not in the part of SettingsProvider.java I read verbatim. Everything in Q1 comes from the model summary, so treat it as unverified until checked against source.

1. Control flow for a normal app holding WRITE_SECURE_SETTINGS, targetSdk 35, calling Settings.System.putInt(cr, "master_mono", 1) (per the summary of SettingsProvider.java):
   - mutateSystemSetting: first, `if (!hasWriteSecureSettingsPermission()) {` gates the appops check (Settings.checkAndNoteWriteSettingsOperation). A caller holding the permission skips that gate.
   - Then user resolution and an isSettingRestrictedForUser check.
   - Then enforceRestrictedSystemSettingsMutationForCallingPackage(operation, name, callingUserId), called unconditionally. Holding WRITE_SECURE_SETTINGS does NOT skip it, and the method never references that permission. Its only exemption is by UID: SYSTEM_UID, SHELL_UID, ROOT_UID.
   - Inside it, for INSERT/UPDATE: return if the name is in Settings.System.PUBLIC_SETTINGS; load the package; return if the package has PRIVATE_FLAG_PRIVILEGED; otherwise call warnOrThrowForUndesiredSecureSettingsMutationForTargetSdk(targetSdkVersion, name).
   - warnOrThrow...: `if (targetSdkVersion <= Build.VERSION_CODES.LOLLIPOP_MR1) {` only logs. For a newer target SDK, a name in PRIVATE_SETTINGS throws IllegalArgumentException ("You cannot change private secure settings."), and any other name throws IllegalArgumentException ("You cannot keep your settings in the secure settings.").
   - Result: for targetSdk 35 this should throw IllegalArgumentException, not succeed. This follows from Q2 plus the summary's description of the flow.
   - Client side (Settings.java, from the summary): Settings.System.putStringForUser only checks MOVED_TO_SECURE and MOVED_TO_GLOBAL before delegating to sNameValueCache. It does not check permissions itself.

2. MASTER_MONO (Settings.java, per the model summary of the chunk at offset 139,874). The summary gives the declaration as:
   `public static final String MASTER_MONO = "master_mono";`
   Annotations: @hide (in the Javadoc), @UnsupportedAppUsage, @Readable. No @SystemApi.
   It is in PRIVATE_SETTINGS (`PRIVATE_SETTINGS.add(MASTER_MONO);`). It is NOT in PUBLIC_SETTINGS.
   The summary did not show the PUBLIC_SETTINGS or PRIVATE_SETTINGS initializer blocks verbatim, so have a human confirm the PRIVATE_SETTINGS add line.

3. Public or @SystemApi AudioManager method for mono: NOT CONFIRMED. The verbatim part of AudioManager.java (about 9% of the file) has no mono method. The summary of the rest says no setMasterMono or getMasterMono appears in the visible text, and the unread ~298k chars could still contain one. The only mono-related hit was in the Javadoc for the deprecated startBluetoothSco(). Related hidden methods in the summary: setMasterMute(boolean, int) and isMasterMute(), both @hide and @UnsupportedAppUsage, with setMasterMute also @RequiresPermission(MODIFY_AUDIO_ROUTING). Reading the rest of AudioManager.java at offset 139,872 onward would settle this; I did not do it.

Unread: most of SettingsProvider.java (from offset 39,832 onward), most of Settings.java, and most of AudioManager.java. Offsets to continue: SettingsProvider.java 39832, Settings.java 279748, AudioManager.java 139872.

## Shizuku's API

*Read 2026-12-18.*

1. Versions (Maven Central metadata): dev.rikka.shizuku:api latest/release = 13.1.5. dev.rikka.shizuku:provider latest/release = 13.1.5. Both have the same version list, ending at 13.1.5. README Gradle snippet: def shizuku_version = (the version above), then implementation "dev.rikka.shizuku:api:$shizuku_version" and, if supporting Shizuku, implementation "dev.rikka.shizuku:provider:$shizuku_version".

2. Manifest entry (README and demo are identical in substance; the demo adds android:enabled="true" and android:exported="true"):
<provider
    android:name="rikka.shizuku.ShizukuProvider"
    android:authorities="${applicationId}.shizuku"
    android:multiprocess="false"
    android:enabled="true"
    android:exported="true"
    android:permission="android.permission.INTERACT_ACROSS_USERS_FULL" />
For multi-process apps, call ShizukuProvider.enableMultiProcessSupport() in each process that uses the API. Since v12.1.0, Sui is auto-initialized in ShizukuProvider; ShizukuProvider#disableAutomaticSuiInitialization() opts out before onCreate().

3. Binder and permission API (from DemoActivity):
- Binder listeners on the Shizuku class: Shizuku.addBinderReceivedListenerSticky(BINDER_RECEIVED_LISTENER), Shizuku.addBinderDeadListener(BINDER_DEAD_LISTENER), and removeBinderReceivedListener / removeBinderDeadListener in onDestroy. Interfaces: Shizuku.OnBinderReceivedListener and Shizuku.OnBinderDeadListener (lambdas, no args). The README also names addBinderReceivedListener(). The README says calling Shizuku methods while the binder is dead throws IllegalStateException.
- Ping: the demo calls pingBinder() on the IBinder passed to ServiceConnection.onServiceConnected (binder != null && binder.pingBinder()). It does not call a Shizuku.pingBinder(); none appears in the fetched pages.
- isPreV11(): if (Shizuku.isPreV11()) { ... } (demo's binder-received listener shows "Shizuku pre-v11 is not supported").
- Permission (README and demo):
  if (Shizuku.isPreV11()) { return false; }
  if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) { return true; }
  else if (Shizuku.shouldShowRequestPermissionRationale()) { return false; }  // user chose "Deny and don't ask again"
  else { Shizuku.requestPermission(code); return false; }
  The demo wraps this in try/catch (Throwable).
- Result listener: private void onRequestPermissionsResult(int requestCode, int grantResult), wired as Shizuku.OnRequestPermissionResultListener REQUEST_PERMISSION_RESULT_LISTENER = this::onRequestPermissionsResult; registered with Shizuku.addRequestPermissionResultListener(...) and removed with Shizuku.removeRequestPermissionResultListener(...).
- Shizuku.getUid() returns 0 for root and 2000 for ADB (README). Shizuku.getVersion() is used by the demo for version gating.

4. UserService:
- Builder (DemoActivity):
  new Shizuku.UserServiceArgs(new ComponentName(BuildConfig.APPLICATION_ID, UserService.class.getName()))
      .daemon(false)
      .processNameSuffix("service")
      .debuggable(BuildConfig.DEBUG)
      .version(BuildConfig.VERSION_CODE);
  The demo does not call tag(). The README says: "Shizuku uses tag from UserServiceArgs to determine if the User Service is same." If tag is unset, the class name is used, which is unstable after ProGuard/R8. A tag(...) call is therefore recommended but the exact tag() signature is not shown in the fetched pages.
- Calls: Shizuku.bindUserService(userServiceArgs, userServiceConnection); Shizuku.unbindUserService(userServiceArgs, userServiceConnection, true) (the third arg is remove; the 13.1.3 changelog calls it remove); int Shizuku.peekUserService(userServiceArgs, userServiceConnection) returns -1 when not running (needs API 12). The demo gates bind and unbind on getVersion() >= 10 and peek on >= 12.
- Constructors: a public no-arg constructor is required. An optional public UserService(Context context) constructor is available from Shizuku v13 and is tried first; annotate it with @Keep. The service class must implement IBinder, e.g. public class UserService extends IUserService.Stub.
- Destroy: the README says the unbind does not kill the process; implement destroy(). Its transaction code is 16777115, or 16777114 in AIDL. The demo's destroy() calls System.exit(0), and exit() calls destroy().
- ProGuard/R8: the demo has no keep rule in the fetched files (the proguard-rules.pro file is 404). The only keep is @Keep on the Context constructor. The README says the tag, not the class name, should identify the service because class names change under R8.

5. Shizuku.newProcess: The README does not say it was removed. The 13.1.1 changelog says "Prepare to remove Shizuku#newProcess, developers should have to use UserService instead." The demo does not use it. I could not verify from the metadata whether the 13.1.5 jar still exposes it.

6. README on restart: "On non-rooted devices, Shizuku needs to be manually restarted with adb every time on boot." It adds that before Android 11 a computer is required to run adb, and that "Android 11 and above have built-in wireless debugging support, and users can start Shizuku directly on the device." The README gives no further detail on how wireless debugging is started.

## Shizuku's licence and pairing, and libadb-android

*Read 2026-12-18.*

1. Shizuku license and reuse limits
- Read: https://github.com/RikkaApps/Shizuku (README). I did not fetch the LICENSE file itself.
- README: "All code files in this project are licensed under Apache 2.0"
- Restrictions, framed as Apache 2.0 section 6 terms (not a plain request):
  - "You are **FORBIDDEN** to use `manager/src/main/res/mipmap*/ic_launcher*.png` image files, unless for displaying Shizuku itself."
  - "You are **FORBIDDEN** to use `Shizuku` as app name or use `moe.shizuku.privileged.api` as application id or declare `moe.shizuku.manager.permission.*` permission."
- So the name and package restriction is real, and it is a prohibition, not a polite request. The README does not mention forks specifically.

2. How the manager starts the server on non-root Android 11+
- Read: https://github.com/RikkaApps/Shizuku/tree/master/manager/src/main/java/moe/shizuku/manager/adb (listing) and the blob pages for AdbPairingClient.kt, AdbMdns.kt, AdbClient.kt (all under manager/src/main/java/moe/shizuku/manager/adb/).
- Files in that directory (the listing is truncated, so there may be more): AdbClient.kt, AdbException.kt, AdbKey.kt, AdbMdns.kt, AdbMessage.kt, AdbPairingClient.kt, AdbPairingService.kt, AdbPairingTutorialActivity.kt, AdbProtocol.kt. I did not read AdbKey.kt, which likely builds the sslContext, or AdbPairingService.kt.
- Discovery (AdbMdns.kt): uses `android.net.nsd.NsdManager`, with `TLS_CONNECT = "_adb-tls-connect._tcp"` and `TLS_PAIRING = "_adb-tls-pairing._tcp"`. It is annotated `@RequiresApi(Build.VERSION_CODES.R)`.
- Pairing (AdbPairingClient.kt):
  - It opens a socket, then `sslContext.socketFactory.createSocket(...)` and `startHandshake()`.
  - It derives key material with `com.android.org.conscrypt.Conscrypt.exportKeyingMaterial(sslSocket, kExportedKeyLabel, null, kExportedKeySize)`, where the label is "adb-label\u0000" and the size is 64. The password is the pairing code plus that key material.
  - SPAKE2 is native: `System.loadLibrary("adb")` with external `nativeConstructor`, `nativeMsg`, `nativeInitCipher`, `nativeEncrypt`, `nativeDecrypt`, `nativeDestroy`.
  - So Conscrypt is used, via the platform-bundled copy, and SPAKE2 is in a native lib named "adb". I did not read the native source, so I cannot confirm whether it is BoringSSL. Treat that as unverified.
- Connect (AdbClient.kt): sends `host::`. If the device replies `A_STLS` and `BuildUtils.atLeast29`, it upgrades to TLS through `key.sslContext`, then authenticates with `ADB_AUTH_SIGNATURE` or the RSA public key. Otherwise it uses plain ADB auth.
- AdbClient.kt contains no references to WRITE_SECURE_SETTINGS, adb_wifi_enabled, or Settings.Global.

3. Start on boot without root (correction on the version)
- Read: https://github.com/RikkaApps/Shizuku/releases
- The matching entry is v13.6.0 (released 25 May, by vvb2060), not v13.5. Its notes say: "Support auto start without root on Android13+ when connected to a trusted WiFi". v13.5.x has no such entry (v13.5.0 through v13.5.4 cover rish, Android 14 QPR3 beta 2, and similar).
- The release notes do not describe the mechanism. I did not find WRITE_SECURE_SETTINGS or adb_wifi_enabled in the three adb files I read, and I did not locate the boot-start code. So I cannot confirm that it toggles adb_wifi_enabled or how it discovers the port. The mDNS discovery in AdbMdns.kt is the only related evidence I have.

4. libadb-android
- Read: https://github.com/MuntashirAkon/libadb-android (README), https://github.com/MuntashirAkon/libadb-android/tags, and https://github.com/MuntashirAkon/libadb-android/blob/master/libadb/build.gradle
- License: README says "Dual licensed under the terms of GPL-3.0-or-later or Apache-2.0 license", and it adds "this library has an LGPL dependency which may go against the policy of some organizations".
- Coordinates (from README, JitPack): `com.github.MuntashirAkon:libadb-android:3.1.1`. Repositories: `maven { url "https://jitpack.io" }`. The build.gradle declares group `io.github.muntashirakon`, artifactId `libadb`, version 3.1.1.
- Latest tag: 3.1.1 (Dec 8, 2025), per the tags page. I did not check whether a newer tag exists beyond what the page showed.
- Pairing and TLS: README lists `pair(host, port, pairingCode)` and says "After the pairing, you can connect to ADB via the usual connect() methods". It also lists `connectTls(Context, timeout)`, described as "(SDK 16+) ... TLS (from Android 9)".
- Conscrypt: the README recommends it as an app dependency, `implementation 'org.conscrypt:conscrypt-android:2.5.3'`. It says: "Conscrypt supports only API 9 (Gingerbread) or later, meaning you cannot use ADB pairing or any TLSv1.3 features in API less than 9." The library's build.gradle does not include Conscrypt.
- Dependencies in libadb/build.gradle:
  - `androidx.annotation:annotation:1.9.1`
  - `org.bouncycastle:bcprov-jdk15to18:1.87`
  - `com.github.MuntashirAkon.spake2-java:spake2-java:3.0.0`
  - Test only: `junit:junit:4.13.2`
- Size impact: not stated.
- Caveat from the README: "This library has never gone through a security audit."

5. SSLSockets.exportKeyingMaterial
- Read: https://developer.android.com/reference/android/net/ssl/SSLSockets
- The class SSLSockets is "Added in API level 29". The method exportKeyingMaterial is "Added in API level 31". Its RFC 5705 behaviour is described in the page.
- For reference, isSupportedSocket and setUseSessionTickets are API 29. setEchConfigList is API 37.
- Implication: if minSdk is below 31, the platform method is unavailable. Shizuku uses the Conscrypt equivalent instead.

## Apps with a volume for each app

*Read 2026-12-18.*

1. noel-digital-fan/volume_plus_plus (Volume++, MIT). Read: https://github.com/noel-digital-fan/volume_plus_plus
- Per-app volume: a privileged helper (Shizuku at shell UID, or root via libsu). The README says it exposes "hidden `AudioManager`/`AudioPlaybackConfiguration` APIs for per-player volume, activity and process liveness." One slider per currently-playing app.
- Boost: global, not per-app. `MediaBooster` is "a `LoudnessEnhancer` on the global output mix, applied through the privileged service." The README says `MODIFY_AUDIO_SETTINGS` is not enough; the global output mix needs `MODIFY_AUDIO_ROUTING`, so it goes through Shizuku or root.
- Trigger and range: at media 100%, two Volume Up presses engage boost in 5-point steps. Ceiling is 120–150% in Overlay, default 120%. Each 5 points is 1.5 dB (120% = +6 dB, 150% = +15 dB). A held key never engages it.
- Limitations: "higher gain can distort." Boost clears below 100% or on output change. Per-app sliders need Android 13+. Mixing (TAKE_AUDIO_FOCUS appop) can make apps freeze, replay ads, or lose media controls.
- Per-app memory: levels are "re-applied as the app's audio players churn" and stored across restarts. Turning an app back to 100% forgets it. This implies per-app levels stop at 100%, but the README does not say so directly.
- Source tree not browsed; the README names classes but links to no source files.

2. llcloud AppVolume (Pro app). Read: https://llcloud.app/appvolume/
- Mechanism not named. Needs "one permission that only the phone's developer tools can give," granted through Wireless debugging pairing. Also works with Shizuku or root. "Does not use an accessibility service."
- Per-app: each app gets a slider "from silent to full," plus mute. Levels are remembered and reapplied.
- Boost: Pro only. "Boost a quiet app or video up to 200%, without touching the rest." Screenshot caption: "Maps boosted to 200%." Page does not say whether LoudnessEnhancer or another effect is used.
- Limitations: some low-latency games cannot be changed, and the app says so. "A split second at its normal volume before your level applies." Works with "most apps that play sound, but not all."
- Free tier covers three apps. Pro adds per-app balance and "Even out loudness" (Gentle/Strong). Requires Android 11+.

3. Google Play listing. Read: https://play.google.com/store/apps/details?id=app.llcloud.appvolume&hl=en
The fetch returned about 38 characters, so the listing was unreadable. Re-sending the URL would likely fail the same way. The llcloud page is the best available description.

4. broknhrt2562/finevolume (Apache-2.0). Read: https://github.com/broknhrt2562/finevolume
- Per-app: "Independent App Sliders" for "running audio apps" in the expanded panel. Real-time tracking of start, pause, and finish.
- Mechanism: "Deep Shizuku Audio Hook" that "attenuates audio sessions directly at the Android audio framework level." The architecture names an "IPlayer Binder Hook" in `ShizukuPlayerBackend`. It does not say how sessions are found.
- Boost: none. All descriptions are attenuation only. The 120-step precision applies to the media stream, not to a boost above 100%.
- Limitations for per-app volume are not stated. Pause Mode exists for banking apps that block accessibility services.
- Source tree not browsed; README is the only basis.

## RootlessJamesDSP: its README

*Read 2026-12-18.*

The README doesn't describe how it silences apps, or its permissions.

(1) Silencing the original audio: not documented. The README never says how the original (unprocessed) audio is muted, and it does not mention AudioPolicy, session effects, or muting. The only mechanism hint is its "Differences" section: "RootlessJamesDSP uses a bunch of tricks to gain full access to the audio stream of other apps." It adds: "This is done via Android's internal audio capture." The limitations also say "Apps blocking internal audio capture remain unprocessed (e.g., Spotify, Google Chrome)", which implies the processed copy replaces the output for captured apps, but it gives no mechanism.

(2) Permissions and consent: not documented. The README does not mention Shizuku, adb, DUMP, PROJECT_MEDIA, RECORD_AUDIO, or a screen-capture consent dialog, and it does not say whether consent is needed each time. The only setup-related text is for Android 15+: "To fix this enabling "Disable screen share protetion" in developer options is necessary" (sic, typo is in the original). It also lists "Notifications (and probably other things) get hidden by the system."

(3) Limitations, verbatim list:
- "Apps blocking internal audio capture remain unprocessed (e.g., Spotify, Google Chrome)"
- "Cannot coexist with (some) other audio effect apps (e.g., Wavelet and other apps that make use of the `DynamicsProcessing` Android API)"
- "Increased audio latency"
Other stated points:
- Unsupported: Spotify (patch exists), Google Chrome, SoundCloud.
- Spotify requires a ReVanced patch named "Remove screen capture restriction". The patch "cannot remove capture restrictions for apps that use the native AAudio C++ API for playback."
- Android 15+: the screen-share protection note above, and notifications being hidden.
- Tested on Samsung Galaxy S20+ (Android 12), AOSP emulator (Android 10-13), Pixel 6 Pro (Android 13), Pixel 6a.
- The README says nothing about Bluetooth.
- Root/Magisk version: "All the limitations mentioned above are **not relevant** for the magisk/root version."

(4) Latency: the README only says "Increased audio latency". It gives no figures or measurements.

Not covered: the README does not give setup steps for the app itself, and the Spotify and ReVanced sections were not checked against any other source. For the mechanism, permissions, and consent questions, the app's source code would be needed; the README does not answer them.

## RootlessJamesDSP: sessions

*Read 2026-12-19.*

URLs read (all HTTP 200):
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/README.md
- https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp
- https://github.com/timschneeb/RootlessJamesDSP (repo root)
- https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session
- https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/rootless
- https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/dump
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/rootless/RootlessSessionManager.kt
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/rootless/SessionRecordingPolicyManager.kt

1. README: requirements, permissions, limits
- Permissions: the README names no permission (DUMP, PROJECT_MEDIA, WRITE_SECURE_SETTINGS or other). It has no adb or Shizuku instructions and says nothing about one-time setup versus a continuously running Shizuku or adb. Unverified.
- Mechanism: it says the app uses "Android's internal audio capture" for access to other apps' streams. It does not say how the original audio is silenced.
- Limitations: apps that block internal capture "remain unprocessed" (Spotify and Google Chrome are named); apps using the DynamicsProcessing API cannot coexist (Wavelet is named); "Increased audio latency" with no figure.
- Android: tested on Android 10 to 13 (AOSP emulator), Android 12 (Galaxy S20+), and Android 13 (Pixel 6 Pro and 6a). On Android 15 and up, notifications are hidden by the system; the fix is enabling "Disable screen share protetion" (the README's spelling) in developer options.
- Calls: not mentioned.
- Spotify needs a ReVanced patch, "Remove screen capture restriction", to lift the capture block.
- BUILD_ROOT.md covers a Magisk root variant, which the README says does not have these limitations.

2. Muting and capture code
- Not found in any file read. None of them mention AudioEffect, DynamicsProcessing, Equalizer, Volume, AudioPlaybackCaptureConfiguration, MediaProjection, AudioPlaybackConfiguration, or dumpsys, so the muting route is unknown.
- RootlessSessionManager.kt: holds a RootlessSessionDatabase and a SessionRecordingPolicyManager. handleSessionDump calls dumpManager.dumpCaptureAllowlistLog(), so session data comes from a dump via DumpManager. onDumpMethodChange clears both databases.
- SessionRecordingPolicyManager.kt: maps package names to entries holding a UID and an isRestricted flag. getRestrictedUids() returns UIDs of restricted apps. addSessionPolicy skips the app's own package. It tracks capture permission only; it does not mute.
- Session discovery: the session/dump package suggests a DumpManager-based dump; DumpManager.kt was not read, so the exact command is unverified.
- Unread files to check next: session/dump/DumpManager.kt, the session/dump/data and session/shared folders, and the service folder (likely the audio service doing capture and muting).

3. Setup docs
- The repo root has no SETUP.md, FAQ or docs folder. BUILD_ROOT.md covers the root route only. fastlane and .github were not read.
- The README is the only setup-related text I read, and it has no adb commands.

## RootlessJamesDSP: capture service and setup

*Read 2026-12-19.*

URLs read this turn (all HTTP 200):
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/service/RootlessAudioProcessorService.kt
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/dump/DumpManager.kt
- https://raw.githubusercontent.com/timschneeb/RootlessJamesDSP/master/app/src/main/res/values/strings.xml (truncated at 39,886 of 57,188 characters; the rest was a model summary, so those parts are not verbatim)
Not read: the service folder listing, and session/dump/provider (the dumpsys command strings live there).

1. RootlessAudioProcessorService.kt (@RequiresApi Q)
- No DynamicsProcessing, Equalizer, Volume or other AudioEffect is created, in this file or in the sessions files read earlier.
- Capture: `AudioPlaybackCaptureConfiguration.Builder(mediaProjection!!)` with `.addMatchingUsage(AudioAttributes.USAGE_MEDIA)`, then `USAGE_GAME` and `USAGE_UNKNOWN`.
- Exclusions: `excluded.forEach { configBuilder.excludeUid(it) }`. The list holds restricted UIDs (when "Exclude unsupported apps" is on, from `getRestrictedUids()`), blocked-app UIDs from the Room database, and `Process.myUid()`.
- Capture is not `AudioPlaybackCaptureConfiguration` alone: `AudioRecord.Builder().setAudioPlaybackCaptureConfig(...)`.
- Output: an AudioTrack with `setUsage(AudioAttributes.USAGE_UNKNOWN)` and `setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE)`. The loop reads from the recorder, calls `engine.processFloat` or `engine.processInt16`, then writes to the track.
- Muting: none in this file. The loop only runs capture, process and play. Whether the original stream is silenced elsewhere remains unknown.
- Session discovery is not in this file; it uses `sessionManager.pollOnce(false)` and `sessionDatabase`.
- The service runs as a foreground service with `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`.

2. DumpManager.kt
- Enum `Method`: `AudioPolicyService(0)`, `AudioService(1)`, `AudioFlingerService(2)` ("Only used for debugging"). Providers are `AudioPolicyServiceDumpProvider`, `AudioServiceDumpProvider`, `AudioFlingerServiceDumpProvider`, all in `session/dump/provider`, which I did not read. So the exact dumpsys command text is unverified.
- `dumpSessions()` tries the preferred method first. It falls back to the other providers only if that dump has no sessions (`allowFallback` is true by default).
- `dumpCaptureAllowlistLog()` always uses `AudioPolicyService`, with the comment "Only AudioPolicyService contains this data".
- Default `activeDumpMethod` is `Method.AudioPolicyService`. The preference strings say "AudioService dump (recommended)" for `session_detection_method_audioservice`.
- The DUMP permission: onboarding requires it, and the code's `DumpManager` depends on it. The grant command is in strings.xml (below).
- No permission check appears in DumpManager.kt.

3. Setup commands (strings.xml)
- DUMP: `pm grant %s android.permission.DUMP` (string `onboarding_adb_manual_step4`, run in WebADB's Interactive Shell; `%s` is the app package).
- PROJECT_MEDIA: `appops set %s PROJECT_MEDIA allow` (`onboarding_adb_manual_step5b_required`). The string describes it as "permanent permission to project audio".
- Optional: `appops set %s SYSTEM_ALERT_WINDOW allow` (`onboarding_adb_manual_step5c`), for auto-start.
- Shizuku route: `onboarding_adb_shizuku_open_instruction` says to use "Start via Wireless Debugging" and then start the Shizuku server. The app needs Shizuku version 11 or later.
- ADB route: the web tool is at https://app.webadb.com, with USB debugging enabled.
- Shizuku option (rootless flavor): "Recommended", "No external computer required", "Android 11+ only".
- ADB option (rootless flavor): "Computer and USB cable required", "Android 10+ supported".
- Failure string: "The DUMP permission has not been granted." and "The PROJECT_MEDIA permission has not been granted."
- Permission-check strings: `onboarding_adb_dump_permission_not_granted` and `onboarding_adb_project_media_not_granted`.
- Android 15 (summary of the unread part of strings.xml): `android_15_screenshare_keyguard_warning` says PROJECT_MEDIA "must be granted using Shizuku or ADB". `android_15_screenshare_warning` says to enable "Disable screen share protections".
- Settings strings: `session_exclude_restricted_off` is "Apps blocking audio capture stay muted (default Android behavior)". This suggests blocked apps are muted by the system, but the code does not show how.
- Legacy mode: `audio_format_processing_legacy_on` is "Attach globally to session 0 (deprecated)". `audio_format_processing_legacy_off` is "Attach to each app individually". This implies per-session effect attachment in some mode, but the code for it was not read.
- Limitations strings: `limit_hw_accel` says HW-accelerated playback "may sometimes cause duplicated audio". `limit_detect_delay` says "duplicated or cut-off audio" for about 250 ms after a new session opens.

Open items:
- Exact dumpsys command strings: read `session/dump/provider/*.kt`.
- Where original audio is muted: search `session/dump/data` and `session/shared`, and the interop/JamesDspLocalEngine code (not in the service file).
- Confirm whether `DUMP` and `PROJECT_MEDIA` persist across reboots. The strings say "permanent" only for PROJECT_MEDIA.

## Playback capture and duplicated audio

*Read 2026-12-19.*

Read: https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/media/java/android/media/AudioPlaybackCaptureConfiguration.java (HTTP 200). I did not read the android10-release tag, so this covers master only.

- In createAudioMix(AudioFormat) the flags are LOOP_BACK | RENDER, not LOOP_BACK alone. The line is `.setRouteFlags(AudioMix.ROUTE_FLAG_LOOP_BACK | AudioMix.ROUTE_FLAG_RENDER)`.
- The method's Javadoc says it "routes audio back into the app while still playing it from the speakers."
- So captured audio keeps playing on the device. Capture adds a copy and does not divert the original. Silencing the original has to be done separately.

#### 2. RootlessJamesDSP: how the original audio is silenced

Not found. I listed the directories but did not open any raw source file, so I cannot quote a mute mechanism. What the listings show:

- session/shared: BaseSessionDatabase.kt, BaseSessionManager.kt. https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/shared
- session/rootless: RootlessSessionDatabase.kt, RootlessSessionManager.kt, SessionRecordingPolicyManager.kt. https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/rootless
- session/dump/data: AudioPolicyServiceDump.kt, AudioServiceDump.kt, IDump.kt, ISessionInfoDump.kt, ISessionPolicyInfoDump.kt, PackageServiceDump.kt. https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/session/dump/data
- interop: JamesDspLocalEngine.kt, JamesDspRemoteEngine.kt, JamesDspWrapper.kt, ProcessorMessageHandler.kt, and others, plus a structure subdirectory. https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/interop
- service: RootlessAudioProcessorService.kt, RootAudioProcessorService.kt, BaseAudioProcessorService.kt, and others. https://github.com/timschneeb/RootlessJamesDSP/tree/master/app/src/main/java/me/timschneeberger/rootlessjamesdsp/service

No file is named Muted* or *Mute*. The likeliest candidates to read next are RootlessSessionManager.kt, SessionRecordingPolicyManager.kt and RootlessAudioProcessorService.kt, under the same directories. I have not fetched their raw contents.

#### 3. RootlessJamesDSP issues on duplicated audio

Searches read: https://github.com/timschneeb/RootlessJamesDSP/issues?q=duplicated+audio (3 results) and https://github.com/timschneeb/RootlessJamesDSP/issues?q=double+audio (0 results).

- #263 "Working but duplicate audio." (open, opened Dec 21, 2024). The reporter says the audio is "duplicated (one with effects and another without)". A user on Oct 3, 2025 reported "a delay about half a second between the two signals" with YouTube. A user on Jun 25, 2026 reported the same on Android TV 14. https://github.com/timschneeb/RootlessJamesDSP/issues/263
- #218 "Duplicated audio in Jellyfin and Firefox" (closed Jun 25, 2024). A commenter suggested: "change audio api tecommended to the non recommended one". The reporter said "I think it helped, thanks!" and closed it. https://github.com/timschneeb/RootlessJamesDSP/issues/218
- #178 "After turning on the rootless James DSP in the Pixel experience, the audio is duplicated several times" (opened Sep 11, 2023). Seen in search results only; I did not open it. https://github.com/timschneeb/RootlessJamesDSP/issues?q=duplicated+audio

No maintainer explanation of the cause appeared in #263 or #218, and the maintainer (timschneeb) did not reply in any issue I read. The only workaround is the user-reported audio API change in #218.

## Audio policies and lent shell permissions

*Read 2026-12-19.*

URLs read (all raw.githubusercontent.com/aosp-mirror/...):
- platform_frameworks_base/master/services/core/java/com/android/server/audio/AudioService.java (chars 0-39851 verbatim; 139851-179702 verbatim; 239851-279702 verbatim; the rest only as summary)
- platform_frameworks_base/master/media/java/android/media/audiopolicy/AudioPolicy.java (0-39859 verbatim; createAudioRecordSink only as summary)
- platform_frameworks_base/master/core/java/android/app/UiAutomation.java (0-39873 verbatim; rest summary only)
- platform_frameworks_base/master/services/core/java/com/android/server/am/ActivityManagerService.java (0-39844, 139844-179688, 239844-279688 verbatim; rest summary only)

NOT READ: platform_frameworks_av/master/services/audiopolicy/service/AudioPolicyInterfaceImpl.cpp returned HTTP 404 Not Found. A 404 is permanent, so retrying this URL would fail the same way. I did not try the android.googlesource.com mirror because the fetch rules forbid working around a failed fetch.

Question A (AudioPolicy ownership and removal)
1. Not answered. I did not reach registerAudioPolicy or class AudioPolicyProxy in AudioService.java. Across the three chunks I read, neither appeared, and the summaries did not find them either. So I cannot confirm which binder is passed to linkToDeath, whether the permission checks use Binder.getCallingUid(), or whether a uid is stored. The method names I did see are not relevant to this question.
2. Not answered. This depends on the unread part of AudioService.java.
Client-side only (AudioPolicy.java, verbatim): policyReadyToUse() calls checkCallingOrSelfPermission(MODIFY_AUDIO_ROUTING) and checkCallingOrSelfPermission(CALL_AUDIO_INTERCEPTION), and also checks mProjection.getProjection().canProjectAudio(). It logs "needs MODIFY_AUDIO_ROUTING or MediaProjection that can project audio." This runs in the app process, not in the server, so it is not the server-side answer.

Question B (recording from a policy mix)
3. Summary only, not verbatim: createAudioRecordSink builds an AudioRecord with setInternalCapturePreset(MediaRecorder.AudioSource.REMOTE_SUBMIX) and addTag("addr=" + mix.getRegistration()). The tag is the mix's registration ID, not a physical device. Check this against the source before relying on it.
   Verbatim from checkMixReadyToUse: "Invalid AudioMix: not defined for capturing playback" (the capture path requires MIX_TYPE_PLAYERS).
4. Not answered. AudioPolicyInterfaceImpl.cpp returned 404. I have no evidence for the permission check or any uid exception.

Question C (UiAutomation delegation)
- Verbatim, UiAutomation.java: adoptShellPermissionIdentity() calls mUiAutomationConnection.adoptShellPermissionIdentity(Process.myUid(), null). The overload with permissions calls the same method with the permission list. Both are "Calling out without a lock held."
- Verbatim, UiAutomation.java: dropShellPermissionIdentity() calls mUiAutomationConnection.dropShellPermissionIdentity().
- Verbatim, UiAutomation.java Javadoc: "Note that your permission state becomes that of the shell UID" (the shell identity replaces, not combines with, the app's permissions).
- In the verbatim part of UiAutomation.java, I saw no DeathRecipient and no check on instrumentation. The server-side logic is in the IUiAutomationConnection implementation, which I did not fetch.
- startDelegateShellPermissionIdentity / stopDelegateShellPermissionIdentity: not found in the ActivityManagerService.java chunks I read (the summaries also did not find them). Not answered.
- Verbatim, ActivityManagerService.java, getProcessMemoryInfo(): "instr.mSourceUid == SHELL_UID || instr.mSourceUid == ROOT_UID". This shows an ActiveInstrumentation record stores a source uid, which indicates shell-started instrumentation is tracked.
- Verbatim, ActivityManagerService.java, handleAppDiedLocked(): when the app dies while instrumented, the code calls finishInstrumentationLocked(app, Activity.RESULT_CANCELED, info) with info.putString("shortMsg", "Process crashed."). The instrumentation finishes as a result of the process death.
- Summary only, not verbatim: setUserIsMonkey() requires the caller's active instrumentation to have a UiAutomationConnection (error text: "Only an instrumentation process with a UiAutomation can call setUserIsMonkey").

To finish: continue AudioService.java from offset 279702 (registerAudioPolicy and AudioPolicyProxy are in the unread range), and ActivityManagerService.java from offset 379688 (the delegation methods are in the unread range). The IUiAutomationConnection implementation also needs fetching, and its file path is not confirmed.

## Helpers that die with adbd

*Read 2026-12-19.*

1. Shizuku native starter (RikkaApps/Shizuku)
- These paths do not exist. https://github.com/RikkaApps/Shizuku/blob/master/starter/src/main/jni/starter.cpp returned HTTP 404, and so did https://raw.githubusercontent.com/RikkaApps/Shizuku/master/starter/src/main/jni/starter.cpp. Neither is worth retrying.
- The starter/ tree has no jni/ directory. Its contents are starter/build.gradle, starter/.gitignore, starter/src/main/AndroidManifest.xml, and starter/src/main/java/moe/shizuku/starter/ (containing ServiceStarter.java and util/).
- I read starter/src/main/java/moe/shizuku/starter/ServiceStarter.java. It does none of the following: move its process out of adbd's cgroup, write any cgroup.procs or uid_0 path, call setsid, fork, or ignore SIGHUP. It is a Java launcher for user services that sends a binder back to the manager app. Its only Android version check is in a static block that picks JDWP debug arguments: SDK >= 30 uses `-XjdwpProvider:adbconnection`, SDK >= 28 uses `-XjdwpProvider:internal`, and anything older uses `-agentlib:jdwp=...`. Process naming is done with `--nice-name='%s'`, formatted as `packageName:suffix`.
- I did not find the native server starter. I did not guess further URLs, so I cannot say from the repo how the server's cgroup move, daemonizing, or process name is implemented.
- URLs read: https://github.com/RikkaApps/Shizuku/tree/master/starter , https://github.com/RikkaApps/Shizuku/tree/master/starter/src/main , https://github.com/RikkaApps/Shizuku/tree/master/starter/src/main/java/moe/shizuku/starter , https://raw.githubusercontent.com/RikkaApps/Shizuku/master/starter/src/main/java/moe/shizuku/starter/ServiceStarter.java

2. https://github.com/kuomartin/MoonClicker/issues/234 (title: "Android 17 VirtualDevice host: field notes (Samsung adbd restarts, cgroups, CDM)"; opened by YegorkaPomidorka, closed as completed by kuomartin on Dec 17, 2026)
- adbd process group: "A process started over ADB (... and Shizuku's server when started via ADB/wireless debugging) lives in adbd's process group." The reporter says everything in that group is killed silently when adbd restarts, with no crash or log.
- Samsung adbd restarts: "On Samsung, adbd is restarted every time a USB cable is plugged in or out." Observed on an SM-S942B (Android 17) with 5 successful restarts in 2 minutes. With USB debugging on, adbd returns on a new wireless-debugging port, found via mDNS. With only wireless debugging on, adbd stays down until the user toggles it.
- Shizuku's cgroup move on Android versions: the issue does not list which versions it works on. It only says: "Shizuku's approach of moving the server out of adbd's group doesn't work on 17."
- Why it fails on 17: "shell can't write to any cgroup.procs, and /acct doesn't exist." The issue does not explicitly name the error or the permission.
- Maintainer reply: point 5 (VirtualDevice awake with screen off) is tracked in #237, and VirtualDevice will be made the default on Android 17. No fix for the cgroup or restart problem is mentioned.
- URL read: https://github.com/kuomartin/MoonClicker/issues/234 (fetched via the page, not the README).

3a. https://github.com/RikkaApps/Shizuku/issues/2475 (title: "shizuku_server killed on wake from doze — Samsung S22, One UI 8, Android 16"; status: Open; Shizuku 13.6.0, ADB mode)
- Shared cgroup: the reporter states "shizuku_server shares the exact same cgroup as adbd: /system/uid_0/pid_13048 (cgroup v2)". The reporter says the kill happens about 6 s after waking from doze under OOM pressure. No lmkd killinfo, tombstone, or logcat trace was found. Also reproducible when toggling USB debugging (adbd restart).
- SIGHUP: not mentioned in this issue.
- Fixes: none confirmed. The reporter's hypothesis is that One UI 8 cleans up the uid_0 cgroup during the doze wake cycle, which is unverified. A user (ProbablyM-S, Dec 14) said the cause was Samsung Auto Blocker. Another (Suncatcher, Dec 15) replied they do not use Auto Blocker. ProbablyM-S then said it is a One UI feature enabled by default, without naming the setting. The reporter planned a watchdog script but doubted it could run as root.
- URL read: https://github.com/RikkaApps/Shizuku/issues/2475

3b. https://github.com/thejaustin/ShizukuPlus/wiki/ShizukuPlus-Knowledgebase
- Note that this is a fork (ShizukuPlus, package af.shizuku.plus.api), not upstream Shizuku. Its claims do not necessarily apply to RikkaApps/Shizuku.
- Shared cgroup and SIGHUP: under "Service disconnects immediately when unplugging USB / OTG cable", it says child processes of adbd's cgroup "receive SIGHUP and are terminated by Android init." This is the page's explanation, not verified.
- Fix described: "The updated starter binary isolates shizuku_plus_server into an independent cgroup (setsid(), switch_cgroup(), and ignores SIGHUP)." The page does not give the cgroup paths, the Android versions, or any cgroup.procs detail.
- Other fixes it lists: set `persist.adb.tcp.port 5555` and `adb_allowed_connection_time 0`. Use `adb tcpip 5555`. Set Default USB configuration to "No data transfer". Enable "Disable adb authorization timeout".
- Related: "Android 16+ restricts writes to /data/local/tmp from the ADB shell."
- URL read: https://github.com/thejaustin/ShizukuPlus/wiki/ShizukuPlus-Knowledgebase

Additional URL read: https://raw.githubusercontent.com/kuomartin/MoonClicker/master/README.md (not requested, used only to check the Android 17 notes; it says VirtualDevice displays sleep with the main screen on Android 17).

Caveat: the 2475 issue and the ShizukuPlus wiki are both secondary and unverified. The only Shizuku source I read in the upstream repo is the Java ServiceStarter, which has no cgroup logic.

## Wireless debugging: CVE-2026-0073 and keeping Shizuku running

*Read 2026-12-19.*

1. Android Security Bulletin, May 2026
URL read: https://source.android.com/docs/security/bulletin/2026/2026-05-01 (HTTP 200, published May 4, 2026, updated May 7, 2026)
- Yes, CVE-2026-0073 is listed.
- Component: System. It is also listed under "Google Play system updates" as subcomponent "adbd".
- Severity: Critical.
- Type: RCE (remote code execution).
- Description: "remote (proximal/adjacent) code execution as the shell user", with no user interaction needed.
- Affected AOSP versions: 14, 15, 16, 16-qpr2.
- Reference: A-469080888 (AOSP commit 842d331f9e5fb10770a09379e19240daea057dba in platform/packages/modules/adb).
- Fixed by security patch level 2026-05-01 or later. The bulletin says the patch level "2026-05-01 or later address all of these issues."

2. Shizuku discussion #462
URL read: https://github.com/RikkaApps/Shizuku/discussions/462 (HTTP 200). The page was truncated at about 40k of 96k characters. The rest is a model-extracted summary, not verbatim text, so the points below marked "summary" are unverified.
- Verbatim: the original post (Knud3, Apr 1, 2024, updated 2026-05-29) is titled "Automatically activate Shizuku in Android 14+ (non-root)". It runs a Termux script that starts Shizuku over wireless debugging, then turns wireless debugging off. The script comment says "Disable wireless debugging, because it is not needed anymore."
- Verbatim: the same post says wireless debugging is automatically disabled and that Shizuku needs it only once per reboot. This implies the server keeps running after wireless debugging is switched off.
- Verbatim: a later comment (Willie169, Feb 25, 2026) has a watchdog that checks `shizuku.isRunning()` and then sets `adb_wifi_enabled` to 0. It also sets `adb_enabled` to 1 in code: `Settings.Global.putInt(resolver, "adb_enabled", 1);`. This is the only verbatim mention of adb_enabled I found in the part I read.
- Verbatim devices: a Poco device on Android 14 (onoakino, Dec 2024), and a comment saying Android 12 and later is needed for a SystemUI Tuner workaround.
- Summary (unverified, from the unread ~56k characters): a commenter says running the script "appears to kill the Wireless Debugging (WSD) service". The summary also mentions a "Galaxy watch" and a garbled "used debugging" line. It says no mention of Samsung by name, and no mention of adbd restarting when a USB cable is plugged in. I did not verify these claims in the unread part.

3. Shizuku issue #864
URL read: https://github.com/RikkaApps/Shizuku/issues/864 (HTTP 200, opened Dec 31, 2024, by louis-br)
- Workaround: after an adb connection is set up, run `adb tcpip 5555`. The issue says this "will disable 'debugging over wifi', however you can now connect over the network or localhost on that port." It says "You don't need to be on a network or wifi for this."
- Setup: Android 14 (OneUI 6.1), Samsung S21 5G, Shizuku 13.5.4.
- Security caveats: the author writes "I'm not sure this makes adb more exposed security-wise." The issue ends with "Security note: would be nice to know if it's safe to run that way, or otherwise limit incoming connections to localhost."
- Jun 13, 2026 comment (isbur) adds a step: after `adb tcpip 5555`, bootstrap Shizuku with `adb shell /data/app/<path>/libshizuku.so`. That comment does not raise security concerns. No maintainer reply appears on the page.

4. Google considers blocking localhost ADB (Shizuku impact)
- https://windowsforum.com/news/google-considers-blocking-android-localhost-adb-threatening-shizuku.440592/ returned HTTP 403 Forbidden. The body was not retrieved.
- https://hitreader.com/post/when-android-tightens-adb-why-on-device-adb-could-break/ returned HTTP 404 Not Found.
- Both failures are permanent for these URLs. Sending them again would fail the same way. I could not determine the change, the Android version, the source, or its status, and I have not filled that in from memory. Someone would need to find another source for this item.

5. die-net PR #63
URL read: https://github.com/die-net/phoneapi/pull/63 (HTTP 200, no redirect reported). The page itself is titled and labelled as die-net/fingertipsmcp PR #63, merged Nov 6, 2026, by aaron42net. The repo name differs from the URL, so GitHub may have served the renamed repo.
- The PR says: "Android turns wireless debugging off when the access point changes, even on the same network."
- It says: "`AdbDebuggingManager` compares the BSSID, and it trusts networks by BSSID too, so each access point needs "Always allow" once."
- Evidence cited: an Android 12 test phone logged `Detected wifi network change. Disabling adbwifi.` The PR refers to docs/device-notes.md for this. I did not read that file.
- The PR itself is a retry-loop fix in the phone app, not a BSSID change. It notes it was not checked "a real roam between access points, or this fix on a phone."
