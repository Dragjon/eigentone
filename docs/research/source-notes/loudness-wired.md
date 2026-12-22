# Wired headphone listening level reference: phone output voltage, EN 50332 / IEC 62368-1 limits, open sensitivity datasets

[← Back to the research index](../README.md)

Research date: 2026-12-17.

## Q1. EN 50332-2 / IEC 62368-1 limits (27 mV / 150 mV) and how Android enforces safe media volume

### Takeaway
The legacy IEC 62368-1 clause 10.6 limits for personal music players are: a warning is required above 85 dB(A) or 27 mV RMS (RS1), with a ceiling of 100 dB(A) or 150 mV (RS2). A newer amendment (EN IEC 62368-1 A11:2020) adds a dose-based option: RS1 is 80 dB(A) or 15 mV, and RS2 is a weekly dose of 80 dB, with a 100 dB(A) / 150 mV short-term limiter. Android puts the warning on wired and USB headsets at a "safe" volume index or dBFS level. Newer Android versions use Computed Sound Dose (CSD), with a default RS2 of 100 dBA. None of this gives an app a reliable absolute voltage. It does make 150 mV the theoretical EU ceiling for programme noise.

### Cited Findings
- PMPs need user protection if they can deliver 85 dB(A) or 27 mV RMS with a static test signal. The protection is an active warning above that level, with a maximum of 100 dB(A) or 150 mV. — [ITU workshop, Thomas Lund slides](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Abstracts-and-Presentations/S2P1-Thomas-Lund.pdf)
- IEC 62368-1:2014 put these "phase 1/2" requirements in clause 10.6. Edition 3 (2018) added a dose-measurement option, and edition 4 (2023) left it unchanged. RS1 is "safe"; RS2 is safe only with warnings that the user must accept. — [ITU 2023 presentation](https://itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P02.pdf)
- EN IEC 62368-1:2020/A11:2020 adds new RS1 (80 dB(A) / 15 mV) and RS2 (weekly sound exposure of 80 dB, or an equivalent voltage or digital level) limits. The limiter must cap short-term exposure at 100 dB(A) / 150 mV, integrated over the past 180 s. — [iTeh catalogue summary of A11:2020](https://standards.iteh.ai/catalog/standards/sist/7f899651-a0c1-4092-a0d2-34161ce557d8/sist-en-iec-62368-1-2020-a11-2020)
- The EN 50332-2:2013 national adoption lists "deletion of limits" as a significant change. The numeric limits now sit in the product safety standards (EN 60950-1 / EN 60065, now EN 62368-1), and EN 50332 is only the measurement method. — [Slovak standards body record](https://normy.normoff.gov.sk/norma/118617/nahlad); [EN 50332-1 search summary / iTeh](https://standards.iteh.ai/catalog/standards/clc/7085b852-8a41-4dc9-b527-72c8be8f0778/en-50332-1-2000)
- Typical OEM wording from a Lenovo manual: "complies with EN 50332-2 Sub clause 7. This specification limits the computer's maximum wide band true RMS output voltage to 150 mV". It also says headphones should comply with EN 50332-2 (Clause 7 limits) "for a wide band characteristic voltage of 75 mV." — [Lenovo safety page](https://download.lenovo.com/pccbbs/pubs/flex_3_11_05/html_en/EN/safety_headphone.html)
- A secondary source on digital audio players says a warning is required once output reaches 27 mV into 32 Ω, and volume can go higher only after warnings. — [Addicted to Audio blog](https://addictedtoaudio.com.au/blogs/how-things-work/why-some-digital-audio-players-just-aren-t-loud-enough)
- In AOSP `SoundDoseHelper.java`, the safe index is read as `R.integer.config_safe_media_volume_index * 10`. Safe volume applies to `DEVICE_OUT_WIRED_HEADSET` and `DEVICE_OUT_USB_HEADSET`, among others. The code has `UNSAFE_VOLUME_MUSIC_ACTIVE_MS_MAX = 20 * 3600 * 1000` (20 hours): safe volume is re-enabled after 20 h of cumulative loud listening. `config_safe_media_volume_usb_mB / 100.0f` gives a dBFS target, and a binary search over music volume indices (`AudioSystem.getStreamVolumeDB`) finds the index that matches `mSafeMediaVolumeDbfs`. CSD starts disabled until the MCC (country) is read in `onConfigureSafeMedia()`, so the feature depends on the country. A momentary-exposure warning has a 5000 ms timeout. — [AOSP SoundDoseHelper.java (mirror)](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/main/services/core/java/com/android/server/audio/SoundDoseHelper.java)
- The USB safe-volume gain defaults to -37 dBFS (`mSafeMediaVolumeDbfs`, "defaulting to -37dB"). An earlier commit used -30 dBFS, so the default varies by Android version. — [/e/OS frameworks_base commit](https://gitlab.e.foundation/e/os/android_frameworks_base/-/commit/153be1991d1be3f1b0a371b8547e198d4cf823fe) (secondary, a fork of AOSP)
- Android Sound Dose (Android 14+): the AIDL `ISoundDose` default RS2 upper bound is 100 dBA (`DEFAULT_MAX_RS2 = 100`), and the minimum configurable value is 80 dBA (`MIN_RS2 = 80`), both from IEC 62368-1 3rd ed. CSD integrates momentary exposure levels (MEL) over a rolling 7-day window. The user is warned at each 100 % CSD step; if the user does not acknowledge, volume drops to the RS1 level (IEC 62368-1 Table 39). If the HAL cannot provide MEL, the framework computes it from the rendered output (MelProcessor/MelAggregator). OEMs may bypass the AOSP implementation. — [source.android.com Sound dose](https://source.android.com/docs/core/audio/sound-dose)

### Inferences
- If a phone made its digital full scale (programme noise) equal to 150 mV at the jack, an EN 50332-2 compliant headphone would reach about 100 dB(A) at maximum volume. That headphone has a 75 mV wide-band characteristic voltage, which I believe is the voltage giving 94 dB(A) with programme noise (see Gaps). 150 mV is 75 mV + 6 dB, so 94 + 6 = 100 dB(A). This reading is consistent with the arithmetic but is not confirmed from the standard's text.
- In practice the phone does not know the headphone, so EU limiting is done in software: a warning at the safe index, and a CSD-based reduction. It is not a hard analog cap. The Apple EU dongle shows that some vendors also halve the hardware maximum (see Q2), but a 0.5 V maximum is still well above 150 mV. Real EU devices therefore do not appear to cap the jack at 150 mV at 0 dBFS. The 100 dB(A) / 150 mV figure applies to a programme-noise signal, which sits well below full scale, rather than to a 0 dBFS sine.
- For the app: `config_safe_media_volume_index` is not readable by third-party apps without reflection or resource lookup. However, `Resources.getSystem().getIdentifier("config_safe_media_volume_index","integer","android")` may work on many builds. This has not been verified.

### Gaps
- I could not get the paywalled EN 50332-1/-2 and IEC 62368-1 text. Not verified: the 94 dB(A) at 75 mV definition, the exact programme simulation noise spectrum (IEC 60268-1), and whether the 27/150 mV figures are measured with programme noise into an open circuit or into 32 Ω.
- I did not get the AOSP `core/res/res/values/config.xml` default for `config_safe_media_volume_index` (commonly cited as 10 of 15, but not verified in this session).

## Q2. Measured maximum output voltages of phones and USB-C dongles

### Takeaway
The Apple USB-C dongle is about 1 Vrms in the US version (A2049) and about 0.5 Vrms in the EU version (A2155). The original Pixel was about 0.43 Vrms in one measurement and about 0.99 V in another. Older iPhones were about 1 Vrms. A sensible default is 0.5 Vrms for EU or unknown regions and 1.0 Vrms for non-EU, with a plausible range of 0.4 to 2 Vrms.

### Cited Findings
- Apple USB-C to 3.5 mm adapter: EU model A2155 is 0.5 V, and US/Canada model A2049 is 1 V. These figures are attributed to WatchGeneration. ASR measured Apple's output impedance at 0.9 Ω, against 7.6 Ω for the Google Pixel V2 dongle. — [audioreviews.org Apple adapter review](https://www.audioreviews.org/apple-audio-adapter-review/)
- Reference Audio Analyzer measured the A2155 (EU) at about -5.6 dBV, which is about 0.5 Vrms at maximum. — [Reference Audio Analyzer A2155 report](https://reference-audio-analyzer.pro/en/report/dac/apple-usb-c.php)
- Forum reports agree that A2049 is about 1 V and A2155 is about 0.5 V, a gap of about 6 dB. Posters attribute the difference to EU hearing-safety regulation. — [diyAudio thread](https://www.diyaudio.com/community/threads/usb-c-headphone-adaptor.406294/); [Head-Fi Apple adapter comments](https://www.head-fi.org/showcase/comments/5106/)
- Google USB-C adapter: one Head-Fi user reports a "line out mode (max. 1.88 Vrms)" that is triggered by high impedance. This is a forum claim and is not verified by ASR. — [Head-Fi USB-C dongle thread](https://www.head-fi.org/threads/usb-c-to-3-5mm-adapters-dac-lets-find-the-best.908839/page-230)
- Original Google Pixel: about 0.427 Vrms maximum on Head-Fi, which the poster attributed to digital capping in the mixer. Android Authority measured the Pixel XL at about 0.99 V, so the two sources conflict. — [Head-Fi Pixel thread](https://www.head-fi.org/threads/google-pixel-phone-audio-quality.822143/post-12969038); [Android Authority best audio 2016](https://androidauthority.com/best-android-2016-audio-738746)
- iPhone 5 / 5S: Ken Rockwell gives about 1 Vrms maximum output and a 4.5 Ω output impedance (iPhone 5). — [Ken Rockwell iPhone 5](https://kenrockwell.com/apple/iphone-5/audio-quality.htm); [iPhone 5S](https://kenrockwell.com/apple/iphone-5s-audio-quality.htm)
- AnandTech measured older phones in mW. For example, the Galaxy S4 was about 3.9 mW, with the load given in the article. — [AnandTech smartphone audio testing](https://anandtech.com/print/7567/smartphone-audio-quality-testing)
- The Android USB-C-to-analog adapter spec (source.android.com) gives no output voltage requirement, only device classes (headphones < 1 kΩ, line out). — [AOSP USB adapter spec](https://source.android.com/docs/core/interaction/accessories/headset/usb-adapter)

### Inferences
- Default assumptions for the app:
  - EU or unknown region: 0.5 Vrms at 0 dBFS (the Apple EU dongle is the reference point).
  - Non-EU: 1.0 Vrms.
  - Let the user override the voltage, because Samsung, Google and OEM-jack figures are poorly documented.
- The app can tell the source apart through `AudioDeviceInfo.TYPE_USB_HEADSET` / `TYPE_WIRED_HEADPHONES` and the product name (e.g. "USB-C to 3.5mm Headphone Jack Adapter"), and map known dongles to their measured voltage.
- Output impedance (0.9 to 7.6 Ω) matters little for 32 Ω or higher loads. For 16 Ω IEMs it subtracts about 1 to 3 dB.

### Gaps
- I found no reliable measured maximum Vrms for the Samsung USB-C dongle (EE-UC10J) or for current Pixel or Galaxy devices. ASR returned HTTP 403, so I could not read its Apple vs Google review numbers directly.
- GSMArena's audio test reports loudness and quality ratings, not jack voltage. I found no usable voltage data there.

## Q3. Open headphone sensitivity datasets

### Takeaway
temirowski/headphone-amp-database is the best fit: CC BY 4.0 (commercial use allowed), 578 headphones, sensitivity normalised to dB/mW with dB/V alongside, impedance, and a source URL per row. Its figures are manufacturer claims. Sound-Library includes ASR-measured "mV for 94 dB SPL" data but states no licence. AutoEq has no sensitivity data.

### Cited Findings
- temirowski/headphone-amp-database covers 578 headphones and IEMs (345 over-ear/on-ear, 222 IEMs, 11 electrostatic) and 280 amps, dongles and interfaces. It is licensed CC BY 4.0, commercial use included.
  - Columns include sensitivity (dB/mW, with dB/V alongside), `published_unit`, `impedance_ohm`, `published_impedance`, `power_mw_at_100db`, `published_value`, `published_condition`, `basis`, `source_url` and `page`.
  - Files: `headphones.csv`, `sources.csv` and `brands.csv`, plus JSON versions with the licence in the header.
  - Snapshot date is 2026-10-10.
  - Suggested attribution: "Data: The Phone Path (thephonepath.com), CC BY 4.0".
  - The README notes: "These are manufacturer claims, not measurements"; spec sheets were "read and collected with AI assistance"; and rows marked `unit-not-stated-by-maker` may be off by 10 to 15 dB, so filter them out.
  — [GitHub repo](https://github.com/temirowski/headphone-amp-database)
- The Phone Path (the site behind that repo) uses 100 dB SPL as its reference target. Its converter formula is "dB/mW = dB/V − 10·log10(1000/Z)", and it warns that the two conventions "sit up to 21.0 dB apart". Its example: the HD 600 needs 6.6 mW / 1.41 V for 100 dB SPL. — [thephonepath.com](https://thephonepath.com)
- Sha1rholder/Sound-Library is archived and states no licence.
  - "over-ear sensitivity official.csv" holds manufacturer sensitivity, impedance, driver type and open/closed design.
  - "over-ear sensitivity asr.csv" holds the ASR-measured voltage (mVrms) to reach 94 dB SPL and the impedance at 1 kHz.
  — [GitHub repo](https://github.com/Sha1rholder/Sound-Library)
- AutoEq aggregates frequency-response measurements from oratory1990, crinacle, Rtings and others. I found no sensitivity field in its documentation. — [AutoEq wiki](https://www.github.com/jaakkopasanen/AutoEq/wiki); [rezzeted fork description](https://github.com/rezzeted/AutoEq)

### Inferences
- AutoEq and squig.link frequency-response data are normalised (usually to a reference level) for graph comparison, so they cannot give absolute sensitivity. I did not verify squig.link specifically.
- The best plan is to bundle the temirowski CSV and show the attribution string in the app's About or licence screen. Sound-Library ASR data should not be bundled because it has no licence; it could only be used as an internal cross-check.
- Model matching:
  1. Normalise brand and model (lowercase, strip punctuation and words such as "wired" or "headphones").
  2. Match against the `brands.csv` aliases plus the model.
  3. Fall back to fuzzy matching (token-set ratio), with the user confirming the match.
  4. Android cannot read a wired headphone's model, so the user must pick it from a list.

### Gaps
- I did not count how many popular wired models are covered (e.g. Sennheiser HD 600 is confirmed; KZ, Moondrop and Apple EarPods were not checked). Next step: download `headphones.csv` and check.
- I could not determine whether the ASR-derived data in Sound-Library is redistributable.

## Q4. Converting sensitivity to estimated dBA with music

### Takeaway
SPL = S(dB/V) + 20·log10(V_out). If sensitivity is in dB/mW: S(dB/V) = S(dB/mW) + 10·log10(1000/Z). Real music at 0 dBFS peaks has an RMS level well below full scale, so the estimated dBA from programme material is lower than the sine-at-full-scale figure. I found no citable correction value.

### Cited Findings
- The conversion between dB/mW and dB/V is "dB/mW = dB/V − 10·log10(1000/Z)", and voltage and power relate by V = √(P·Z). — [The Phone Path](https://thephonepath.com)
- Power into a load depends on voltage: 1.0 Vrms is about 62.5 mW into 16 Ω and about 3.3 mW into 300 Ω. — [search summary of Head-Fi/Android Authority context](https://www.head-fi.org/threads/google-pixel-phone-audio-quality.822143/post-12969038)
- The regulatory measurement uses a simulated programme signal (IEC 60268-1 programme simulation noise) and a "wide band characteristic voltage", not a 1 kHz sine. The EN 50332-2 table of contents includes "Simulated programme signal characteristic voltage". — [EN 50332 catalogue entries](https://standards.iteh.ai/catalog/standards/clc/c7550dae-b1b9-41b9-87b8-620dc3ab68c8/en-50332-2-2013); [Lenovo](https://download.lenovo.com/pccbbs/pubs/flex_3_11_05/html_en/EN/safety_headphone.html)

### Inferences
- A suggested app formula:
  - `max_SPL_sine = S_dBV + 20·log10(V_max)`
  - `est_dBA_music = max_SPL_sine − crest_correction`
  - The correction is the RMS level of loudness-normalised music below 0 dBFS. Modern masters sit around -8 to -14 dBFS RMS; streaming normalisation at -14 LUFS puts it lower still. These ranges come from general audio knowledge and are not sourced in this session.
  - Example: a 32 Ω, 105 dB/mW headphone is 105 + 10·log10(1000/32) = 105 + 14.9 = 119.9 dB/V. At 0.5 V that gives 119.9 − 6 = 113.9 dB SPL (sine at full scale). With about 10 dB programme crest/RMS correction, the estimate is about 104 dBA.
- A-weighting of 1 kHz is 0 dB. Headphone sensitivity is quoted at 1 kHz, and programme noise has a broadband spectrum. For headphones with a roughly diffuse-field-like response, A-weighted SPL with programme noise is within a few dB of the 1 kHz figure. This is not sourced; treat it as ±3 dB uncertainty.
- A volume index maps to output through `AudioManager.getStreamVolumeDb(STREAM_MUSIC, index, deviceType)` (API 28+). Adding this dB value to the max-output estimate gives a per-step dBA.

### Gaps
- I found no primary source giving the measured difference between 1 kHz sensitivity and IEC 60268-1 programme-noise dBA for real headphones.
- I found no source for a standard "music crest factor" correction used by Apple or Android CSD. The Android CSD MEL is computed from rendered output, but its calibration per headphone is HAL-specific.
