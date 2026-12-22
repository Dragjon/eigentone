# Warmth

[← Research](README.md)

Soft harmonics added to the sound, as a valve amplifier or tape adds. Looked into in December 2026, from an idea in RootlessJamesDSP.

**Built, tried and taken out before any release.** It worked, and matched JamesDSP, but it could hardly be heard in pop songs even at JamesDSP's strongest, and nothing was found to show people prefer it. A setting nobody hears isn't worth its place.

## Do people prefer it?

**Not shown.** No controlled test was found where listeners preferred music with added harmonics. The nearest ones point the other way, or found it hard to hear.

| Finding | Source | How sure |
|---|---|---|
| Of versions with nearly 0, 0.02, 0.3 and 3% distortion added, 3% was ranked worst. The only preference beyond chance was for 0.02%. 12 of 67 people heard no difference | [Archimago, 2020](http://archimago.blogspot.com/2020/06/blind-test-results-part-ii-is-high.html), a blind test done at home. Higher harmonics were added too, not only the second | Read. The groups are small |
| Soft clipping had only small effects on how distorted music sounded. Hard clipping, and distortion that acts at every level rather than only on peaks, had large ones | [Tan, Moore and Zacharov, 2003](https://www.convexoptimization.com/TOOLS/Tuan.pdf). It asked how distorted things sounded, not what people liked | Read |
| Even 42% of mostly low harmonics on a test tone at 85 dB was barely audible | [Temme and others, 2013](https://www.listeninc.com/wp/media/2023/06/paper_51_AES_practical_implementation_of_PRB.pdf) | Read |
| Eight trained listeners had difficulty hearing distortion in most of five headphones made to sound alike. The one with clearly audible distortion was liked least | [Temme, Olive and others, 2014](https://www.listeninc.com/wp/media/2023/06/AES137_Headphone_Distortion_Audibility.pdf) | Read |
| It takes over 10% of the second harmonic to hear it, but about 0.1% of the tenth | Temme, quoted by [Headphonesty](https://www.headphonesty.com/2026/05/distortion-spec-audiophiles-trust-audibility-gap-research/) | Second-hand |
| 2.5% of distortion added to music went unnoticed in long listening tests | [audioXpress](https://audioxpress.com/article/differences-in-amp-sound-whats-the-truth.html) | Second-hand |

The second harmonic is an octave above the note, close enough for the note to cover it. That's why it sounds gentle, and also why it's hard to hear.

## What other apps do

How much second harmonic each adds to a 1 kHz tone at half of full scale, worked out from their source:

| App | Effect | Usual | Highest |
|---|---|---|---|
| JamesDSP, RootlessJamesDSP | Analog modelling | 2.2% | **7.1%**, where the code itself stops |
| ViPER4Android | [AnalogX](https://github.com/AndroidAudioMods/ViPERFX_RE/blob/HEAD/src/viper/effects/AnalogX.cpp), three levels | 0.5% | 2% |
| ViPER4Android | [Tube Simulator](https://github.com/AndroidAudioMods/ViPERFX_RE/blob/HEAD/src/viper/effects/TubeSimulator.cpp) | None | None. It only turns down the treble |
| [EffeTune](https://github.com/Frieve-A/effetune) | Harmonic Distortion | 0.25% | **15%**, and as much again of the third, fourth and fifth terms |

- ViPER's code here is a reverse-engineered copy. AnalogX also lowers the level by about 2 dB and changes the tone a little, which is easier to hear than its harmonics.
- **Calf's Exciter**, used on Linux, can turn its harmonics up by 36 dB, but only makes them from sound above 2 to 12 kHz. That's brightness, not warmth.
- **Bitperfect Player** lists a Tube Harmonizer with the second and third harmonics, and some **Samsung** phones have had Tube Amp Pro. Neither says how strong it is.
- Nothing like it was found for Poweramp, Wavelet, Neutron or USB Audio Player PRO, though that was only a search.

## Would stronger be better?

Two ways would make it plain in pop, and neither looks worth it:

- **Go past JamesDSP**, to EffeTune's strength. It's twice as strong, but the sounds chords make between their notes grow as much, which is the buzz two notes together already give.
- **Follow the level**, so quiet and dense music gets as large a share as loud, simple music. That's much easier to hear, but it acts at every level, the kind Tan, Moore and Zacharov's listeners called heavily distorted.

## How it was made

It followed JamesDSP's **Analog modelling**, the effect RootlessJamesDSP has too. This is from reading its source ([vacuumTube.c](https://github.com/james34602/JamesDSPManager/blob/5aed6a4a9a4cb109e2d8246e103bb1578cb83cfb/Main/libjamesdsp/jni/jamesdsp/jdsp/Effects/vacuumTube.c), the same file in both), and Eigentone's version was written afresh.

- **The sound is split into six bands, and the middle four are squared, each on its own.** Squaring makes only the second harmonic. Doing it by band means notes far apart don't make muddy sounds between them.
- **How much:** 0.2 of each square, turned up by its Preamp, from -3 to 12 dB. Eigentone's 100% was its 12 dB, and about 31% was the 2 dB it starts at.
- **The bands land an octave higher than its code says.** They're worked out for the sound's rate, then run at twice it, so 300 to 6000 Hz becomes 600 to 12,000 Hz. Eigentone used the ones its listeners hear.

**How close it was:** the second harmonic was within 0.3 dB of what JamesDSP's formula gives, for tones from 200 Hz to 6 kHz, at its 2 dB and 12 dB. That's against its formula worked out by hand, not a recording of the app. A tone at half of full scale at 1 kHz gets 7% at full, and 2% at its usual setting.

**What was different, on purpose:**

- The original sound goes through untouched, rather than being put back together from its bands.
- The steady push to one side that squaring leaves is taken out.
- It runs at the sound's own rate, with the top taken out before squaring, which costs less battery than running at twice the rate.
- Peaks are eased near full scale, by the same limiter as Eigentone's width and crossfeed.

The first version squared everything below 6 kHz at once, added some third harmonic, and was about half as strong at most. The one person who tried it couldn't hear it, in a short and uncontrolled listen.

## On a phone

**Measured** on a Galaxy A54, inside the stage, comparing the sound just before Warmth with the sound just after:

| Playing | Warmth | What was added, against the sound |
|---|---|---|
| A pop song | Off | Nothing at all |
| A quiet stretch of a pop song | 82% | About 40 dB quieter |
| Test tones, a flute-like tune and two notes together | 82% | About 20 to 22 dB quieter |
| A made-up piano | 82% | About 30 to 33 dB quieter |

The loudness stayed within 0.1 dB. What's added grows faster than the sound does, so quiet or dense music gets very little. That fits what the one listener said: they thought they heard it in the test tones, and found it really hard to hear in pop songs.

## If it comes up again

- It never had the blind comparison on real music that was to decide it. It was dropped because it was barely heard, not because it lost.
- Its cost in battery wasn't properly measured. With an earlier version, the stage's thread read much the same with it on and off, in short, uneven readings.
