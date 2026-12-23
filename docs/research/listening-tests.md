# Listening tests

[← Back to the research index](README.md)

What Refine my sound and Find my sound rest on. The longer notes are in [Refine and Find my sound](source-notes/listening-tests.md).

## What people prefer

| Finding | Source | How sure |
|---|---|---|
| 64% like Harman's target, 15% want 4 to 6 dB more bass, 21% want 2 dB less | [Olive, Acoustics Today 2022](https://acousticstoday.org/issues/2022AT/Spring2022/files/basic-html/page63.html) | Read |
| People over 55 tend to like less bass and brighter sound | The same work | Second-hand |
| Bass and treble are where tastes differ most | Several summaries | Second-hand. The page read gives figures for bass only |
| The choice of music has a large effect on the answers | [Olive's blog](https://seanolive.blogspot.nl/2010/03/) | Second-hand |
| Preferred bass in headphones averaged 6.46, 5.80 and 7.07 dB on three songs, and treble −1.48, −1.22 and −1.53 dB. That's a spread (standard deviation) of about 0.6 dB in bass and under 0.2 dB in treble. 249 people. As an average over them, it hides how much one person moves | [Olive 2022, figure 2](https://acousticstoday.org/wp-content/uploads/2022/03/The-Perception-and-Measurement-of-Headphone-Sound-Quality-What-Do-Listeners-Prefer-Sean-E.-Olive.pdf), from [Olive and Welti 2015](https://aes2.org/publications/elibrary-page/?id=17940) | Read |
| The song made no significant difference to preferred bass and treble, among 11 people | [Olive and others 2013](https://aes2.org/publications/elibrary-page/?id=17042), quoted by [SoundStage](https://soundstageaccess.com/index.php/feature-articles/1046-bass-how-much-is-enough) | Second-hand |
| Which song played made no significant difference to a rating of two curves (p = 0.19), among 22 people | [Ravizza and others 2025](https://arxiv.org/html/2512.08313v1) | Read |
| About 3 dB either way in bass and treble suits most people, and nobody much moved 3 kHz (0.1 dB on average) | [Olive 2025](https://aes2.org/publications/elibrary-page/?id=22928) | Second-hand |

## How many answers a test needs

- 10 to 20 answers are enough for **up to four** settings ([Nielsen's thesis](https://backend.orbit.dtu.dk/ws/portalfiles/portal/108304925/phd325_Nielsen_JB.pdf), read; people with hearing loss). Refine used to fit ten octaves from 12 to 24.
- Answers to the same pair often change ([Vyas and others](https://doi.org/10.1016/j.smhl.2021.100231), read).
- People notice a change in one octave from about 2.8 dB, and 4.5 dB in the lowest band ([Caswell-Midwinter and Whitmer 2019](https://doi.org/10.1177/2331216518820220), read; people with hearing loss, and speech noise rather than music). Pairs 3 to 7 dB apart are sensible.
- Related methods: [Bayesian pairwise fitting](https://arxiv.org/abs/2103.13192), [fitting by band](https://arxiv.org/abs/2406.09634), and [2DEQ](https://interactiveaudiolab.github.io/assets/papers/sabin-pardo-acmcc09.pdf), which squeezes an EQ into two sliders.

## Matching loudness

The louder of two usually sounds better, so pairs have to be equally loud. No study was found that puts a figure on it for half a decibel.

Eigentone first matched with A-weighting, which counts deep bass far too little. It now uses K-weighting, from [ITU-R BS.1770](https://www.itu.int/rec/R-REC-BS.1770):

| | 31 Hz | 63 Hz | 125 Hz | 1 kHz | 4 kHz |
|---|---|---|---|---|---|
| A-weighting | −39.9 | −26.2 | −16.2 | 0 | +1.0 |
| K-weighting | −8.0 | −2.7 | −0.7 | +0.7 | +4.0 |

The old pairs were 0.81 dB apart on average, and 1.53 at worst, judged by K-weighting. A listener who always picked the louder side was given heavy bass and a scooped middle. K-weighting is itself [less exact in the lowest octaves](https://eprints.hud.ac.uk/33794/1/AES%20143_AlternativeFilters_FentonLee4_Final.pdf) (second-hand).

### Pink noise isn't like music

The match used to weigh the two versions as if pink noise were playing. Music has far less treble. The average of a large set of commercial recordings falls [about 5 dB per octave from 100 Hz to 4 kHz, and faster above](https://joshreiss.github.io/documents/2013/Pestana%20Ma%20Reiss%20-%20AES135.pdf) (read), where pink noise falls 3. Read off its chart, music compared with pink noise, level at 1 kHz:

| 31 Hz | 63 | 125 | 250 | 500 | 1 kHz | 2 | 4 | 8 | 16 |
|---|---|---|---|---|---|---|---|---|---|
| −20.7 | +1.4 | +5.8 | +4.4 | +2.1 | 0 | −2.9 | −5.9 | −10.9 | −25.9 |

So a treble boost was turned down too far and a bass boost not far enough (simulated):

| Loudness added by | Pink noise | Average music |
|---|---|---|
| +4 dB of bass | 0.55 dB | 1.40 dB |
| +4 dB of treble | 1.89 dB | 0.32 dB |

Refine's pairs, matched for pink noise, were 1.13 dB apart on average music, 2.2 dB in the worst tenth and 3.3 dB at most. Matched for average music, they're within 0.5 dB on that and on two made-up variations, one brighter and one duller. The recordings are from 1950 to 2010, and newer music has more deep bass.

## How the tests do on simulated listeners

> [!IMPORTANT]
> These are programs answering by the same rules the test assumes, not people. Real results will be worse. Nobody has tested Refine on a group of real listeners.

Refine, as the average distance from what the listener wanted. Doing nothing is 1.87 dB.

| Listener | Distance | Answers |
|---|---|---|
| Typical | 0.52 dB | 22 |
| Hears little difference | 0.78 dB | 19 |
| Hears very well | 0.43 dB | 24 |
| A quarter of answers random | 0.76 dB | 22 |
| Always guesses | 2.15 to 2.45 dB | 16 to 22 |

- Before the change to a few shapes in place of ten octaves, a realistic taste got 0.80 to 1.01 dB, where doing nothing was 1.11.
- A guesser still ends up with a curve of 1.1 to 1.6 dB. The last blind comparison is the guard, and a guesser passes it 40 to 50% of the time.
- Longer sessions and other step sizes gained almost nothing.
- Both versions play equally loud, so answers say nothing about overall level, yet results drifted up or down as a whole: by more than 1 dB in 27 of 120 sessions, 2.6 dB at most, and about 4 dB in one real session. The drift is now taken off the result. Leaving level out of the model as well asked slightly fewer questions, but was no more accurate.

Find my sound went from 1.45 to 1.20 dB when answers could land between 0 and 4 dB.

### Listeners unlike the model (23 December 2026)

The listeners above answer by the model's own rules. These don't: they're less sharp (0.6), hear 31 Hz and 16 kHz poorly, answer one in ten at random, lean towards the side heard last, and shift a little from answer to answer. Error leaves out overall level and counts what they hear best the most, so it can't be compared with the table above. Doing nothing is 1.10 dB. Differences under about 0.05 are noise.

| Loudness match | A listener swayed by loudness | False treble change |
|---|---|---|
| Pink noise, as before | 0.76 dB | −1.0 dB |
| Average music, as now | 0.59 dB | 0.0 dB |

How far loudness sways them is assumed: 1 dB louder counts as 0.5 on the model's scale.

**Songs.** How much a mix of songs helps depends on how far taste moves between them. Only the first row has a measurement behind it, and that's an average over people. No study was found that gives it for one person.

| Bass and treble taste moves by | One song throughout | A new song every 3 answers |
|---|---|---|
| 0.64 and 0.17 dB, as measured | 0.62 dB | 0.58 dB |
| 1.3 and 0.35 dB, twice that | 0.69 dB | 0.62 dB |
| 2 and 2 dB, a guess | 0.95 dB | 0.71 dB |

So a playlist helps a little, and more for someone whose taste moves more. Telling the model that taste moves between songs (the "wandering ideal point" of [paired comparison research](https://arxiv.org/pdf/1210.1016)) gained 0.04 dB at most.

**The last blind comparison** turns away good results. For a listener changing songs, with taste moving by 1 dB, 82% of results were better than the starting sound, but 46% were kept:

| Last step | Kept | Error after it | Made worse | A guesser made worse |
|---|---|---|---|---|
| One comparison, as before | 46% | 0.81 dB | 7% | 24% |
| Two must agree | 22% | 0.91 dB | 2% | 8% |
| Best of three, as now | 56% | 0.75 dB | 8% | 23% |
| One, and "not sure" keeps the new sound | 72% | 0.72 dB | 12% | 43% |

**Getting used to a sound.** Two effects pull against each other in the last comparison: the questions stay near the refined sound for minutes, and the original has been heard for weeks. Hearing aid users [preferred the response they were used to](https://www.thieme-connect.com/products/ejournals/pdf/10.3766/jaaa.22.3.5.pdf), and ears [adapt to recent timbre](https://link.springer.com/article/10.1038/s41598-018-32018-9) (both second-hand). Nothing was found that measures either for headphone EQ, so the sizes below are guesses. Taste shifts by a share of what was just heard:

| Share | Of the wanted change, reached | Error | Kept straight after | Kept if checked later |
|---|---|---|---|---|
| None | 74% | 0.58 dB | 51% | 53% |
| 0.2 | 86% | 0.61 dB | 55% | 51% |
| 0.4 | 97% | 0.66 dB | 61% | 52% |

So Refine doesn't run away, as it holds back to begin with, but the comparison straight after the questions leans towards the refined sound. Hence the advice to compare again after a day or two.

**Tried, with no clear gain:** leaving level out of the model, weighing octaves by how well they're heard, allowing for random answers, learning how sharply someone hears, less detail, choosing pairs by EUBO, shelves as pairs, and up to 36 answers. Allowing for a lean to one side gave 0.55 against 0.59, but asked 4 more questions.

### The case against Refine (23 December 2026)

Simpler ways of getting there, simulated as above with 200 listeners each. "Real headphone" is the correction AutoEq gives for one of 120 headphones measured by oratory1990, picked at random, plus half a taste. It assumes AutoEq's target is what people want, before taste.

| Method | Taste only | Real headphone, not corrected |
|---|---|---|
| Nothing | 1.07 dB | 2.51 dB |
| Refine, about 19 answers | 0.57 dB | 1.93 dB |
| Only bass and treble, 10 answers | 0.62 dB | 2.16 dB |
| Each octave free, about 20 answers | 0.68 dB | 1.72 dB |
| Each octave free, about 45 answers | 0.59 dB | 1.52 dB |
| Setting bass and treble by hand once, 2 dB unsteady | 0.82 dB | 2.05 dB |
| The same three times, averaged | 0.51 dB | 1.92 dB |
| The same three times, 4 dB unsteady | 0.93 dB | 2.12 dB |

- **Correcting the headphones first matters more than Refine.** Half of those headphones needed changes of 2.9 dB or more, on average over the octaves, and Refine finds only about a quarter of it. A bass and treble taste is what it's built for. So Refine suggests finding a correction first when the preset has none.
- **Two knobs, set three times, do as well as Refine** for someone steady to 2 dB. How steady people are with headphones wasn't found. The hand settings assume no pull from loudness, which real knobs have.
- About 6 in 10 questions are centred on 63 Hz or 8 kHz, with few between 250 Hz and 4 kHz.
- If changes under 1.5 dB in an octave go unheard, Refine leaves 0.80 dB, and 30% end up further from their taste. [Thresholds for gain changes](https://journals.publisso.de/en/journals/zaud/volume8/zaud000090) are 3.5 to 6.5 dB in most conditions of one study (second-hand), so part of what Refine changes may not be heard.
- In a [hearing aid trial](https://www.audiology.org/news/hearing-aid-fittings-and-placebo-–-revisited), 15 of 20 people preferred a "new" pair that was the same as the other (second-hand). Being told a sound is refined could do the same, so the last comparison has to stay blind.

## Assumed, with nothing found to back it

- How fast liking falls with distance (0.08), and when people say "can't tell" (0.6).
- How far tastes spread before any answers: 3, 2.5, 1.5 and 1.5 dB.

## Ideas not tried

- Trying the music loudness match and the best of three with real people. Both are only simulated.
- Averaging a few bass and treble settings made by hand, matched for loudness as they move.
- Measuring how far one person's taste moves from song to song.
- A small test with real people, each doing Refine twice, to see how closely the results agree.
