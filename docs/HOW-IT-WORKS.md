# How the sound is built

[← Back to the README](../README.md)

The decisions behind how Eigentone processes sound, for anyone curious or changing the code.

**On this page:** [The audio chain](#the-audio-chain) · [Presets and global settings](#what-a-preset-holds) · [Layered app presets](#layered-app-presets) · [Changing presets](#changing-presets-smoothly) · [Loudness matching](#loudness-matching) · [The compressor](#one-compressor-shared) · [The graphic EQ](#the-graphic-eq) · [The shape library](#the-shape-library) · [Listening tests](#listening-tests) · [Ear correction](#ear-correction) · [Volume in 1% steps](#volume-in-1-steps) · [Safe volume](#safe-volume) · [Measuring a speaker](#measuring-a-speaker)

## The audio chain

Eigentone uses Android's `DynamicsProcessing` effect on the phone's mixed output, so it shapes every app at once. Every curve, from the preset to your ears, is added together into one EQ, which is the combined curve the Equaliser tab draws.

```mermaid
flowchart LR
    A["Any app"] --> B["Input gain"]
    B --> C["EQ<br/>128 bands per channel"]
    C --> D["Multiband compressor"]
    D --> E["Limiter"]
    E --> F["Your headphones"]

    subgraph gain ["Set the input level"]
        direction TB
        B1["Preamp"]
        B2["Headroom"]
        B3["Balance"]
        B4["Volume between steps"]
    end
    gain -.-> B

    subgraph curves ["Added together into the EQ"]
        direction TB
        P["Parametric filters"]
        G["Graphic EQ"]
        T["Tone"]
        H["Headphone correction"]
        R["Ear correction"]
        L["Quiet listening"]
        W["Stereo width"]
    end
    curves -.-> C

    subgraph dynamics ["Share the compressor"]
        direction TB
        N["Night mode"]
        K["Compressor"]
        V["Volume leveller"]
        Y["Clarity"]
        Z["Dynamic filters"]
    end
    dynamics -.-> D
```

Virtual surround and reverb are separate Android effects alongside this chain. Why they work the way they do is in [Known limits](KNOWN-LIMITS.md).

Night mode, the leveller, the compressor, Clarity, Bass character and dynamic filters all measure against the music before the input gain. Their thresholds move with the preamp and headroom, so a preset turned down by its preamp, or headroom growing as the EQ is edited, doesn't change how hard they work. Clarity's tamers tighten the compressor's band by their amount rather than taking the stronger of the two.

### With shell access

Android's effects shape each channel alone, so mixing the channels needs the shell. With shell access, media is rerouted into a loopback, mixed in Eigentone's own stage and played again, and then passes through the chain above.

```mermaid
flowchart LR
    A["Any app's media"] --> S["Loopback<br/>(shell's audio routing)"]
    S --> M["Mono blend"]
    M --> W["Real width<br/>and crossfeed"]
    W --> St["Studio<br/>impulse response"]
    St --> R["Reverb"]
    R --> C["The chain above"]
    C --> F["Your headphones"]
```

The helper is started over wireless debugging, the way the Shizuku app starts, and lends Eigentone the shell's audio routing permission and two for the Bluetooth codec, so the stage keeps running in Eigentone's own process with wireless debugging off. The stage adds about 200 ms, and only runs while one of its effects is on. Video and game apps can be left out so they stay in sync. Crossfeed feeds the lows below 700 Hz across, as bs2b does, at its strongest setting at 100%.

## What a preset holds

| Saved with each preset | Kept for each output | Global, across presets |
|---|---|---|
| Parametric filters | Balance | Night mode |
| Graphic EQ | Ear correction | Volume leveller |
| Tone | Usual volume, for quiet listening | Quiet listening (loudness compensation) |
| Surround | Assigned preset | Limiter |
| Compressor | | |
| Strength and correction amount | | |
| Preamp | | |

## Layered app presets

With **Layer over the device's preset** on, an app's preset is added on top of the device's preset rather than replacing it (`data/Processing.kt`). Each band is combined by the chosen method, and so is the preset level:

| Method | Both boost a band by 4 dB | One boosts 4 dB, the other cuts 3 dB |
|---|---|---|
| **Add** | 8 dB | 1 dB |
| **Softened**: the smaller counts half | 6 dB | 1 dB |
| **Larger**: only the bigger counts | 4 dB | 1 dB |

Opposite pushes always add, so they partly cancel. Comparisons such as *Find my sound* are heard without the layer, since it could hide the difference being tested.

## Changing presets smoothly

Preset changes morph rather than jump (`data/GainRamp.kt`). Bands and the input level move together in steps of at most 4 dB, so if the old and new sounds are each safe from clipping, so is every step between them. The compressor fades along with it, in level, ratio and crossovers.

Comparisons and the hearing check still switch at once, because a fair comparison needs an instant switch.

## Loudness matching

Comparisons and Bypass are loudness-matched, so the louder version never wins just for being louder. The match includes an estimate of what the compressor does at a typical music level.

> [!NOTE]
> The match is close rather than exact, because real music varies.

## One compressor, shared

The phone has one compressor, so three features share it, in this order of priority (`data/Dynamics.kt`):

1. **Night mode**, while it's on
2. **The compressor**, set by hand
3. **The volume leveller**

## Bass on Android's EQ

Android's EQ splits the sound into blocks and turns each step of frequency up or down on its own. At 48 kHz the steps are 47 Hz apart, or 94 Hz with **Low latency**, far wider than Eigentone's 128 bands in the bass, so only a few bands there are ever used. `dsp/CurveMapper.kt` works out what each step needs, allowing for how steps blend into their neighbours, and gives it to the band that reaches that step. Shelves and broad bells then play close to the curve. A bass filter narrower than a step comes out wider and weaker than drawn.

## The graphic EQ

The graphic EQ defines its curve directly from the faders rather than using overlapping bell filters. Bells of every width measured strayed by up to 3.3 dB between faders. This works because the audio engine takes a curve sampled on 128 bands.

## The shape library

The **shape library** (`dsp/ShapeLibrary.kt`, `dsp/ShapeData.kt`) has 350 graphic EQ curves.

| Kind | Count | Where they come from |
|---|---:|---|
| Research | 13 | Worked out from published data, and they say so |
| Hand-written | 245 | Problems, music, instruments, speech and media, situations, gear and character |
| Building blocks | 92 | Generated, for layering |

They can be searched and filtered by category, or by traits calculated from each curve.

- Shapes with a source come from published data. The rest are designed starting points, not measurements, and they don't reproduce any artist's or manufacturer's sound.
- Shapes less than a useful difference apart were merged, and their names still find them in search.
- Genre shapes stay within 4 dB, because listening tests found preferences move only about 1 dB between genres, and the genre presets in Android and VLC disagree with each other.

## Listening tests

**Find my sound** narrows bass, vocals, treble and space through blind, level-matched A/B choices. Two answers place each taste between no change and 4 dB, and it keeps the middle of the stretch they point to. Its ranges follow Harman's published headphone preference research. It finds a preference for this music and these headphones, not an objectively best sound.

The **hearing check** finds a threshold per frequency and ear with a "down 10, up 5" method, capped at -15 dBFS. A level counts once it's been heard twice on the way up from silence, so one lucky guess doesn't set it. Results are compared with the quietest a normal ear hears at each frequency (ISO 226), so an ear with nothing wrong gets no correction. Levels are relative to the phone's volume, so only the differences between them are used, and the curve corrects half of those.

## Ear correction

Ear correction uses the hearing check's results, which are always drawn as a curve for each ear.

| Question | Answer |
|---|---|
| **When is it recommended?** | When the ears differ by 10 dB or more at any frequency, because the check moves in 5 dB steps. It's available below that as a choice. |
| **What does it do?** | Adds a separate curve to each audio channel that closes half of the gap. |
| **Why one input level for both ears?** | Separate levels would shift the balance across every frequency. |
| **Does it follow presets?** | It stays on across presets. A check also measures the headphones, so each output keeps its own correction and latest results, and it turns on when that output connects. |
| **The phone speaker?** | Never gets one, because it can't reach each ear separately. |

## Volume in 1% steps

Android's music volume has about 15 steps, roughly 7% apart (`data/FineVolume.kt`). For a level between two steps, Eigentone sets Android's step just above it and turns the input down by the rest, using each step's level as Android reports it for the current output. That trim is volume rather than sound, so Bypass keeps it. A change made another way, such as with the phone's buttons, clears it, so the buttons move by Android's own steps from where they land. With Eigentone off there's nothing to trim with, so the slider moves by Android's steps.

## Safe volume

Android doesn't tell apps how loud it is at your ears, so Safe volume is an estimate, give or take about 5 dBA (`data/SafeVolume.kt`, `data/HeadphoneLevels.kt`). It adds three parts:

1. **The headphones at full volume.** Wired ones from the model's sensitivity, from The Phone Path's data (CC BY 4.0), and the voltage the phone gives at full volume: about 0.5 V for phones sold in Europe and 1 V for most others. Bluetooth headphones set their own top level, and no open data measures it per model, so they count as 100 dBA, the most IEC 62368-1 allows and the scale Android's own sound dose uses. Volume-limited children's headphones count as 85 dBA.
2. **How far below full the phone's volume is.**
3. **What Eigentone's sound adds or takes**, A-weighted over music with equal energy in every octave: the EQ, loudness compensation and the compressor.

A-weighting is what every hearing-safety limit uses, because it follows the risk: the ear canal makes sounds around 2 to 4 kHz louder, and that part of the inner ear is the first to be damaged, while deep bass counts far less. The weekly allowance follows WHO-ITU H.870: 80 dBA for 40 hours, halving for every 3 dBA louder.

## Measuring a speaker

Measuring a speaker or car plays a tone for each third of an octave, warbling across its band, and reads it through a third-octave band-pass, as a real-time analyser does (`data/RoomMeasurement.kt`). A single steady sine sampled one frequency per band, and in a car or small room that often landed on a peak or null its neighbours didn't share. The correction aims for a target listeners prefer where they sit, not a flat line: a car keeps a good deal more bass, a room a little more, and both a slightly softer top. It cuts peaks by up to 12 dB, lifts dips by no more than 4 dB, and leaves out what the speaker can't play or a phone's microphone can't hear reliably. The microphone uses Android's voice recognition source when raw recording isn't available, since phones keep that one free of noise suppression.
