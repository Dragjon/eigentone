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

## Assumed, with nothing found to back it

- How fast liking falls with distance (0.08), and when people say "can't tell" (0.6).
- How far tastes spread before any answers: 3, 2.5, 1.5 and 1.5 dB.

## Ideas not tried

- Two agreeing blind comparisons at the end of Refine, rather than one.
- Checking the loudness match on music unlike pink noise.
- A small test with real people, each doing Refine twice, to see how closely the results agree.
