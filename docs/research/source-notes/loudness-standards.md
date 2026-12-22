# Output levels of Bluetooth/wireless headphones at maximum volume: standards, regulations and studies

[← Back to the research index](../README.md)

Research date: 2026-12-17. Paywalled standard texts (EN 50332-x, IEC 62368-1) could not be read directly. Clause details below come from the ITU situation-analysis report, a test-lab/consultancy guide, AOSP documentation, and test reports quoted in search results. Treat clause numbers and draft-era figures as needing verification against the official texts.

## Q1. EN 50332-2/-3 and IEC 62368-1 clause 10.6: how they apply to Bluetooth/wireless headphones, and to the source versus the headset

### Takeaway
The EU framework (EN 50332-1/-2 test methods, with limits in IEC/EN 62368-1 clause 10.6, formerly EN 60065/EN 60950-1) defines safe output with programme simulation noise (PSN, IEC/HD 483-1 S2, pink-like spectrum, crest factor about 6.5 dB) played at maximum volume and measured on a HATS as an A-weighted, diffuse-field-equivalent LAeq. The defaults are ≤85 dB(A) (RS1) and a hard ceiling of ≤100 dB(A) (RS2) after an acknowledged warning. In the dose-based scheme (EN 50332-3:2017 and later IEC 62368-1 editions), RS1 drops to 80 dB(A), sound dose is tracked weekly (100 % = 1.6 Pa²h = 80 dB(A) for 40 h), and a momentary-exposure ceiling of 100 dB(A) still applies. A digital-input listening device (Bluetooth/USB headset) is specified in dBFS: RS2 = −10 dBFS and RS1 = −25 dBFS (or −30 dBFS when dose-based). The cited sources state that a separately sold cordless listening device must give ≤100 dB(A) when fed PSN at −10 dBFS. In practice, a compliant EU-market Bluetooth headset should therefore not exceed about 100 dB(A) (PSN, diffuse-field) when the phone sends a full-scale-minus-10 dB signal, and the phone (source) carries the warning, acknowledgement and dose duties.

