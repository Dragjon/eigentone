# System-wide audio and shell access

[← Back to the research index](README.md)

How Eigentone reaches every app's sound without root, and what else was looked at. The longer notes are in [capture and shell access](source-notes/capture-and-shell.md).

## Mono

- Android's mono switch is the setting `master_mono`. It's private, so only the system, root and the shell can write it.
- **An app holding `WRITE_SECURE_SETTINGS` still can't.** It fails with "You cannot change private secure settings" (tested on a Galaxy A54). The guides that say otherwise are wrong for this setting.
- Samsung's own mono "depth" isn't offered to anyone else.
- An app's effects handle each channel separately, so they can't mix left into right.

Eigentone now mixes mono itself and leaves Android's switch alone.

## Two ways to capture

| | Android's playback capture | The shell's audio policy |
|---|---|---|
| Original sound | Keeps playing, so it's heard twice unless muted some other way | Goes to Eigentone instead |
| Permission | A screen capture prompt | Shell access |
| Apps that refuse capture | Left out, such as Spotify and Chrome | Spotify was captured |
| Used by | [RootlessJamesDSP](https://github.com/timschneeb/RootlessJamesDSP) | Eigentone, [scrcpy](https://github.com/Genymobile/scrcpy) in part |

Android's capture sets `LOOP_BACK | RENDER`, meaning a copy (read in its [code](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/media/java/android/media/AudioPlaybackCaptureConfiguration.java)). How RootlessJamesDSP silences the original wasn't found in the files read, and its users do [report hearing both](https://github.com/timschneeb/RootlessJamesDSP/issues/263). One user reports [about half a second of delay](https://github.com/timschneeb/RootlessJamesDSP/issues/201).

Details that took time to find:

- The shell's "privileged" capture is limited to 16 kHz. The ordinary one isn't.
- The policy matches media, games and unknown usage, and has to leave out the shell's own sound.
- **Two stages at once capture each other, and everything goes silent** (seen twice on a Galaxy A54). Only one may ever run.
- A policy that only renders loses to the stage's loopback for the same app. This is why sending one app to another output was dropped.
- When the stage's owner dies, Android tells apps that headphones were unplugged, so players pause.

## Keeping access when wireless debugging goes off

1. A helper started over wireless debugging lives in the debugging service's process group. When that service stops, the helper dies.
2. Android switches wireless debugging off when Wi-Fi drops, and also when the phone moves to another access point of the same network (read in Android's code, and [reported](https://github.com/die-net/phoneapi/pull/63) by others).
3. On Android 16 the shell can't leave that group (tested). On Android 17 it's [reported](https://github.com/kuomartin/MoonClicker/issues/234) to be blocked too. Samsung is said to restart the service whenever a USB cable goes in or out.

**The way round it.** The helper runs `am instrument --no-restart`, which lends the shell's permissions to Eigentone's own process. They last until that process ends, even with wireless debugging off. On a Galaxy A54 with Android 16 the stage kept recording for four minutes with Wi-Fi off.

- Without `--no-restart`, Android force-stops the app first.
- Lending gives **permissions**, not the shell's identity. Private settings check identity, so `master_mono` and `master_balance` still can't be written.
- An app update or a restart ends it. The helper then lends again, which takes about 29 seconds after a restart (measured).
- Only one app at a time can be lent permissions this way.

Turning USB debugging on also keeps a helper alive, but that was too much to ask of people. `adb tcpip 5555` was ruled out because it opens an unencrypted port to the network.

## Pairing on the phone

- The steps are TLS, then SPAKE2 with the code, then AES-128-GCM. The key material comes from `SSLSockets.exportKeyingMaterial`, which needs Android 12. Android 11 needs reflection.
- A key in Android's keystore needs `PURPOSE_DECRYPT` with no padding and PKCS1, or pairing fails with `INCOMPATIBLE_PADDING_MODE`.
- The port is announced over mDNS, though not always. Eigentone falls back to trying ports 30000 to 65535 on the phone itself.
- `adb exec:` kills background jobs as it returns. Ending the start command with `& sleep 1` avoids that.
- [Shizuku](https://github.com/RikkaApps/Shizuku) is Apache 2.0, but its name, icon and package name can't be used. [libadb-android](https://github.com/MuntashirAkon/libadb-android) is GPL-3.0 or Apache-2.0 with an LGPL part, and says it has never had a security audit.

## Security

[CVE-2026-0073](https://source.android.com/docs/security/bulletin/2026/2026-05-01) let someone on the same network get a shell on Android 14 to 16 through wireless debugging. It's rated critical and fixed from the May 2026 patch (read in Google's bulletin). It's one more reason to keep wireless debugging on for as short a time as possible.

A report that Google may block debugging from the phone itself couldn't be checked, as both pages about it failed to load. It would affect Eigentone and Shizuku alike.

## A volume for each app

- **Quieter:** `AudioPlaybackConfiguration`'s player proxy has `setVolume`, up to 1. [Volume++](https://github.com/noel-digital-fan/volume_plus_plus) and [FineVolume](https://github.com/broknhrt2562/finevolume) use the same idea.
- **Louder:** a `LoudnessEnhancer` on the app's own session, never on session 0, which is the whole phone. Volume++ boosts everything at once. [AppVolume](https://llcloud.app/appvolume/) offers up to 200% for each app and doesn't say how.
- New players start at their normal volume for a split second.

## Lifetime of permissions given over adb

`appops set <app> PROJECT_MEDIA allow` is said to survive a restart ([one vendor's guide](source-notes/search-log.md), second-hand). Eigentone doesn't use it.
