# Eigentone and Wavelet

[← Back to the README](../README.md)

[Wavelet](https://play.google.com/store/apps/details?id=com.pittvandewitt.wavelet) is the best-known system-wide EQ for Android, and it's good. Both work system-wide without root and both use AutoEq's measurements. Eigentone goes further on control, on fitting the sound to you, and on openness.

## Side by side

| Area | Eigentone | Wavelet |
|---|---|---|
| Price | Free, everything included | Free, with reverb, virtualizer and bass tuner as a paid upgrade<sup>[1]</sup> |
| Source code | Open, GPL v3 | Not published |
| Graphic EQ | 10, 15 or 31 bands, drawn freely or by fader | 9 bands<sup>[2]</sup> |
| Parametric EQ | Up to 20 filters: bell, shelf, tilt, notch, band pass, and high and low pass from 6 to 48 dB per octave, each on both channels or one, and optionally dynamic | Not in its feature list |
| Headphone correction | AutoEq, with a strength control, a tuner to add bass or treble back, and reviewer measurements compared by ear | AutoEq, 5,000+ profiles bundled<sup>[3]</sup> |
| Fit to your ears | Hearing check, a separate EQ for each ear, and a guided A/B test that finds your preferred sound | Not in its feature list |
| Dynamics | Multiband compressor, dynamic EQ (Clarity), leveller, night mode on a schedule, limiter | Limiter with automatic preamp<sup>[3]</sup> |
| Loudness compensation | ISO 226 equal-loudness, with a usual volume per pair of headphones | ISO 226 equal-loudness<sup>[3]</sup> |
| Volume and hearing safety | Volume in 1% steps, and an estimate of the level at your ears with safe listening time | Not in its feature list |
| Automatic presets | Per output, per earbud noise mode and per app, with app presets layered over the device's | A profile for the connected headphones |
| Finding problems | Peak finder, frequency sweep, a blind A/B comparison, and speaker and car measurement with the microphone | Not in its feature list |
| Curves and files | 350-shape library, ParametricEQ and GraphicEQ import, GraphicEQ export, share codes | Not in its feature list |
| Ads and tracking | None. No analytics, no account | No ads<sup>[4]</sup> |
| Availability | GitHub releases, Android 11 and newer, tested on [a small number of phones](INSTALL.md#tested-phones) so far | Google Play, 5.5 million+ installs<sup>[4]</sup> |

## Where Wavelet is ahead

- **It's on Google Play**, with years of testing across millions of phones.
- **Its AutoEq database works offline**, where Eigentone downloads a profile when you ask for one.

## Which to choose

| Choose Wavelet if you want | Choose Eigentone if you want |
|---|---|
| The simplest one-tap correction | To shape the sound in detail |
| Years of testing on millions of phones | To fit the sound to your own ears |
| To install from Google Play | To know exactly what the app does, and change it |

## Sources

Wavelet details are as of November 2026, from its listings and coverage, and may have changed since.

1. [XDA Developers](https://www.xda-developers.com/make-your-headphones-sound-better-automatic-eq-wavelet/) lists reverberation, virtualizer and bass tuner as an in-app purchase.
2. XDA Developers and [Softpedia](https://mobile.softpedia.com/apk/wavelet/) describe a 9-band graphic EQ.
3. Its [Google Play listing](https://play.google.com/store/apps/details?id=com.pittvandewitt.wavelet) and [SourceForge listing](https://sourceforge.net/app/wavelet-headphone-specific-eq/).
4. [AppGoblin](https://appgoblin.info/apps/com.pittvandewitt.wavelet).

> [!NOTE]
> "Not in its feature list" means we couldn't find it described, not that it's certainly missing. Corrections are welcome as an [issue](https://github.com/Dragjon/eigentone/issues).
