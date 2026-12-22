# Impulse responses

[← Back to the research index](README.md)

Recordings of rooms for Studio, and which can be shipped. The longer notes are in [impulse response sets](source-notes/impulse-responses.md).

## Used in the app

| Set | Licence | Credit |
|---|---|---|
| SADIE II, two dummy heads with studio speakers | Apache 2.0 | University of York: Cal Armstrong, Lewis Thresh, Gavin Kearney. [10.5281/zenodo.12092466](https://doi.org/10.5281/zenodo.12092466). The paper is [10.3390/app8112029](https://doi.org/10.3390/app8112029) |
| MIT survey, everyday places | CC BY 4.0, according to its [Hugging Face copy](https://huggingface.co/datasets/benjamin-paine/mit-impulse-response-survey). The lab's page names none | [Traer and McDermott 2016](https://mcdermottlab.mit.edu/Reverb/IR_Survey.html) |
| ChurchIR, a church in Cremona | CC BY 4.0 | Giampiccolo, Parrinelli and Antonacci. [10.5281/zenodo.14901751](https://doi.org/10.5281/zenodo.14901751) |
| St Nicholas Chapel, Aachen Cathedral | CC BY 4.0 | Zerwas and Kayku. [10.5281/zenodo.20428705](https://doi.org/10.5281/zenodo.20428705) |

## Looked at and not used

| Set | Why not |
|---|---|
| [Calypso](https://zenodo.org/records/160761), TU Berlin | Its page says CC BY 4.0, but the file itself says CC BY-NC-SA 3.0 |
| [Huddersfield concert hall](https://zenodo.org/records/2641166) | CC BY 4.0, but one 6.6 GB file. Worth another look for a real concert hall |
| [IoSR listening room](https://github.com/IoSR-Surrey/IoSR_ListeningRoom_BRIRs) | CC BY 4.0, but 1.42 GB for one room |
| [BBC listening room](https://github.com/bbc/bbcrd-brirs) | CC BY-SA 4.0. Possible, once share-alike is checked against the app's licence |
| [Voxengo](https://www.voxengo.com/impulses/) | Free to use, but only "complete and unaltered" copies may be shared |
| [Aachen AIR](https://www.iks.rwth-aachen.de/fileadmin/user_upload/downloads/forschung/tools-downloads/air_database_release_1_4.zip) | Said to be MIT. The licence is inside the download, which wasn't opened |
| OpenAIR | Mostly CC BY, entry by entry. Its site refused to load |
| [ASH](https://zenodo.org/records/2638644) | Non-commercial |
| EchoThief | Its terms for sharing weren't found |

## Keeping the level steady

Checked with K-weighted loudness:

- Blending a room with the plain sound made it quieter: about 2 dB at 25%, 3.5 at 50% and 3 at 75%. The two mostly don't line up, so they don't add fully. The blend is now lifted to match.
- Afterwards, recorded rooms stay within 0.4 dB, and designed ones within about 0.7 (1.2 for the vocal booth).
- Levelling a room as though every frequency mattered equally left centred sound up to 2.7 dB quiet, as rooms dull the treble. It's levelled over pink noise from 50 Hz to 16 kHz.

## Running it

- The convolver splits a room into a 64-sample start and 512-sample blocks on a second thread. That took the delay from 21.3 to 1.3 ms.
- A four-second church takes about 41 to 49% of one core on a Galaxy A54, with no gaps in the sound (measured).
- A room fed a song from full volume at once answers with a click, at about −46 to −56 dBFS. Its input is now eased in.
- HeSuVi's 14-channel files use channels 0, 1, 8 and 7 for left to left, left to right, right to left and right to right.
- Crossfeed follows bs2b's levels at 700 Hz: 4.5 dB at its strongest, then 6 and 9.5. Eigentone's first version reached only 10.7 dB, too weak to notice.