### Cited findings
- EN 50332 applies to "battery-operated portable consumer audio entertainment equipment with mono or stereo headphones or earphones", e.g. "MP3 players in mobile phones, or PDAs and tablets". It excludes mains hi-fi, headphones for the hard of hearing, and work/two-way-radio headsets. — [ITU situation analysis report, "Standards for safe listening devices" (c. 2015-2016)](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf)
- EN 50332-1 (2013) covers "one package equipment" (player plus headphones sold together). The PSN test signal is "a pink noise signal which has been filtered to change the spectrum shape and then soft-clipped to reduce the crest factor", "played from the player at the maximum volume setting" and measured "using a Head and Torso Simulator (HATS)". Players capable of 85 dB(A) need "an active warning when SPL (of the test signal) is above 85 dB(A)" and "a maximum SPL no higher than 100 dB(A)". — [ITU situation analysis report](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf)
- EN 50332-2 (2013) handles players and headphones sold separately. Player output is measured at maximum volume "across a 32 Ω load". For headphones, "the voltage required to produce a sound level of 94 dB(A) is measured". "When a player producing 150 mV or less is combined with headphones which require 75 mV or more to produce … 94 dB(A), the sound level of the combination must be 100 dB(A) or less." — [ITU situation analysis report](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf)
- EN 50332 itself specifies only methods. The limits sit in EN 60065 / EN 60950-1 (2011 features: "standard acoustic output level LAeqT 85 dB(A)", acknowledgement "every 20 hours", "maximum output from player and listening device not greater than 100 dB(A)"). "Phases 1 and 2 of EN 50332 are implemented in IEC 62368-1, clause 10.6." — [ITU situation analysis report](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf)
- EU: EN 50332 "in effect in Europe since January 2013" and its use is described as "mandatory in the countries of the European Union and Switzerland". A warning is required for one-package equipment that can exceed 85 dB(A), or for "any player providing a headphone socket with more than 27 mV output". — [ITU situation analysis report](https://www.itu.int/en/ITU-T/Workshops-and-Seminars/safelistening/Documents/Standards_for_safe_listening_devices_situation_analysis_report.pdf). The background is Commission Decision 2009/490/EC: "In 2009 the European Commission mandated that output levels in personal audio devices be set to a standard of 85 dB, with maximum output of 100 dB." — [WHO safe listening infographic 2019](https://www.who.int/docs/default-source/documents/infographic-safe-listening-2019.pdf) (as quoted in search results)
- IEC 62368-1 clause 10.6 RS classes (figures described as from the 2018 CENELEC draft amendment):
  - RS1: LAeq ≤ 85 dB(A) for a proprietary or detected combination, ≤ 27 mV for an analogue standard connector, and −25 dBFS for a digital interface.
  - RS2: ≤ 100 dB(A), ≤ 150 mV, and −10 dBFS respectively.
  - Between RS1 and RS2 the device must warn the user and get an acknowledgement, repeated at most every 20 h of cumulative listening, and must return to RS1 at switch-off.
  - "Remain in effect only for devices that do not comply with sound dose estimation as stipulated in EN 50332-3." For dose-based devices, RS1 becomes 80 dB(A), 15 mV, or −30 dBFS.
  - Dose-based devices warn at 100 % CSD and at each further 100 %, and drop to RS1 if the warning is not acknowledged. An exposure limiter caps level at 100 dB(A) or 150 mV over the past 180 s.

  — [Spilma guide, "EN 50332: acoustic safety of music players + headphones"](https://www.spilma.com/en/guides/acoustic-safety-en-50332)
- EN 50332-3:2017 covers sound dose measurement and alerts. It reuses the Part 1/2 signal and calibration, and for players sold without headphones it ties electrical and acoustic scales to "80 dB SPL at 15 mV". MEL is a 1-s A-weighted momentary exposure level, and CSD is a rolling 7-day percentage where 100 % = 1.6 Pa²h (80 dB(A) × 40 h; at 95 dB(A), 100 % is used in 75 min). — [Spilma guide](https://www.spilma.com/en/guides/acoustic-safety-en-50332)
- Wireless coverage: the Spilma guide states that the clause has no wireless exemption: "listening devices sold separately shall comply with the requirements of" a dedicated subclause, which includes cordless devices. A phone sold with earbuds, or one that detects connected earbuds, counts as a combination "known by other means such as setting or automatic detection". — [Spilma guide](https://www.spilma.com/en/guides/acoustic-safety-en-50332)
- IEC 62368-1 test reports quote a requirement that a cordless listening device's output be "≤ 100 dB with an input signal of −10 dBFS", measured with sound controls set for maximum output. A catalogue excerpt places this in clause 10.6.6, "Requirements for listening devices (headphones, earphones, etc.)", in EN IEC 62368-1:2024/A11:2024. — [iTeh catalogue, EN IEC 62368-1:2024/A11:2024](https://standards.iteh.ai/catalog/standards/clc/dee4f232-2edb-4ac1-a0f9-79597661df3e/en-iec-62368-1-2024-a11-2024); [example IEC 62368-1 test report (TI)](https://e2e.ti.com/cfs-file/__key/communityserver-discussions-components-files/196/BQ2512X_5F00_60370607-001_5F00_report.pdf) (as summarised in search results; not verified against the full text)
- A11:2024 introduces new RS1/RS2 subclauses (10.6.3.2 / 10.6.3.3). One source gives the new RS1 as ≤ 80 dB for packaged equipment, and older 85/100 dB(A) clauses are marked "to be superseded" in test-report forms. — [Search summary of test reports and iTeh](https://standards.iteh.ai/catalog/standards/clc/dee4f232-2edb-4ac1-a0f9-79597661df3e/en-iec-62368-1-2024-a11-2024)
- Android (AOSP) implements CSD/MEL for IEC 62368-1 3rd ed. §10.6.3.2/10.6.3.3 and EN 50332-3:
  - The defaults are `DEFAULT_MAX_RS2 = 100` dBA and `MIN_RS2 = 80` dBA, and the RS2 upper bound can be set between 80 and 100 dBA.
  - CSD uses a 7-day rolling window, and MEL is reported once per second for values at or above MIN_RS2.
  - It warns at each 100 % CSD and whenever MEL exceeds RS2.
  - CSD is off by default in Android 14, and enabling it "can cause CSD inaccuracies with Bluetooth devices" until Android 14 QPR1.
  - The AOSP page does not document a default dBFS→dBA mapping for unknown Bluetooth headsets.

  — [AOSP "Sound dose"](https://source.android.com/docs/core/audio/sound-dose)
- The EN 50332 test method (HEAD acoustics and Listen Inc. test suites) covers wired and wireless headphones. Listen Inc. updated its sequence "to test Bluetooth and USB headphones" to meet the standard's "additional stipulations for testing digital devices". — [HEAD acoustics EN 50332 data sheet](https://cdn.head-acoustics.com/fileadmin/data/global/Datasheets/Analysis_Software/ACQUA_Standards/ACQUA-Standards-EN-50332-6789-Data-Sheet.pdf); [Listen Inc. EN50332 sequence update](https://www.listeninc.com/en50332-sequence-update/)

### Inferences
- For a digital (Bluetooth) headset, the standards' anchor is: PSN at −10 dBFS gives ≤ 100 dB(A) diffuse-field-equivalent. PSN has a crest factor of about 6.5 dB, so a 0 dBFS PSN (if reachable) would map to about 110 dB(A). A sensible compliant-device model is therefore about 100 dB(A) at −10 dBFS RMS PSN, with real music at maximum volume typically lower because its RMS is well below −10 dBFS. This maps digital level to SPL. Whether the headset's own volume stage adds gain on top is not specified in the sources found.
- Under IEC 62368-1 the warning/acknowledgement/dose duties fall mainly on the source (phone/player). The listening device sold separately has its own output ceiling (the −10 dBFS → ≤100 dB rule). An EU-sold Bluetooth headset compliant with current 62368-1 should therefore not exceed about 100 dB(A) at maximum volume on PSN. This is the strongest basis for a default "max level ≈ 100 dBA" assumption for EU/CE-marked headsets.
- The RS1 levels define where "safe default" sits: 85 dB(A) (classic), or 80 dB(A) / −30 dBFS (dose-based). On a compliant digital headset, about −25 dBFS (classic RS1) ↔ about 85 dB(A), which is consistent with a slope of 1 dB SPL per dBFS from the −10 dBFS ↔ 100 dB(A) anchor.

### Gaps
- I could not read the official IEC 62368-1:2023 (Ed. 4) or EN IEC 62368-1:2024/A11:2024 text. The exact clause numbering (10.6.5 vs 10.6.6), the current RS2 value for packaged equipment, and whether the cordless-listening-device requirement is mandatory versus an option are unverified.
- The sources do not explicitly settle whether the headset or the phone must cap level when both apply absolute volume (AVRCP absolute volume). There is also no Bluetooth-specific test procedure in the sources found (latency, codec gain, or which volume stage to maximise).
- No US equivalent mandatory limit was found. UL/CSA 62368-1 is the national adoption, but whether the US deviation includes clause 10.6 was not verified.

## Q2. Kids' headphone volume-limit norms (85 dB) and how they are measured

### Takeaway
"85 dB" for kids' headphones comes from the EU toy standard EN 71-1: headphone or earphone toys ≤ 85 dB(A), measured in an ear simulator and corrected to an equivalent free-field level. It is also the EN 50332 / 62368 RS1 default. Independent HATS testing (Stone et al., 2019) found that "limiting" on wired kids' headphones is usually just low sensitivity, and the claim depends on the source device. Bluetooth kids' headphones can implement true limiting: one Bluetooth model held about 79–80 dB(A) with 20:1 compression, while another reached about 84–87 dB(A).

### Cited findings
- The EN 71-1 amendment text reads: "The A-weighted emission sound pressure level produced by toys using headphones or earphones shall not exceed 85 dB when measured in an ear simulator and corrected to an equivalent free field sound pressure level." — [iTeh, EN 71-1:2011/FprA2](https://standards.iteh.ai/catalog/standards/cen/a4901630-58ec-41be-9a56-81c024dd40e8/en-71-1-2011-fpra2)
- Headphones presented as toys fall under Toy Safety Directive 2009/48/EC and "the acoustic requirements of EN 71-1". The same guide says EN 71-1 sets "typically 85 dB(A) for toys at ear range, 65 dB(A) for toys to be worn close to the ear". The 65 dB figure could not be confirmed against the standard. — [Spilma guide](https://www.spilma.com/en/guides/acoustic-safety-en-50332)
- Stone, Harrison, Wilbraham & Lough (2019), Trends in Hearing 23:
  - **Method:** six kids' headphones were measured on KEMAR with PSN (HD 483.1 S2, crest factor 6.5 dB, 30-s burst at −10 dB rms, "the EN50332-1 level"), converted to A-weighted diffuse-field-equivalent levels per EN 50332-2. Sources were a phone, tablets, a laptop and a CD player.
  - **Wired results:** limiting on wired models was "soft limiting" (reduced sensitivity). Kidz Gear with its in-line limiter reached about 74–89 dB(A) and about 82–98 without it. Snuggly Rascals reached about 82–98, and JVC Tinyphones about 86–91 on higher-output sources. Laptop and CD player sources were about 8.5–10 dB higher than phones and tablets, and "Android devices resulted in the lowest outputs".
  - **Bluetooth results:** Puro Sound BT2200 measured about 79–80 dB(A) on phone, tablet and laptop, with "hard-limiting active" at a 20:1 compression ratio. LilGadgets Untangled Pro measured about 84–87 dB(A), above 85 but below its packaged "93 dB" claim.

  — [Stone et al. 2019, PMC6928536](https://pmc.ncbi.nlm.nih.gov/articles/PMC6928536/) · [DOI 10.1177/2331216519889232](https://doi.org/10.1177/2331216519889232) (via PubMed)
- NIDCD says independent tests found up to one-third of "volume-limiting" kids' headphones exceeded 85 dBA. — [NIDCD Noisy Planet](https://www.noisyplanet.nidcd.nih.gov/have-you-heard/volume-limiting-headphones-safe-for-your-child) (as summarised in search results)
- WHO-ITU H.870 Mode 2 (children/sensitive users) is 0.51 Pa²h per 7 days, equivalent to 75 dB(A) for 40 h/week. Mode 1 (adults) is 1.6 Pa²h per 7 days, equivalent to 80 dB(A) for 40 h/week. — [ITU H.870 update slides, 2023](https://www.itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P01.pdf)

### Inferences
- For an app's "kids' headphone" profile with no model data, 85 dB(A) (PSN, at maximum volume) is the nominal ceiling. Measured Bluetooth kids' models ranged about 79–87 dB(A), so 85 dB(A) is a reasonable default with a ±3–5 dB uncertainty. For wired kids' models, the source device dominates (up to about 98 dB(A) from laptops).

### Gaps
- The detailed EN 71-1:2014+A1:2018 test procedure (signal and source device for Bluetooth toys) was not retrieved.
- No study of 2024–2026 Bluetooth kids' headphones was found. The Wirecutter/NYT 2016-era tests were not retrieved.

## Q3. Peer-reviewed and academic measurements of Bluetooth/wireless and phone-plus-earphone output at maximum volume, and preferred listening levels

### Takeaway
I found no peer-reviewed study that measures mainstream true-wireless earbuds (AirPods, Galaxy Buds and similar) at maximum volume with standard PSN on a HATS. The literature consists of:
- Wired phone-plus-earbud measurements at maximum volume: about 86–113 dB(A), with older MP3-era players at 91–121 dB(A).
- A 2012 dissertation on Bluetooth voice headsets: mostly above 90 dB(A).
- A 2019 kids' Bluetooth headphone study: about 79–87 dB(A).

Modern phones with EU compliance cluster around ≤ 100 dB(A) on PSN, but measured wired earbud outputs at 100 % volume on a US phone sample were about 86–101 dB(A).

### Cited findings
- **Kim & Han (2018), BMC Public Health 18:481.**
  - **Method:** a wired Sony MDR-E9LP earbud on six smartphones, B&K 4153 artificial ear (2 cc coupler, not HATS/diffuse-field), 20 songs.
  - **Maximum-step means:** Galaxy S6 105.72, Galaxy Note 3 107.04, iPhone 5S 112.44, iPhone 6 113.11, LG G2 109.42, LG G3 107.25 dBA.
  - **Caveats:** there was no Bluetooth testing, and the coupler and uncorrected levels read higher than diffuse-field-equivalent levels.

  — [Kim & Han 2018, PMC5928569](https://pmc.ncbi.nlm.nih.gov/articles/PMC5928569/)
- **Fasanya, Reeves & Francis (2025), J Hear Sci 15(2):41–51.**
  - **Method:** wired earbuds (Panasonic RP-HJE120, Samsung EO-EG920) on BlackBerry KEYone, Pixel 3, iPhone 6 and Galaxy S8 (US models), measured at the US Army Aeromedical Research Laboratory.
  - **Mean output at 100 % volume:** about 86.1–100.7 dBA. Examples: Pixel 3 + Panasonic 86.1/87.9 dBA (right/left), iPhone + Panasonic 97.3/99.3, Galaxy S8 + Samsung 98.8/100.7, BlackBerry + Samsung 92.0/93.8.
  - **At 60 % volume:** about 62.7–77.5 dBA. The same nominal % volume differed by up to about 14 dB between phones.

  — [Fasanya et al. 2025, DOI 10.17430/jhs/197358](https://www.journalofhearingscience.com/pdf-197358-129532?filename=VARIABLE+EARBUD+OUTPUT.pdf)
- **Anderson (2012), Louisiana Tech dissertation.**
  - **Method:** 16 Bluetooth headsets (mono voice headsets) paired with a BlackBerry Curve at maximum volume, measured on KEMAR and a 2 cc coupler, using speech at 50/70/75 dB SPL and a 90 dB SPL swept tone.
  - **Results:** "most Bluetooth devices measured on KEMAR produced peak and average SPL values greater than 90 dBA SPL". On the coupler, means were ≥ 90 dB SPL and mean peaks exceeded 100 dB SPL.

  — [Anderson 2012](https://digitalcommons.latech.edu/dissertations/345/)
- **Stone et al. (2019).** Two Bluetooth kids' headphones on KEMAR with PSN gave about 79–80 and about 84–87 dB(A). — [PMC6928536](https://pmc.ncbi.nlm.nih.gov/articles/PMC6928536/)
- **Korean MP3-player study (J Audiol Otol, 2018).** Earbuds were about 10–12 dBA louder than over-the-ear models, and maximum settings gave 104.3–117.9 dBA. — [EJAO 2018](https://www.ejao.org/journal/view.php?number=648)
- **Older MP3-era data.** Free-field-equivalent levels at maximum volume ranged from 91 to 121 dBA depending on headphone style. — [ResearchGate summary, "Effects of Listening Environment and Earphone Style on Preferred Listening Levels…"](https://www.researchgate.net/publication/6345380_The_Effects_of_Listening_Environment_and_Earphone_Style_on_Preferred_Listening_Levels_of_Normal_Hearing_Adults_Using_an_MP3_Player)
- **Pakistani study (PJOHNS).** With wired earphones, the earbud type delivered the most, at 112 dBA. — [PJOHNS](https://pjohns.pso-hns.org/index.php/pjohns/article/download/371/289/1657)
- **Mlynski (2022), IJERPH 19:2579.** Six headphone types (including in-ear) were measured on a HATS from smartphones and laptops. In the "worst-case scenario, i.e., rock music, the listening time was limited to 2 h and 18 min". The author notes that "wireless headphones can improve the situation" with respect to laptop audio-chain frequency response. — [DOI 10.3390/ijerph19052579](https://doi.org/10.3390/ijerph19052579) (via PubMed)
- **Preferred listening levels with wireless earbuds: Seol et al. (2022), Healthcare 10:1449.** Wireless and wired canal earphones were tested with noise-cancelling on and off, using real-ear measurements and KEMAR (n = 30 in the abstract). Preferred listening levels were significantly lower with ANC on for both wireless and wired canal types. A search snippet reported "11 [of 50] reported a preferred volume of 91 dBA or greater". This conflicts with n = 30 in the PubMed abstract, so treat it as unverified. — [Seol et al. 2022, PMC9408706](https://pmc.ncbi.nlm.nih.gov/articles/PMC9408706/) · [DOI 10.3390/healthcare10081449](https://doi.org/10.3390/healthcare10081449)
- **Real-world wireless use.** In Apple's Hearing Study (March 2021 update), "one in 10" participants had average weekly headphone exposure above the WHO recommended limit. — [Apple Newsroom, 2021](https://www.apple.com/newsroom/2021/03/apple-hearing-study-shares-new-insights-on-hearing-health/)
- **Context.** Studies of maximum output "report the upper limit of possible exposure, which can easily exceed 100 or even 120 dBA", but give no information on actual exposure. — [EJAO/related review as summarised in search results](https://www.ejao.org/upload/pdf/jao-2017-00339.pdf)

### Inferences
- US-market phones with wired earbuds at 100 % volume: about 86–101 dB(A) (2025 data). Older iPhones on a coupler: up to about 113 dB(A). EU-compliant combinations: ≤ 100 dB(A) on PSN by design.
- For Bluetooth earbuds the headset's DAC and amplifier set the ceiling, not the phone's jack. The only HATS + PSN data on Bluetooth consumer headphones (Stone 2019) is for kids' models (79–87 dB(A)). Adult true-wireless maximums are, in my inference, likely about 95–105 dB(A) on PSN, given EU limits and the general earbud range. This rests on the standards, not on direct peer-reviewed measurement.
- Music RMS is typically below PSN at −10 dBFS, so LAeq on real music at maximum volume will usually sit several dB below the PSN figure. Studies that use songs (Kim & Han) versus PSN (Stone) are not directly comparable.

### Gaps
- I found no peer-reviewed HATS/PSN measurement of AirPods, AirPods Pro, Galaxy Buds, Sony WF-series or other mainstream TWS earbuds at maximum volume. Rtings and other consumer-review data were outside this scope and may be covered by other researchers.
- No direct peer-reviewed wired-versus-Bluetooth comparison of maximum output was found.
- Seol 2022 preferred-listening-level numbers were not verified from the full text.

## Q4. WHO-ITU H.870 (and H.871/H.872): reference levels and calibration for wireless headsets

### Takeaway
H.870 V2 (03/2022) extends scope to wireless headsets. It defines dose in Pa²h on A-weighted, diffuse-field-corrected pressure: Mode 1 (adults) 1.6 Pa²h/week ≈ 80 dB(A) × 40 h, and Mode 2 (children) 0.51 Pa²h/week ≈ 75 dB(A) × 40 h. It acknowledges that unknown headsets make dose estimates very uncertain: a 3 dB error equals a 100 % dose error, so total uncertainty can be "hundreds of percent". It allows electrical-domain estimation with a 32 Ω load when the headset is unknown. H.872 (10/2024) applies the same framework to video gaming and esports.

### Cited findings
- H.870 V2 scope: "Version 2 has expanded its scope to include wireless headsets". It excludes two-way communication devices, hearing aids/ALDs, PSAPs and professional audio. — [ITU H.870 update slides (SG16 workshop, 9 June 2023)](https://www.itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P01.pdf)
- Dose is "the squared A-weighted sound pressure … integrated over the exposure time", in Pa²h, "in line with … IEC 62368-1:2018 and EN 50332-3:2017". Mode 1 is 1.6 Pa²h per 7 days (general public), and Mode 2 is 0.51 Pa²h per 7 days (children/sensitive users). — [ITU H.870 update slides, 2023](https://www.itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P01.pdf)
- Mode 1 corresponds to 80 dB for 40 h/week, and Mode 2 to 75 dB for 40 h/week. — [WHO-ITU Safe listening standard summary](https://itu.int/en/ITU-D/Digital-Inclusion/Documents/Safe_listening_standard.pdf) (as summarised in search results)
- 2018 H.870 text: testing "may be performed in the acoustic domain (when a certain headset is used) or in the electrical domain using a 32 Ω resistive load (when the headset characteristics are unknown)". — [H.870 (08/2018) PDF via EFHOH](https://www.efhoh.org/wp-content/uploads/2021/04/ITU-Standard-Safe-Listening-Devices-T-REC-H.870-201808-IPDF-E.pdf)
- Uncertainty (H.870 clause 7.2, as reproduced in H.872): "some of these uncertainties are typically several dB, and an error of 3 dB constitutes a 100% dose error, uncertainties of dose estimation can be expected to be hundreds of percent". Sources listed include production tolerances within one model and unknown headphone types. — [ITU-T H.872 (10/2024)](https://www.itu.int/epublications/zh/publication/itu-t-h-872-2024-10-safe-listening-for-video-gameplay-and-esports/en)
- H.870 lists "sensitivity range and frequency response of headphones", "profiles for different categories of PAS" and "uncertainties in dose estimation" as topics for future study. A conformance specification (HSTP.Conf-H870) was drafted. — [ITU H.870 update slides, 2023](https://www.itu.int/en/ITU-T/studygroups/2022-2024/16/Documents/ws/20230609-P01.pdf)
- H.870 V2: [ITU-T H.870 (V2) (03/2022)](https://www.itu.int/epublications/ru/publication/itu-t-h-870-v2-2022-03-guidelines-for-safe-listening-devices-systems/en). H.872 (2024) covers gaming and esports. WHO/ITU announcement: [WHO news, 28 Feb 2025](https://www.who.int/news/item/28-02-2025-new-who-and-itu-standard-aims-to-prevent-hearing-loss-among-gamers)
- WHO advice for users: keep volume at "no more than 60% of maximum", and "stay below 80 dB average" if using an app to monitor. — [WHO Q&A: Safe listening](https://who.int/news-room/questions-and-answers/item/deafness-and-hearing-loss-safe-listening)

### Inferences
- An estimator using an unknown headset should report dose with explicit uncertainty. A ±3–6 dB uncertainty in the assumed maximum level means the dose estimate could be anywhere from half to four times the true value (factor 2–4). This argues for a conservative (higher) default maximum level, or for showing a range.
- The 32 Ω electrical fallback in H.870 applies to analogue outputs. For Bluetooth, the analogous fallback is the digital-domain anchor from IEC 62368-1 (−10 dBFS PSN ↔ 100 dB(A)).

### Gaps
- The H.870 V2 (2022) text on calibration for wireless headsets (e.g. whether headsets should report sensitivity to the source) was not accessible. H.871 (WHO-ITU safe listening for venues, 2022) is not about headsets and was not examined in detail.

## Q5. Typical maximum output ranges summarised by health agencies (WHO, NIOSH, SCENIHR, CDC, ASHA)

### Takeaway
Agency-level summaries cite maximum outputs of personal listening devices at about 105–110 dB (secondhand CDC attribution) and the EU 85 dB default / 100 dB maximum rule. No primary NIOSH or ASHA figure was retrieved in this session.

### Cited findings
- "Personal listening devices are tuned to a maximum volume of around 105 to 110 dB", attributed to CDC data in a Harvard Health blog (2020). — [Harvard Health, "Healthy headphone use"](https://health.harvard.edu/blog/healthy-headphone-use-how-loud-and-how-long-2020072220565)
- WHO 2019 infographic: the EU (2009) mandated an 85 dB default and a 100 dB maximum for personal audio devices. — [WHO infographic 2019](https://www.who.int/docs/default-source/documents/infographic-safe-listening-2019.pdf)
- User-selectable volume limits on personal listening systems are said to typically range from 75 to 105 dB SPL (secondary source). — [Wikipedia, Safe listening](https://en.wikipedia.org/wiki/Safe_listening)
- An independent test reported up to 119 dBA at the maximum volume slider for one audio file. — [UIUC Augmented Listening blog](https://publish.illinois.edu/augmentedlistening/?p=277) (as summarised in search results)

### Inferences
- Combining these: agency-cited maximums are about 100 dB(A) (EU-compliant) to about 105–110 dB (general/US). Wired measurements reach up to about 113–121 dBA on older or US devices. For a no-data Bluetooth default, 100 dB(A) is defensible for EU/compliant devices, with about 105 dB(A) as a conservative upper assumption. Kids' models should use 85 dB(A).

### Gaps
- I did not retrieve the SCENIHR (2008) opinion on personal music players. It is often cited for maximum outputs of 80–115 dB(A) and the "5–10 % of users at risk" estimate, but neither figure was verified here. CDC, NIOSH and ASHA primary pages giving numeric maximum output values were also not retrieved.
