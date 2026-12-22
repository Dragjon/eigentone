# Source notes: hearing check, room measurement and Safe volume

[← Back to the research index](../README.md)

The reading notes behind [Hearing check and room measurement](../hearing-check-and-room-measurement.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer. The bugs are from the code before the December 2026 review, and most are fixed since.

## Accuracy review

*Read 2026-12-22.*

#### Confirmed bugs (safety first)

1. **Safe volume goes stale with the EQ off.** `Repo.attenuationDb` is written only at engine/AudioService.kt:194, and that service stops when disabled. ui/SafeVolumeSection.kt:61-86 still shows a level when `!state.enabled`. Turn the EQ off at low volume, then raise the volume: the dBA and weekly hours stay at the quiet value (unsafe). Traced. Fix: have the section read the stream volume itself and observe volume changes whenever it's shown.

2. **Tool screens keep the EQ off after you leave the app.** ui/SweepScreen.kt:77-82 sets `hearingCheckRunning = !hearEq` for as long as the screen is composed; ON_STOP only sets `playing=false`. PeakFinderScreen.kt:83-106 and HearingScreen.kt:70-77 also keep their flags. Music in another app then plays flat, without the headroom cut (e.g. 8 dB louder for a preset with −8 dB headroom). Traced. Fix: tie the flags to the lifecycle being STARTED (and to `playing` for Sweep).

3. **Audio focus loss is mishandled.**
   - engine/TonePlayer.kt:35,39 requests focus only in `begin()`. After a loss, later tones still play over the other app or call.
   - A tone cut off by focus loss still reaches ASKING and can be recorded as "didn't hear".
   - engine/SweepPlayer.kt:26-29: permanent `AUDIOFOCUS_LOSS` leaves `focusLost=true`. The UI says playing, the tone is silent, and PeakFinder accepts answers about silence.
   - engine/RoomMeasurer.kt has no focus listener.
   - Traced. Fix: request focus per tone and check the result; on loss, invalidate the trial and show paused.

4. **The hearing correction mostly encodes the normal threshold of hearing.** data/HearingTest.kt:115-121 compares raw dBFS thresholds across frequencies with their median. A normal ear on flat headphones, using ISO 226 thresholds, gets **+4 / +0.5 / −0.5 / −2.5 / −4.5 / +4.5 dB** at 250 Hz to 8 kHz (computed). Fix: subtract a reference threshold per frequency before comparing. ISO 226 Tf (already in EqualLoudness.kt) is a free-field approximation; ISO 389 headphone values would be better but I did not open them. Per-ear correction is unaffected.

5. **The room measurement isn't flat for a flat system.** data/RoomMeasurement.kt `bandLevelDb`, simulated on the app's own tones: −0.8 dB at 25 Hz, −1.64 mid, −2.5 at 12.5 kHz, −3.2 at 16 kHz. That asks for about 1.5 dB of false treble boost and a small bass cut. Fix: subtract `bandLevelDb` of the clean signal, per band.

6. **Sweep's safety ceiling doesn't hold with "Hear through my EQ".** data/Sweep.kt:96 clamps to −15 dBFS before the EQ. With auto headroom off (or limiter post-gain), a +12 dB boost puts the tone near −3 dBFS. Traced. Fix: subtract the positive EQ and post gain at the tone's frequency.

7. **Model matching is by substring** (data/HeadphoneLevels.kt:112). "Sennheiser HD 6000" matches HD 600 (97 dB/V) and "HD 6500" matches HD 650. These names are synthetic, but any unlisted model that extends a listed name could be under-estimated. Run. Fix: match whole words; for joined forms require no adjacent alphanumerics.

#### Improvements (safety)

- **No volume guard in Hearing, Sweep or Peak finder.** At full volume, −15 dBFS from a 122 dB/V IEM at 1 V is about 107 dB SPL (computed), roughly 5 min/week at the H.870 rate. Estimate the tone level as `fullDba+10−attenuation+toneDb`, warn or block above about 85, and abort the hearing test if the volume changes (which also invalidates its results).
- **Wired voltage defaults to 0.5 V by the phone's current country** (HeadphoneLevels.kt:74). A 1 V phone or dongle in the EU reads 6 dB low. Default to 1 V unless the user picks otherwise.
- **The kids' profile still uses the adult 80 dBA / 40 h.** H.870 child mode is 75 dBA / 40 h ([WHO](https://who.int/publications/i/item/9789241515276), via search summary).

#### Improvements (accuracy)

- **Staircase** (HearingTest.kt:45-65) is not Hughson-Westlake: one positive response sets the threshold, with no 2-of-3 confirmation. Simulated with a 10% false-positive rate: error SD 4.9 dB and 5.1% of errors ≥10 dB, against 2.5 dB and 0.4% with 2-of-3 (about 10 trials instead of 5.6). At 0% false positives the two are similar. Also add random inter-tone gaps (the gap is fixed at 400 ms) and silent catch trials ([method](https://www.interacoustics.com/audiometers/ac40/support/hughson-westlake-procedure), search result only).
- **PeakFinder `marks()`** (data/PeakFinder.kt:101): narrowing can put adjacent peak and dip answers on the same frequency, and one is silently dropped by frequency order. Cancel or re-ask instead. Traced.
- **Room measurement** treats any `USB_HEADSET` microphone as a full-range measurement mic (RoomMeasurer.kt `microphone()`). Keep the 100 Hz–6.4 kHz limit for headsets.
- **Comment error:** SafeVolume.kt says A-weighting is about 26 dB down at 50 Hz. It is about −30 dB; −26 is 63 Hz (standard table, from memory).

#### Checked and correct

- ISO 226:2003 frequencies, αf, Lu, Tf and formula match [this implementation](https://raw.githubusercontent.com/IoSR-Surrey/MatlabToolbox/master/+iosr/+auditory/iso226.m) (compared by eye). The 2023 revision exists and isn't used.
- A-weighting constants and +2.00 dB offset are standard ([Wikipedia](https://en.wikipedia.org/wiki/A-weighting), formula rendered poorly in the fetch).
- 80 dBA / 40 h matches H.870 adult mode; the 3 dB halving follows from equal energy (Pa²h).
- dB/V wired formula is right; spot checks (HD 600 97, Fourte 134) are plausible.
- The 100 dBA at −10 dBFS anchor agrees with the repo report's Android 110 dBA at 0 dBFS (not re-opened).
- Hearing tones are capped at −15 dBFS with 20 ms fades, and the EQ is bypassed during the test.
- Per-ear correction sign and "half the gap" arithmetic are right.
- Sweep oscillator glides and fades without phase jumps.
- LiveLevel energy averaging is right.

Not checked: HeadphoneTargets curve values, the FineVolume/ShellVolume edge cases beyond reading them, and whether Studio or reverb add level that Safe volume misses.
