# Source notes: impulse response sets

[← Back to the research index](../README.md)

The reading notes behind [Impulse responses](../impulse-responses.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer.

## SADIE II

*Read 2026-12-18.*

License: Zenodo Rights section says "License: Apache License 2.0" (http://www.apache.org/licenses/LICENSE-2.0). York page (https://www.york.ac.uk/sadie-project/database.html) says "Copyright 2018, University of York. Licensed under the Apache License, Version 2.0", and "The original dataset must be referenced whenever used in original or modified form. If used for academic work, please cite the following Open Access journal paper DOI: 10.3390/app8112029". Zenodo also has LICENSE.txt (11.6 kB), which I did not open.

Suggested attribution: "SADIE II Database, University of York (Cal Armstrong, Lewis Thresh, Gavin Kearney), Apache-2.0", with DOI 10.3390/app8112029 and 10.5281/zenodo.12092466.

Files on the record (name, size):
- D1.zip, 116.7 MB (KU100 subject, includes wav and SOFA per York page)
- D1_BRIR_SOFA.zip, 8.1 MB
- D1_HRIR_SOFA.zip, 38.2 MB
- D2.zip, 125.2 MB (KEMAR subject)
- D2_BRIR_SOFA.zip, 8.4 MB
- D2_HRIR_SOFA.zip, 38.0 MB
- Database-Master_V2-2.zip, 1.3 GB
- H3 to H20: each has a subject zip (about 53-72 MB), an H*_BRIR_SOFA.zip (7.5-8.0 MB) and an H*_HRIR_SOFA.zip (about 9-12.6 MB). These are human subjects, not dummy heads.
- LICENSE.txt (11.6 kB), SADIE II V2-2 README.pdf (38.1 kB)

Direct URLs follow the pattern https://zenodo.org/records/12092466/files/<name>?download=1, e.g. https://zenodo.org/records/12092466/files/D1_BRIR_SOFA.zip?download=1 and https://zenodo.org/records/12092466/files/D2_BRIR_SOFA.zip?download=1.

BRIRs: measured with Genelec 8030/40s at 1.5 m, 50-point Lebedev grid. D1 = KU100, D2 = KEMAR. The BRIR zips are listed as SOFA only. The York page says subject zips include .wav, and lists 44.1 kHz 16-bit, 48 kHz 24-bit and 96 kHz 24-bit WAV. I did not open D1.zip or D2.zip to confirm which WAV rates or BRIR WAVs they contain.

File layout (azimuth/elevation to filename): NOT obtained. York page: azimuth anticlockwise, 0 degrees straight ahead, elevation positive above and negative below, labelled to one decimal place. No filename pattern and no example for azimuth 30 or 330 at elevation 0. The README PDF came back as binary and was saved to a local file.

Note: York's per-subject "Download Subject" links point to the older v2-1 record (10886409). v2-2 (12092466) is the current one.

OpenAIR: not checked. Both https://www.openair.hosted.york.ac.uk/?p=571 and https://www.openair.hosted.york.ac.uk/?p=764 failed with "certificate has expired" (permanent; retrying would fail the same way). No license lines, attribution lines or file names for the concert hall, Bruce Monument or small-room entries.

Pages read: https://zenodo.org/records/12092466 ; https://www.york.ac.uk/sadie-project/database.html ; https://zenodo.org/records/12092466/files/SADIE%20II%20V2-2%20README.pdf?download=1 (binary, not readable as text).

Outside the fetched sources: Apache-2.0 is generally considered compatible with GPLv3 but not GPLv2 (general knowledge, not verified here).

## Ten other sets, and their licences

*Read 2026-12-18.*

1. MIT McDermott IR survey
- License: the HF page says "These files are licensed under an MIT Creative Commons license, [CC-BY 4.0]". The lab page shows no license. Treat as CC BY 4.0 per HF.
- Redistribution/modification: allowed with attribution (CC BY 4.0). HF repack asks for a citation.
- Spaces: 271 IRs from 301 everyday locations. HF location classes (68 total, partial): Auditorium, Bar, Bedroom, Car, Classroom, Office, Gym, Kitchen, Stairwell, Atrium, Campground, DramaRoom, Pizzeria, Supermarket, Train, TrainStation, SubwayStation, Outside/streets. No church or club seen.
- Format: mono. Sample rate not stated.
- Smallest useful: the whole HF dataset is 15.9 MB (parquet). Lab zip: https://mcdermottlab.mit.edu/Reverb/IRMAudio/Audio.zip (size not shown).
- Read: https://mcdermottlab.mit.edu/Reverb/IR_Survey.html and https://huggingface.co/datasets/benjamin-paine/mit-impulse-response-survey

2. Aachen AIR database (IKS)
- License: page says only "For license information see the included MIT license file." The text is not on the page, so I cannot quote it. Confirm from the zip.
- Redistribution/modification: unverified until the MIT file is read.
- Spaces: meeting room, lecture room, stairway, corridor, and Aula Carolina (former church, about 570 m², strong reverb). Dummy-head BRIRs, including azimuth-varied sets, plus mobile-phone RIRs.
- Format: binaural BRIRs (dummy head). Double-precision MAT-files, with WAV versions. Sample rate not stated.
- Smallest useful: only one download, v1.4 zip: https://www.iks.rwth-aachen.de/fileadmin/user_upload/downloads/forschung/tools-downloads/air_database_release_1_4.zip (size not shown).

3. TU Berlin Calypso 5.0 BRIRs (Zenodo 160761)
- License: "Creative Commons Attribution 4.0 International" (CC-BY-4.0).
- Redistribution/modification: allowed with attribution.
- Spaces: Calypso listening room, Telefunken building, TU Berlin. 83 m³, RT60 0.17 s at 1 kHz. Nine listening positions, 5.0 surround.
- Format: SOFA binaural BRIRs. Head rotation ±90° in 1° steps. Sample rate not stated.
- Smallest IR file: 3_KEMAR_Calypso_Surround_X+0.0m_Y+0.5m.sofa, 254.7 MB: https://zenodo.org/records/160761/files/3_KEMAR_Calypso_Surround_X+0.0m_Y+0.5m.sofa?download=1. (doc.zip, 25.0 MB, is documentation, not IRs.)

4. IoSR listening room BRIRs
- License: "The IoSR listening room multichannel BRIR dataset is licensed under a Creative Commons Attribution 4.0 International Licence." (CC-BY-4.0, per README and LICENCE.txt.)
- Redistribution/modification: allowed with attribution.
- Spaces: one room, the IoSR listening room.
- Format: SOFA plus per-angle MATLAB .mat. Binaural, head angles 0–360° in 2.5° steps, 24 loudspeakers in 22.2 positions. Sample rate not stated.
- Smallest useful: IoSR_ListeningRoom_BRIRs.sofa, 1.42 GB (Git LFS). Too large for a phone app: https://github.com/IoSR-Surrey/IoSR_ListeningRoom_BRIRs/raw/refs/heads/master/IoSR_ListeningRoom_BRIRs.sofa

5. BBC R&D BRIRs
- License: repo LICENSE is "Creative Commons Attribution Share Alike 4.0 International" (CC BY-SA 4.0). Share-alike term: check against GPLv3 bundling.
- Redistribution/modification: allowed with attribution; derivatives under CC BY-SA 4.0.
- Spaces: BBC R&D listening room, Salford (ITU-R BS.1116 compliant). 32 loudspeaker positions covering BS.2051 arrays.
- Format: SOFA binaural (KU100, 180 orientations, 48 kHz, 2^14 samples). Static 2-channel WAV per loudspeaker at front orientation, and 720-channel dynamic WAVs.
- Smallest useful: SOFA files are not in the repo (sofa/ holds only get_sofa_files.sh). They are hosted at http://data.bbcarp.org.uk/bbcrd-brirs/, which I did not read, so sizes are unknown. Static WAV location and sizes were not shown.
- Read: https://github.com/bbc/bbcrd-brirs and https://github.com/bbc/bbcrd-brirs/tree/master/sofa

6. Huddersfield 360° BRIR concert hall (Zenodo 2641166)
- License: "Creative Commons Attribution 4.0 International" (CC-BY-4.0).
- Redistribution/modification: allowed with attribution.
- Spaces: one reverberant concert hall, 13 stage receiver positions (C, L, LW, etc., by distance).
- Format: binaural (KU100 SOFA/MAT, 3.6° resolution) and FOA (A- and B-format, Sennheiser Ambeo). Sample rate not stated.
- Files: only one zip, 360-BRIR-FOAIR-database.zip, 6.6 GB. Zenodo does not list the inner files, so no individual sizes.
- URL: https://zenodo.org/records/2641166/files/360-BRIR-FOAIR-database.zip?download=1

7. ChurchIR (Zenodo 14901751)
- License: "Creative Commons Attribution 4.0 International" (CC-BY-4.0).
- Redistribution/modification: allowed with attribution.
- Spaces: Church of Saints Marcellino and Pietro, Cremona, Italy (concert venue). Stall area, 3 source positions.
- Format: 30 IRs, omnidirectional and 4th-order spherical mic (ambisonic). Channel count and sample rate not stated.
- Smallest useful: ChurchIR.zip, 796.9 MB: https://zenodo.org/records/14901751/files/ChurchIR.zip?download=1

8. Aachen Cathedral St Nicholas chapel (Zenodo 20428705)
- License: CC-BY-4.0 for measurement and result data ("released under CC-BY 4.0"). Code is MIT but not in this deposit. 3D geometry not included.
- Redistribution/modification: allowed with attribution.
- Spaces: St Nicholas Chapel (Nikolauskapelle), late-Gothic two-storey chapel in Aachen Cathedral. About 3050 m³, mid-frequency RT about 4.6 s. Source positions: main room, side aisle, gallery.
- Format: 46 four-channel B-format (FuMa) IRs at 48 kHz, ISO 3382-1 sweep method.
- Smallest useful: impulse_responses.zip, 271.5 MB: https://zenodo.org/records/20428705/files/impulse_responses.zip?download=1. The page says a newer version exists, so check which one you want.

9. Voxengo free impulses
- License: no license name. Custom terms. Clause 2: "Permission is granted to anyone to use these impulse files royalty-free for any purpose, including commercial usage." Clause 3: "You may not sell these impulse files or earn any direct or indirect profit from their distribution." Clause 4 allows copying only if the notice and conditions appear on all copies, copies are "complete and unaltered", there is "no charge", and the recipient acknowledges Aleksey Vaneev's ownership.
- Redistribution: allowed only under clause 4 conditions, which are not standard open-source terms. Check against GPLv3 bundling.
- Modification: not explicitly permitted. "Unaltered" copies suggests trimming or converting may not be allowed.
- Spaces (IM Reverbs Pack): Musikvereinsaal, Scala Milan Opera Hall, St Nicolaes Church, Masonic Lodge, Parking Garage, Small Prehistoric Cave, French 18th Century Salon, Five Columns, Large Wide Echo Hall, Derlon Sanctuary, Chateau de Logne (Outside), and others.
- Format: 44.1 kHz, 16-bit WAV, in one zip.
- Smallest useful: IMreverbs.zip, 6.9 MB: https://www.voxengo.com/files/impulses/IMreverbs.zip
- Read: https://www.voxengo.com/impulses/

10. University of Rochester RIR dataset (figshare 26801089)
- Failed: HTTP 403 Forbidden. Nothing read. Retrying would fail the same way.

11. moisestohias/IR-datasets (list)
- The list has no license column or license text. I could not confirm any entry as CC BY, CC0, MIT or Apache from this page.
- Entries covering halls, churches or unusual spaces (license not given; check each source):
  - Aachen AIR: 5 environments including a church (see item 2).
  - OpenAIR: ambisonic B-format, over 46 environments: https://www.openairlib.net/
  - C4DM RIR database: 468 mono/ambisonic RIRs, 3 large environments: http://isophonics.net/content/room-impulse-response-data-set
  - RWCP Sound Scene Database: 143 multichannel RIRs, 14 rooms: http://research.nii.ac.jp/src/en/RWCP-SSD.html
  - ACE Challenge: 7 rooms: http://www.ee.ic.ac.uk/naylor/ACEweb/index.html
  - BUT Reverb: 8 rooms: https://speech.fit.vutbr.cz/software/but-speech-fit-reverb-database
- Read: https://github.com/moisestohias/IR-datasets

Bundling summary:
- Cleanest with attribution (CC-BY-4.0): Calypso (smallest IR 254.7 MB), Huddersfield (6.6 GB zip only), ChurchIR (796.9 MB), Aachen Cathedral (271.5 MB), MIT (15.9 MB total, CC-BY-4.0 per HF).
- Needs review: BBC (CC BY-SA), Voxengo (custom terms, modification unclear), Aachen AIR (license not verifiable from the page).

## Authors of ChurchIR and the Aachen chapel set

*Read 2026-12-18.*

- **Creators/authors:** Giampiccolo, Riccardo (ORCID 0000-0001-6144-8288); Parrinelli, Sofia; Antonacci, Fabio (ORCID 0000-0003-4545-0315)
- **Affiliation:** Politecnico di Milano (all three names are linked to affiliation 1)
- **Title:** "ChurchIR: A Dataset of Multichannel Church Impulse Responses for Spatial Audio Applications"
- **License line:** "Creative Commons Attribution 4.0 International"
- **Recommended citation text:** Not shown. The Citation section on the page is empty.
- **DOI:** 10.5281/zenodo.14901751
- **Recording location and labelling:** The description says the IRs were "acquired in the church of Saints Marcellino and Pietro in Cremona, Italy." The IRs were measured "in the stall area for three distinct source positions," using "an omnidirectional microphone and a 4th-order spherical microphone." The page does not contain SL/SC/SR, ML/MC/MR, or OMNI/EIG labels, so I cannot confirm them from this record. Its only file is ChurchIR.zip (796.9 MB), which I did not open.

**Record 2: https://zenodo.org/records/20428705**

- **Creators:** Zerwas, Martin (Project leader; ORCID 0009-0006-2189-3137); Kayku, Selin (Data collector; ORCID 0009-0002-3425-4706)
- **Affiliation:** FH Aachen
- **Title:** "Room acoustic measurement and decay analysis data of the St. Nicholas Chapel, Aachen Cathedral"
- **License line:** "Creative Commons Attribution 4.0 International"
- **DOI:** 10.5281/zenodo.20428705

The page says a newer version of this record exists, at https://zenodo.org/records/20428705/latest. I did not fetch it.
