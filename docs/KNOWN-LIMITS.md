# Known limits

[← Back to the README](../README.md)

What Android doesn't let an app do without root, and how Eigentone works around it where it can. Several limits below are lifted by [shell access](FEATURES.md#shell-access), which Eigentone sets up through wireless debugging.

## At a glance

| Limit | Why | What Eigentone does |
|---|---|---|
| EQ in your headphones adds to Eigentone's | It runs on the headphones themselves | Reminds you to set it flat |
| Stereo width is subtle without shell access | Android won't let an app's effects mix one channel into the other | Real width, crossfeed and mono through shell access, otherwise leans ranges left and right with an EQ per channel |
| Very narrow bass filters come out wider and weaker | Android's EQ works in steps of 47 Hz, or 94 Hz with Low latency | Sets each step so the bass comes as close to the curve as it can |
| Shell effects add about 200 ms | They work on the sound after an app has played it | Video and games can skip them and stay in sync |
| Shell access stops when the phone restarts | Android ends what the shell started | Starts again by itself on Wi-Fi, switching wireless debugging on for about half a minute |
| The volume buttons keep Android's steps | Apps can't change the steps the buttons use | Volume in 1% steps from the strip's drawer |
| Safe volume is an estimate | Android doesn't tell apps how loud it is at your ears | Works it out from the volume, the headphones and the EQ, give or take about 5 dBA |
| No full replacement for `Virtualizer` | Its successor needs a system permission | Keeps it as an opt-in, with stereo width as the default |
| Without shell access, reverb only reaches some apps | The system-wide reverb receives no audio | Reverb for every app through shell access, otherwise for apps that announce their audio |
| Noise modes are chosen by hand | Android can't read the earbuds' mode | A preset per noise mode, switched in the app |
| Session 0 varies by phone | Android has deprecated it | Falls back to per-app mode |

## In detail

### EQ in your headphones

EQ in the headphones adds to Eigentone, because it runs on the headphones themselves. Eigentone reminds you to set it flat, and it can't read or change it.

> [!TIP]
> If your headphones' own app has an EQ, set it to flat or off before tuning in Eigentone, or the two will stack.

### Stereo width, crossfeed and mono

Android's effects process each channel on its own, so an app's effect can't mix one into the other. Without shell access, **Stereo width** (`data/StereoWidth.kt`) leans frequency ranges left and right using a separate EQ per channel, cutting the side a range leans away from rather than boosting the other, so it never lowers the overall volume.

With shell access, Eigentone reroutes media into a loopback, which Android allows the shell, and mixes the channels itself (`shell/ShellEngine.kt`, `dsp/StereoStage.kt`). That gives real width, crossfeed, mono, Studio and reverb for every app. It adds about 200 ms, so speech in videos can land slightly late, which is why video and game apps can skip it. Calls, alarms and notifications aren't rerouted.

> [!TIP]
> For mono on calls too, use Android's own setting: **Settings → Accessibility → Audio → Mono audio**, or on Samsung phones **Settings → Accessibility → Hearing enhancements → Mono audio**.

### Shell access

Shell access lasts until the phone restarts or Eigentone updates. Eigentone then switches wireless debugging on for about half a minute on a Wi-Fi network where it was allowed before, starts again, and switches it back off. Without Wi-Fi, it waits until you tap Start shell access. Android may also block notification access as a restricted setting when Eigentone was installed from a file, and Eigentone shows the two steps to allow it.

### Volume steps

Android's music volume moves in about 15 steps. Eigentone's volume slider adds 1% steps by turning the sound down between them, but the phone's buttons still move by Android's own steps, since apps can't change them. With Eigentone off, the slider uses Android's steps too.

### Safe volume

Android doesn't let apps hear what reaches your ears, and recordings, phones and headphones differ, so Safe volume is an estimate, give or take about 5 dBA. Bluetooth headphones set their own top volume with their built-in amplifier, and no open data measures it model by model, so they count as typical. If you know your headphones play louder or quieter, you can adjust the estimate.

### Virtual surround

Android has no full replacement for `Virtualizer`. It's deprecated in favour of `Spatializer`, but that only describes an app's own playback, and turning it on requires a system permission.

- `Virtualizer` remains as an opt-in, forced to binaural mode, and stereo width takes over if a phone refuses it.
- It's audibly stronger, but stereo width is the default because it sounded better in listening tests on a Galaxy A54.
- It has no head tracking, and on a Galaxy A54 it reads `mode=0` while audibly working.

### Reverb

Without shell access, reverb only reaches apps that announce their audio.

- On session 0 the public API only provides an auxiliary reverb, which receives no audio, so a reverb for all sound isn't possible this way.
- `PresetReverb` on an app's own announced session does give the working insert version, and that runs beside the global EQ.
- Eigentone uses `EnvironmentalReverb`, because `PresetReverb`'s fixed levels leave Large hall's echo about 38 dB below the music.

With shell access running, reverb reaches every app's media through the same loopback as real width. The Space section on the Effects tab names the apps it reaches.

### Noise-mode profiles

Noise-mode profiles are chosen by hand, because Android can't read the earbuds' mode.

### Session 0

Session 0 is deprecated by Android and varies by phone. Eigentone falls back to per-app mode, and the Settings tab shows what the phone accepted.

## Studio, no longer shelved

Studio mode was first tried with playback capture, which couldn't capture Spotify and stuttered (`capturelab/` holds the experiment). Shell access reroutes every app's media instead, so Studio now plays everything through an impulse response, with about 200 ms of delay.
