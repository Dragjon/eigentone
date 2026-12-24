# Android's audio effects

[← Back to the research index](README.md)

How `DynamicsProcessing`, which plays the EQ, and the stock `Virtualizer`, which plays Surround, behave. Unless it says otherwise, this was read in Android's public code. A phone's maker can ship something different. The longer notes are in [Android effects](source-notes/android-effects.md).

## How the EQ's bands work

| Setting | Block at 48 kHz | Steps | Hop |
|---|---|---|---|
| Frame of 20 ms (normal) | 1024 samples | 46.9 Hz | 10.7 ms |
| Frame of 10 ms (Low latency) | 512 samples | 93.75 Hz | 5.3 ms |
| Not set | 8 samples | 6,000 Hz | |

- The block is the frame rounded **up** to a power of two, with half of it overlapping the next.
- A band's cutoff is its **upper** edge: `binStop = (int)(0.5 + cutoff × block / rate)`. The band starts one step after the band below ends.
- Nothing is blended between steps, and an EQ change isn't eased in. It lands with the next block, softened only by the overlap.
- There's no Q. A Q 4 bell at 60 Hz is about 15 Hz wide, narrower than one step, so it can't be played as drawn.
- The order is input gain, first EQ, compressor, second EQ, then limiter. The compressor therefore hears the music **after** the preamp, so its thresholds have to follow the preamp.

**What it led to.** Eigentone used to give each step the gain for a frequency about half a step too low. Simulated worst errors before and after the fix:

| Filter | Before | After | Low latency before | Low latency after |
|---|---|---|---|---|
| 105 Hz shelf | 1.4 dB | 0.1 dB | 2.5 dB | 0.5 dB |
| 100 Hz bell | 2.5 dB | 0.3 dB | 4.0 dB | 0.9 dB |

A 60 Hz bell still comes out about 3 dB short at Q 2 and 5 dB at Q 4. This hasn't been measured on a phone.

## What clicks, and why

- **Switching the effect on or off isn't faded.** Its buffers aren't cleared either, so the first moment can be silence or leftover sound. Bypass now keeps the effect on and moves the settings instead.
- **Moving any compressor band's cutoff clears every band's memory of how loud it is.** The compressor, tamers and dynamic filters now fade out before their ranges move.
- **Making the effect again starts it from nothing.** On a Galaxy A54 that took 80 to 115 ms in one test and about 200 ms on a preset change with Surround.
- Each band is a separate call, about 0.3 ms on a Galaxy A54 (measured), so 256 bands take about 160 ms.

## Surround going silent

Seen on a Mi 11 Ultra with Android 14, and solved:

1. `DynamicsProcessing` and `Virtualizer` both ask to be last and both handle volume. Android puts the newer one in front.
2. Android gives the volume only to the last effect that handles it, and starts such effects at volume 0.
3. A Virtualizer added after the EQ sat in front of it and stayed at 0, so nothing was heard.

The fix is to make the EQ again after adding Surround, so that the EQ ends up in front. It worked on the Mi 11 Ultra and the Galaxy A54. Steps 1 and 3 were seen on the phone. In step 2, the start at 0 was read, but "only the last" is from a summary of code that couldn't be fetched whole.

These were tried first and made no difference: forcing binaural mode, leaving it on automatic, a plain output, turning the analyser off, remaking the stage's track, and switching the EQ off and on.

[Spotify users with Xiaomi phones](source-notes/android-effects.md#silent-equalizers-on-xiaomi-and-the-bundles-volume-flags) report silence with its own equalizer on. It may be related, but nobody has found the cause.

## Other things worth knowing

- **Surround is quieter once on**, by 1.3 dB for centred sound and 1.0 dB for wide, whatever its strength (measured on a Galaxy A54). Eigentone adds 1.2 dB back, only for Android's stock virtualizer.
- A Virtualizer can read `mode=0`, off, while it's plainly working (seen on a Galaxy A54).
- **Effects on the whole output miss "fast" tracks.** The EQ and spectrum vanished on the phone's speaker while the stage used one. The stage now asks for a normal track.
- A `Visualizer` on the same session as another effect hears the sound **before** it. To measure an effect on one app's session, put it on session 0 with everything else paused. On session 0 itself it can't hear Eigentone's EQ: a `Visualizer` asks to go [first](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/media/libeffects/visualizer/EffectVisualizer.cpp) and `DynamicsProcessing` [last](https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp) (read in Android's source, not checked on a phone). So the output meter works out what the EQ adds.
- All Visualizers on session 0 share one effect, and only the first controls it. Two parts of the app that both want it have to take turns.
- Samsung keeps a released effect alive and still on. Set its gain to 0 and switch it off before letting it go (tested on a Galaxy A54).

## An effect refused outright

In issue #6, a Galaxy phone on Android 17 accepted 256 of 256 bands and then failed with "AudioEffect: bad parameter value". Which setting it refused isn't known. Android's checks have changed between versions, and [one commit](https://gerrit.omnirom.org/plugins/gitiles/android_frameworks_av/+/f2cb566635a304403a284f09b2cae406b10905ee%5E%21) relaxed them (second-hand). Eigentone now drops only the part that was refused, keeps the EQ, and says which part it was.

## Still open

- How long the stock virtualizer's own fades last, and whether it fades in at all.
- Whether switching the EQ off leaves an audible gap. The code suggests it might.
- The rest of `EffectChain::setVolume_l` and the bundle's volume command. The fetch tool cut both files short. A clone of `frameworks/av` would settle it.
