# Loudness and Safe volume

[← Back to the research index](README.md)

What Safe volume's estimate rests on. The longer notes are on [platforms](source-notes/loudness-platforms.md), [standards](source-notes/loudness-standards.md), [wired](source-notes/loudness-wired.md) and [Bluetooth](source-notes/loudness-bluetooth.md) headphones.

## The limits

| Rule | Figure | Source | How sure |
|---|---|---|---|
| Adults, each week | 80 dBA for 40 hours (1.6 Pa²h) | [ITU slides on H.870](https://www.itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P01.pdf) | Read |
| Children, each week | 75 dBA for 40 hours (0.51 Pa²h) | The same, and [an ITU paper](https://www.itu.int/en/publications/Documents/tsb/2019-ITU-Kaleidoscope/files/basic-html/page60.html) | Read; second-hand |
| Halving | Every 3 dB louder halves the time | Follows from equal energy | Read |
| EU players | A warning above 85 dBA, and 100 dBA at most | [ITU report](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf) | Second-hand |
| Digital headsets | −10 dBFS gives 100 dBA at most | IEC 62368-1, quoted by others | Second-hand |
| Toy headphones | 85 dBA | [EN 71-1](https://standards.iteh.ai/catalog/standards/cen/a4901630-58ec-41be-9a56-81c024dd40e8/en-71-1-2011-fpra2) | Read |

The full texts of IEC 62368-1, EN 50332 and H.870's 2022 version weren't read. The first two cost money.

H.870 itself says that when the headphones are unknown, a dose can be out by "hundreds of percent", since 3 dB is already double. That's why Safe volume shows a range and says it's an estimate.

**Why A-weighting.** Every limit uses it. The ear canal resonates at about 2 to 4 kHz and the ear is most easily hurt there ([review](https://pmc.ncbi.nlm.nih.gov/articles/PMC5442866/), second-hand). It may understate very bass-heavy music. Loud bands at 63 to 250 Hz do cause temporary hearing loss, mostly at 350 to 750 Hz ([study](https://pubmed.ncbi.nlm.nih.gov/6841817/), second-hand). No study of damage from bass-heavy music was found.

## How Android estimates it

Read in Android's code on 17 December 2026:

- When the phone's maker supplies nothing better, **every headphone counts the same: 0 dBFS RMS is 110 dBA**. The constant is `kMeldBFSTodBSPLOffset` in [MelProcessor.cpp](https://android.googlesource.com/platform/system/media/+/refs/heads/main/audio_utils/MelProcessor.cpp).
- The older volume warning assumes 0 dBFS is 100 dB SPL.
- Bluetooth headphones with absolute volume get full-level sound and turn it down themselves. Android assumes they do it by its own volume curve, which is what `getStreamVolumeDb` returns.
- Android's sound dose can't be read by apps. Every method is hidden or needs a system permission ([documentation](https://source.android.com/docs/core/audio/sound-dose)).

**What Eigentone does.** Unknown headphones count as 100 dBA at full volume with music at −10 dBFS, which is the same scale.

## How Apple does it

Apple keeps a measured value for each of its own models and a few others, and uses a standard default for the rest, which its researchers say mostly reads too high ([JASA 2022](https://pubs.aip.org/asa/jasa/article/151/3/1476/2838082/Toward-a-better-understanding-of-nonoccupational), read). The values aren't published.

## What headphones reach at full volume

| What | Level | Source |
|---|---|---|
| CD players, 2004 | 91 to 121 dBA | Fligor and Cox, second-hand |
| Six phones with one wired earbud | 105.7 to 113.1 dBA, on a simpler ear that reads higher | [Kim and Han 2018](https://pmc.ncbi.nlm.nih.gov/articles/PMC5928569/) |
| Four phones with two wired earbuds | 86 to 101 dBA. One earbud differed by about 10 dB between phones | [Fasanya 2025](https://www.journalofhearingscience.com/pdf-197358-129532?filename=VARIABLE+EARBUD+OUTPUT.pdf) |
| Two children's Bluetooth headphones | 79 to 80 and 84 to 87 dBA | [Stone 2019](https://pmc.ncbi.nlm.nih.gov/articles/PMC6928536/), CC BY 4.0 |
| AirPods 3 and AirPods Max, white noise | 105.7 and 108.3 dB | [Headphones Addict](https://headphonesaddict.com/how-loud-are-apple-airpods/), one tester |

No study was found that measures ordinary Bluetooth earbuds at full volume to the standards' method.

## Data the app can and can't use

- **Bluetooth, by model: none.** RTINGS measures it, but it has been behind a paywall since March 2026 and its terms forbid reuse. Asking for a licence is the only clean way.
- **Wired, by model: yes.** [headphone-amp-database](https://github.com/temirowski/headphone-amp-database) has 578 models under CC BY 4.0, from makers' own figures. Credit it as "Data: The Phone Path (thephonepath.com), CC BY 4.0". Leave out rows whose maker gave no unit, which can be 10 to 15 dB out.
- **Not usable:** Sound-Library, which has no licence. AutoEq has no sensitivity figures.

For wired headphones:

```text
level = sensitivity (dB/V) + 20·log10(volts) + music's level below full scale
dB/V  = dB/mW + 10·log10(1000 / ohms)
```

Apple's USB-C adapter gives about 1 V in its US version and 0.5 V in its EU one. A Pixel measured 0.43 V in one place and 0.99 V in another. Nothing reliable was found for Samsung's adapter.

## Still open

- The wired default is 0.5 V in Europe and 1 V elsewhere. A 1 V phone in Europe reads 6 dB low, which is the unsafe direction. Defaulting to 1 V everywhere would be the careful choice.
- The music level of −10 dBFS comes from the standards' test noise. No source was found for real music.
- Whether Studio or reverb adds level that Safe volume misses hasn't been checked.
