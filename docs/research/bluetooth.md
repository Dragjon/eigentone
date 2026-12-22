# Bluetooth

[← Back to the research index](README.md)

Codecs, delay and breakups. Nearly all of it is from one phone, a Galaxy A54 with Android 16, and one pair of earbuds, the soundcore Liberty 5.

## Reading and changing the codec

- From the helper, `BluetoothAdapter` fails with "BluetoothServiceManager is null" until `ActivityThread.initializeMainlineModules()` is called.
- Eigentone's own process can do it too, once it's been lent `BLUETOOTH_CONNECT` and `BLUETOOTH_PRIVILEGED`.
- **Samsung keeps its own LDAC switch for each device.** Android's HD audio setting doesn't lift it. It's reached through `semIsCodecSupported`, `semIsCodecEnabled` and `semSetCodecEnabled`, where LDAC is 4.
- Samsung applies a new LDAC quality only when LDAC restarts. Going to SBC for 1.5 seconds and back does it (measured: 492 kbps on automatic, then 660).
- `getCodecSpecific1` says what was asked for, not what's playing. The real quality and bitrate are in `dumpsys bluetooth_manager`.
- That command makes Samsung write out its whole Bluetooth log, so ask for it rarely.

LDAC's Best quality broke up about 20 times a minute on these earbuds. Balanced, at 660 kbps, had none in the same test, so it's the default suggestion.

## Delay

| Part | Delay |
|---|---|
| Earbuds' own buffer | About 150 ms |
| Studio | 1.3 ms, once 21.3 ms |
| Stage, first version | About 90 ms added |
| Stage now, with sound kept ready | About 200 ms added |

- About 50 ways to shorten it were considered. Android's low-latency Bluetooth mode isn't supported on this phone, and neither is changing the earbuds' buffer.
- Asking for a smaller playback buffer caused crackles and saved nothing.
- soundcore's Game mode turns LDAC off (seen, and [other pages](source-notes/search-log.md) agree).
- Nobody seems to have measured LDAC's delay at 96 kHz against 48 kHz.
- Whether Android asks for low latency for games over Bluetooth wasn't found. The code that decides is in a part that [couldn't be fetched](source-notes/bluetooth-latency.md).

Video and game apps work out the Bluetooth delay for themselves, but can't see the stage's. That's why they skip it.

## Breakups

Each of these was found in the phone's log:

1. **At the start of a song.** Capture stops for a moment between songs, and only about 5 ms was ready to play. The stage now keeps 100 ms.
2. **Between songs.** The stage paused after half a second of silence, right where the next song loads. It now waits 2 seconds.
3. **While measuring.** Running `dumpsys media.audio_flinger` often causes breakups itself, which spoiled some early figures.
4. **With LDAC and everything on.** About 9 a minute with Eigentone on, and 1 in a minute with it off. The likely causes were the processor being busy and the Bluetooth log being written. This wasn't finished: try it with Studio off.

## Earbuds' noise modes

Android has no way for an app to read whether noise cancelling is on. `isNoiseReductionSupported` is about calls. Google's [Fast Pair](https://developers.google.com/nearby/fast-pair/specifications/extensions/hearablecontrols) carries the mode (`0x11` to `0x13` in group `0x08`), but only between the phone and the earbuds. [OpenSCQ30](https://github.com/Oppzippy/OpenSCQ30) talks to soundcore models directly, one protocol for each maker. So noise modes are picked by hand.
