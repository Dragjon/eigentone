# Per-model maximum listening level of Bluetooth headphones and earbuds: datasets and review-site measurements

[← Back to the research index](../README.md)

Research date: 2026-12-17. "Measured" = a third party put the product on a coupler/ear simulator or meter. "Claimed" = manufacturer or retailer figure. Unless stated otherwise, none of the values below come with a licence that lets an app bundle them.

## Q1. Are there open datasets listing max SPL / max volume for Bluetooth headphones?

### Takeaway
I found no open dataset (GitHub, Kaggle, Zenodo, Hugging Face, data portals) that lists measured maximum output per Bluetooth headphone or earbud model. Open data exists only as (a) small academic tables, mostly for children's headphones or wired earbuds, some under CC licences, and (b) tiny hand-built tables inside hobby GitHub apps that copy review-site numbers.

### Cited Findings
- A generic web search for a GitHub/Kaggle/Zenodo dataset of headphone max SPL returned nothing relevant. The nearest GitHub repo (superbestaudiofriends/headphone-measurements-frequency-response) holds frequency-response data only, with no max SPL. — [GitHub](https://github.com/superbestaudiofriends/headphone-measurements-frequency-response/blob/master/README.md)
- Zenodo hits were unrelated loudness-perception or HRTF datasets (e.g. "Levels at eardrum and psychoacoustical data in loudness mismatch experiments"), not device max-output data. — [Zenodo 4556669](https://zenodo.org/record/4556669); [Zenodo 7193938](https://doi.org/10.5281/zenodo.7193938)
- `gh search repos` for "max spl headphones" returned no repos. "headphone loudness" returned only small apps, not datasets: CoComStudios/Muffler (no licence listed), Deva-1903/earwise (MIT; estimates level from the OS volume curve, with no per-model SPL table), and Shizub/airpods-sound-levels (MIT). Searched 2026-12-17. — [github.com/Shizub/airpods-sound-levels](https://github.com/Shizub/airpods-sound-levels); [github.com/Deva-1903/earwise](https://github.com/Deva-1903/earwise)
  - Shizub/airpods-sound-levels `airpods_levels/devices.py` holds a "Reference SPL in dB(A) produced by a 0 dBFS RMS signal at 100 % volume" table. AirPods 3 = 105.7 and AirPods Max = 108.3 are marked "measured" and copied from HeadphonesAddict (MiniDSP H.E.A.R.S, white noise). Fallback name-matched values are AirPods Max 108.3, AirPods Pro 104.0 and AirPods 105.0. — [devices.py](https://github.com/Shizub/airpods-sound-levels/blob/HEAD/airpods_levels/devices.py)
- **Academic table, CC BY 4.0 (usable with attribution):** Stone, Harrison, Wilbraham & Lough (2019), *Trends in Hearing* 23, "Consumer-Grade Headphones for Children: Limited Effectiveness of 'Level Limiters'". Method: head-and-torso simulator, results referenced to equivalent A-weighted diffuse-field SPL. Signal: EN 50332-1 programme simulation noise at −10 dB rms, plus −20 dB rms PSN and 500 Hz tone pips. The products were chosen in 2018–early 2019. Bluetooth maxima in dB(A) (phone / tablet / laptop): Puro Sound Labs BT2200 79.2 / 79.2 / 79.8 (hard limiter); LilGadgets Untangled Pro 87.4 / 86.5 / 86.4. Six models in total, only two of them Bluetooth. — [PMC6928536](https://pmc.ncbi.nlm.nih.gov/articles/PMC6928536/), [DOI 10.1177/2331216519889232](https://doi.org/10.1177/2331216519889232) (via PubMed)
- **Academic table, wired earbuds, CC BY-NC-ND 3.0 PL:** Fasanya, Reeves & Francis, J Hear Sci 2025;15(2):41–51 (published online 2025-10-08). Method: GRAS 45CB acoustic test fixture, LAeq in dBA, at volumes of 20–100 %. Earbuds were the *wired* Panasonic RP-HJE120 and Samsung EO-EG920. Mean dBA at 100 %, right/left: Samsung earbud on a Samsung Galaxy phone 98.8 / 100.7; on an iPhone 6 97.7 / 98.4; on a Google Pixel 89.0 / 91.9. Panasonic earbud on an iPhone 97.3 / 99.3. Same earbud, different phone, gives roughly a 9–10 dB spread. This is not Bluetooth, and the ND licence forbids derivatives. — [J Hear Sci PDF](https://www.journalofhearingscience.com/pdf-197358-129532?filename=VARIABLE+EARBUD+OUTPUT.pdf), DOI 10.17430/jhs/197358
- An older PMC table gives maximum output in dB SPL on a 2-cc coupler for a wired Sennheiser CX300 across iPhone models. — [PMC8196774 table](https://pmc.ncbi.nlm.nih.gov/articles/PMC8196774/table/ijerph-18-05529-t002)
- Stereophile/InnerFidelity's legacy datasheet compilation lists, per model, the volts needed for 90 dB SPL (a sensitivity figure). This is wired/analog and gives no Bluetooth maximum. — [stereophile.com AllGraphs.pdf](https://stereophile.com/images/ifmeasure/AllGraphs.pdf)

### Inferences
- An app cannot bundle a ready-made, licensed, per-model Bluetooth max-SPL dataset today. It would have to build its own (own measurements or user calibration) or get permission from a review site.
- Coverage of popular models (AirPods, AirPods Pro, Galaxy Buds, Pixel Buds, Sony WH/WF-1000XM, Bose QC, Beats, JBL) in open data is essentially nil. The only open numbers for AirPods are the two HeadphonesAddict-derived values in an MIT hobby repo, and those values are HeadphonesAddict's copyrighted content.

### Gaps
- I did not search Kaggle or Hugging Face directly (only via web search), so a small, obscure upload could have been missed.
- No data.gov-style portal publishing per-model max output was found.

## Q2. Which review sites measure max volume per model, and how?

### Takeaway
RTINGS is the only large-scale review site with a dedicated per-model "Bluetooth Max SPL" metric on a B&K 5128 head. Since March 2026 that value is paywalled ("Lock dB" in the page JSON), and RTINGS' terms forbid reproduction. Notebookcheck gives a single "loudness" dB figure in many reviews, but the method is not clearly documented. HeadphonesAddict and a few blogs did one-off measurements. SoundGuys, Which?, CHOICE and What Hi-Fi do not publish max-level figures. Stiftung Warentest measures max level only in its children's-headphone tests.

### Cited Findings
**RTINGS**
- Test Bench 2.0 groups "impedance, sensitivity, and Bluetooth max SPL with an impedance graph" under "Electrical Aspects". — [RTINGS TB 2.0 changelog](https://www.rtings.com/headphones/tests/changelogs/2-0) (from a search snippet; the page body is client-rendered)
- Methodology text: "For Bluetooth headphones, we report maximum SPL at full volume." The box "adds an impedance graph (for analog headphones), as well as a Max SPL value for Bluetooth headphones". General calibration: "The headphones are calibrated to 94 dB/SPL with a normalized test tone". The rig is a B&K 5128 with an Audio Precision AP517b. — [RTINGS sound-quality tests](https://www.rtings.com/headphones/tests/sound-quality); [RTINGS how we test](https://www.rtings.com/headphones/learn/how-we-test); [RTINGS THD test](https://www.rtings.com/headphones/tests/sound-quality/total-harmonic-distortion)
- The exact signal (noise vs. sine), the weighting (dB vs. dBA) and the source device for the max-SPL test were not found in any fetchable text. This is a gap.
- The metric is re-measured after firmware changes. For example, the Audeze Maxwell 2 page says "every sound result … is new, as is Bluetooth Max SPL" after firmware 1.0.5.9.1. — [RTINGS Audeze Maxwell 2](https://rtings.com/headphones/reviews/audeze/maxwell-2)
- **Own inspection (2026-12-17)** of the HTML of the RTINGS compare page (AirPods Pro vs AirPods 3rd gen):
  - The test is defined as `{"name":"Bluetooth Max SPL","kind":"number","test_bench_id":"252","original_id":"30841","has_score":false,"has_table_tool_link":true}` under the "Electrical Aspects" group (original_id 30839), next to "Sensitivity @1kHz-1V" (30842).
  - The result is served as `"rendered_value":"<span class=\"e-blurred\">Lock</span> dB","unblurred":false`, i.e. paywalled for anonymous users.
  - The metric therefore exists, has a Table Tool column, and is not scored. Values for AirPods Pro 3, Sony WH-1000XM6, AirPods 4, Galaxy Buds3 Pro, WF-1000XM5, Bose QC Ultra, Pixel Buds Pro 2 and Beats Studio Pro could not be read. — [RTINGS compare page](https://www.rtings.com/headphones/tools/compare/apple-airpods-pro-vs-apple-airpods-3rd-generation/1625/29239)
- Paywall: on 2026-03-04, Back2Gaming reported that "all in-depth product analysis and full lab test results are now restricted exclusively to paying members", explicitly to combat AI scraping. — [Back2Gaming](https://www.back2gaming.com/news/rtings-locks-full-test-results-behind-a-paywall-to-combat-ai-scraping/)
- RTINGS Terms of Use (effective 2016, updated 2020) prohibit modification, reproduction and derivative works of the site's material. — [RTINGS Terms of Use](https://rtings.com/company/terms-of-use)
- A third-party Apify "RTINGS scraper" exists. This is the scraper's claim, not RTINGS' permission. — [Apify](https://apify.com/crawlerbros/rtings-scraper)
- RTINGS publishes "SPL at max volume" for *speakers* (most land between 80 and 100 dB). This is a separate test, not for headphones. — [RTINGS speaker dynamics](https://www.rtings.com/speaker/tests/sound/dynamics)

**Notebookcheck**
- Earbud and headset reviews quote a single loudness figure:
  - Nothing Ear (3a): "speakers can play relatively loud (88.9 dB)". The same review's comparison lists Samsung Galaxy Buds3 FE at 92.8 dB. — [Notebookcheck Nothing Ear (3a)](https://www.notebookcheck.net/High-quality-in-ear-headphones-at-a-fair-price-Nothing-Ear-3a-review.1411007.0.html)
  - JBL Quantum 950 headset: 92.7 dB (review dated 2026-04-13). — [Notebookcheck JBL Quantum 950](https://www.notebookcheck.net/JBL-Quantum-950-review-Versatile-headset-impresses-in-the-test-with-build-quality-and-features.1272147.0.html)
- The only method described is for THD: a 1 kHz sine "recorded by a linear measuring microphone (measuring distance: approx. 1 cm) in an artificial head". The pages do not state that this setup produced the loudness figure, nor its weighting or source device. — same sources
- No per-model Notebookcheck loudness figures for AirPods, Sony WF/WH-1000XM, Galaxy Buds Pro or Pixel Buds Pro were found in search. Coverage per model is unverified.

**HeadphonesAddict** (copyright "All rights reserved"; published 2024-01-10)
- Rig: MiniDSP H.E.A.R.S; weighting not stated. AirPods 3 at 100 %: 105.7 dB with REW white noise from a Windows laptop; 83.4–84.2 dB with a Spotify white-noise track; 91.9–96.1 dB with a song, depending on source (iPad, Galaxy S21, HP laptop).
- AirPods Max at 100 %: 108.3 dB (REW white noise) and 81.5–88.7 dB (Spotify tracks).
- The iOS Headphone Audio Level read higher than the MiniDSP: AirPods 3, 91 vs 84.2 (white noise) and 98 vs 96.1 (song); the source summary gives an average of about 6.9 dB higher.
- — [HeadphonesAddict: How loud are AirPods](https://headphonesaddict.com/how-loud-are-apple-airpods/)

**The Culture Mom** (blog, non-accredited)
- Method: "calibrated sound level meter at the driver, A-weighted, averaged over 60 seconds", using pink noise and music at maximum device volume with limits off. The site calls the figures comparative, not absolute.
- Measured: Apple AirPods (4th gen) 102 dBA unlimited, 85 dBA with iOS Reduce Loud Audio; Sony WH-CH520 103; Skullcandy Crusher Evo 106; Belkin SoundForm Mini 89 (claimed 85); JLab JBuddies Studio 88 (claimed 85); Puro BT2200s 86 (claimed 85); LilGadgets Untangled Pro 94 (claimed 93); Onanoff BuddyPhones Play+ 76 / 87 / 95 across its 75 / 85 / 94 modes.
- — [theculturemom.com](https://theculturemom.com/best-headphones-for-kids/)

**SoundGuys**
- Their methodology uses a B&K 5128 and SoundCheck, but no max-volume/max-SPL test is described. The only level figure is that battery tests run music "peaking at 75dB(SPL)". — [SoundGuys how we test](https://soundguys.com/how-we-test/)
- Their "how loud are your headphones" article gives DIY SPL-meter advice and the NIOSH table only, with no per-model values. — [SoundGuys](https://www.soundguys.com/how-to-find-out-how-loud-your-headphones-are-62390/)

**Which? / CHOICE / Stiftung Warentest**
- Which?: their "how we test" material covers an expert listening panel, ANC on a synthetic reference ear, and comfort. Search found no max-volume metric. — [Which? how we test headphones](https://www.which.co.uk/reviews/headphones/article/how-we-test-headphones)
- CHOICE: "Experts also conduct frequency response, harmonic distortion and sound pressure measurements". There is no mention of a published max-volume result. — [CHOICE how we test](https://www.choice.com.au/electronics-and-technology/home-entertainment/personal-listening/articles/how-we-test-headphones)
- Stiftung Warentest: its children's-headphone test (12 models, 2024) measured maximum volumes; three were "zu laut". Per secondary reports, the Tigerbuddies were 79 dB(A), JBL JR310 79 dB(A) and OTL PK0758 76 dB(A); one loud model reached up to 100 dB. Results are paywalled. — [test.de Kinderkopfhörer](https://www.test.de/Kinderkopfhoerer-im-Test-5718064-0/); [wunderweib (secondary)](https://www.wunderweib.de/kinderkopfhoerer-bei-stiftung-warentest-die-top-3-fuer-sicheres-hoerspiel-und-musikhoeren-126725.html); [techbook (secondary)](https://www.techbook.de/entertainment/sound/kinder-kopfhoerer-warentest)
- An older test.de article notes that DIN EN 50332 caps maximum SPL at 100 dB for players with headphones. — [test.de MP3-Spieler](https://www.test.de/MP3-Spieler-20-Geraete-im-Test-1744093-1744095/)
- No Stiftung Warentest max-level values for adult Bluetooth headphones were found. Their Bluetooth headphone test pages exist but are paywalled. — [test.de Bluetooth-Kopfhörer](https://www.test.de/Bluetooth-Kopfhoerer-Test-4378783-5471088/)

**Others checked**
- Hardware Busters publishes SPL graphs for headsets (e.g. Corsair HS80 Max) but no max-SPL number in the text. — [hwbusters](https://hwbusters.com/audio/corsair-hs80-max-wireless-review/6/)
- Searches returned no ASR (Audio Science Review) max-SPL measurements for wireless earbuds.
- A head-fi B&K 5128 thread on the AirPods Max reports THD at 90/100/110 dB SPL. That implies the AirPods Max reaches at least 110 dB SPL on that rig, but it is not a max-volume figure. — [head-fi](https://www.head-fi.org/threads/apple-airpods-max-measurements-brüel-kjær-5128.951184/)
- **Marketing/listicles (not measurements):**
  - ProducerHive lists "max volume" for earbuds from 93 dB (Anker) to 110 dB (Back Bay Tempo 30); these are listed/manufacturer figures. — [ProducerHive](https://producerhive.com/buyer-guides/bluetooth-headphones/loudest-wireless-earbuds/)
  - powersof10.com claims it measured 47 TWS models, but the page returned HTTP 403 and could not be verified. — [powersof10](https://powersof10.com/best-loudest-earbuds/)
  - snapdecibelmeter.com quotes an 84.1–113.1 dBA range without naming its study. — [snapdecibelmeter](https://snapdecibelmeter.com/articles/how-loud-are-headphones-at-max-volume)
  - Soundcore and Treblab "loudest earbuds" pages are brand marketing. — [Soundcore](https://www.soundcore.com/uk/blogs/earbuds/loudest-earbuds); [Treblab](https://treblab.com/blogs/news/loudest-bluetooth-earbuds)
- **Apple:** iOS headphone-level measurements "are most accurate when using Apple or Beats headphones"; for other headphones, levels "can be estimated based on the volume of your iPhone". This implies Apple holds internal per-model calibration that is not published. — [Apple iPhone User Guide](https://support.apple.com/guide/iphone/check-your-headphone-levels-iph0596a9152/15.0); [Apple HT211218](https://support.apple.com/HT211218)

### Inferences
- For an app, RTINGS "Bluetooth Max SPL" is the best-coverage, most consistent per-model source: hundreds of models on one B&K 5128 rig, re-tested after firmware changes. It is legally unusable without a licence: paywalled since March 2026 and reproduction is prohibited. Contacting RTINGS for a data licence is the only clean route.
- Figures from different sites are not comparable. The same AirPods 3 gave 105.7 dB (full-scale white noise from REW) vs 83–96 dB (Spotify content) on one rig. Signal level (0 dBFS noise vs mastered music), weighting, source device and coupler (ear simulator vs "SPL meter at the driver") shift results by 10–20 dB.
- Notebookcheck's figures (about 89–93 dB) are systematically lower than full-scale-noise figures (about 102–108 dB). That fits a 1 kHz sine or a lower-level signal, but it is not confirmed.

### Gaps
- RTINGS max-SPL numeric values for popular models: paywalled, not retrieved.
- RTINGS max-SPL test signal, weighting and source phone: not found in fetchable text (pages are client-rendered).
- Consumer Reports, Kassensturz, Hifi.de, What Hi-Fi, Crinacle/squig.link and Golden Ears: no evidence found that any publishes a per-model maximum-level figure. I did not fetch each site's methodology page, so this is "not found", not "confirmed absent". Crinacle/squig.link graphs are frequency responses, normally level-normalised (inference, not sourced).
- Which? and CHOICE may record SPL internally (CHOICE mentions "sound pressure measurements"), but no published per-model max figure was found.

## Q3. Community-maintained lists of earbud/headphone max output levels

### Takeaway
No substantial community list exists. The nearest are small MIT-licensed hobby apps with a handful of AirPods values copied from HeadphonesAddict. Forum threads have occasional one-off measurements.

### Cited Findings
- Shizub/airpods-sound-levels (MIT, updated 2026-11-10) has a per-Apple-model reference-SPL table: two values marked measured, the rest are fallbacks. Its Apple Bluetooth PID-to-model map cites theapplewiki.com. — [repo](https://github.com/Shizub/airpods-sound-levels)
- Deva-1903/earwise (MIT, macOS) estimates loudness from the CoreAudio volume-to-dB curve, with no per-model SPL table. — [repo](https://github.com/Deva-1903/earwise)
- A sketchybar config on GitHub hard-codes `AIRPODS_PRO_3_SPL_CEILING_DB=100`. This is a personal, unsourced assumption. — found via `gh search code max_spl airpods` (maltedmilkshake/sketchybar-config)

### Inferences
- Any community list would mostly be derivative of RTINGS or HeadphonesAddict numbers, which carries the same licensing problem.

### Gaps
- I did not search Reddit (r/headphones, r/airpods) or head-fi in depth for crowd-sourced max-SPL spreadsheets.

## Q4. Typical range of max level, Bluetooth earbuds vs over-ears

### Takeaway
Measured full-volume outputs from the sources found are about 100–108 dB for mainstream earbuds and over-ears with full-scale noise. With real music or a sine, they are about 83–96 dB. Kids' "limited" Bluetooth headphones sit about 76–95 dBA. No source gives a clean earbud-vs-over-ear split; the differences are within method error.

### Cited Findings
- **Earbuds, full-scale/pink noise:** AirPods 3 105.7 dB ([HeadphonesAddict](https://headphonesaddict.com/how-loud-are-apple-airpods/)); AirPods 4 102 dBA ([Culture Mom](https://theculturemom.com/best-headphones-for-kids/)).
- **Earbuds, Notebookcheck method:** Nothing Ear (3a) 88.9 dB; Galaxy Buds3 FE 92.8 dB. — [Notebookcheck](https://www.notebookcheck.net/High-quality-in-ear-headphones-at-a-fair-price-Nothing-Ear-3a-review.1411007.0.html)
- **Over-ears:** AirPods Max 108.3 dB, white noise ([HeadphonesAddict](https://headphonesaddict.com/how-loud-are-apple-airpods/)); Sony WH-CH520 103 dBA and Skullcandy Crusher Evo 106 dBA ([Culture Mom](https://theculturemom.com/best-headphones-for-kids/)); JBL Quantum 950 headset 92.7 dB ([Notebookcheck](https://www.notebookcheck.net/JBL-Quantum-950-review-Versatile-headset-impresses-in-the-test-with-build-quality-and-features.1272147.0.html)).
- **Kids' Bluetooth headphones:** 79–87 dB(A) on a HATS, diffuse-field ([Stone et al. 2019](https://doi.org/10.1177/2331216519889232)); 76–95 dBA ([Culture Mom](https://theculturemom.com/best-headphones-for-kids/)).
- **Wired earbuds** for context: 89–101 dBA at 100 % on a GRAS 45CB, varying by phone. — [Fasanya et al. 2025](https://www.journalofhearingscience.com/pdf-197358-129532?filename=VARIABLE+EARBUD+OUTPUT.pdf)
- **Manufacturer/marketing claims:** 93–110 dB for "loudest earbuds", with outliers such as a 124 dB listing that gives no method. — [ProducerHive](https://producerhive.com/buyer-guides/bluetooth-headphones/loudest-wireless-earbuds/); [Treblab](https://treblab.com/blogs/news/loudest-bluetooth-earbuds)
- **Regulatory ceiling context:** EN 50332 caps players with headphones at 100 dB SPL. — [test.de](https://www.test.de/MP3-Spieler-20-Geraete-im-Test-1744093-1744095/)

### Inferences
- A reasonable app default for an unknown Bluetooth headphone at 100 % volume with 0 dBFS-RMS content is about 100–105 dB(A). Typical mastered music sits about 10–15 dB below that. This rests on a handful of measurements, not a dataset.
- Bluetooth max output is set by the headphone's own amplifier and DSP limiter rather than the phone. Source-device variation still appeared in HeadphonesAddict's tests (about 4 dB with music across iPad/Samsung/laptop for AirPods 3), probably because of source-side processing and volume curves (inference).

### Gaps
- No source compares many TWS and over-ear models on one rig in openly accessible form. RTINGS does, but behind a paywall, so a statistically sound earbud-vs-over-ear range could not be derived.
