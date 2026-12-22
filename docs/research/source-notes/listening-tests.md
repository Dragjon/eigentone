# Source notes: Refine and Find my sound

[← Back to the research index](../README.md)

The reading notes behind [Listening tests](../listening-tests.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer. The bugs in sections A and B are from the code before the December 2026 review, and most are fixed since.

## Simulated listeners and research check

*Read 2026-12-22.*

Settings (Refine): true taste = 105 Hz low shelf N(0, 3.5) plus 2.5 kHz high shelf N(0, 3) at the 10 octaves, clipped ±6, rng(11). Answers use the app's own likelihood (curvature 0.08 × sensitivity, tie 0.6). 80 tastes × 2 sessions each. "err" and "retest" are RMS dB.

A. CONFIRMED BUGS
1. data/SoundFinder.kt:51,66,71. Find my sound can only answer −4, 0 or +4 dB per trait. Round 1 is ±2; round 2 is {−4,0} or {0,4}. A listener wanting +2 gets 0 or +4. "Can't tell" in round 2 also discards a positive first answer (gives 0). Verified by code and finder.py.
Fix: keep the two questions but report the bracketed midpoint: round 2 picks the outer side → ±3.5; picks 0 → ±1; round-2 "can't tell" → ±1. Simulated (taste N(0,3), 20,000 listeners, z = −0.08×3×Δ(squared error)): error 1.45→1.20, retest 1.76→1.30 (dull listener 1.96→1.76, keen 1.27→1.03). The existing ≥3 / ≥2 assertions in GraphicAndFinderTest still hold at 3.5.
2. data/Refiner.kt:371-377 and data/Processing.kt:128-137. apply() adds the change to the faders, but presetFilters multiplies the faders by tone.strength. At strength 0.5 the pairs play at half the size the model assumes; at strength 0, A and B are identical. Find my sound's bass/treble/vocals are scaled the same way (strength 0 = no difference). Code-verified only; the strength simulation did not finish.
Fix: during both tests, divide the change by strength (and block or set strength 1 when it is near 0). Check the saved result matches what was heard.
3. data/Refiner.kt:169. The "don't repeat the last pair" check misses the side-swapped copy, because `asked` stores the randomly swapped pair. The same comparison can be asked twice running (7 times in 160 dull/guess sessions at most in the base runs; up to 16 with longer sessions).
Fix: also compare with RefinePair(last.b, last.a). Simulated: duplicates → 0, error unchanged.
4. data/Refiner.kt:257-276. Newton has no damping and no convergence check. In my port it can end far from the mode: in one typical session (nc5.py, n=79) the main listener model diverged (28 dB off in an earlier probe) and its weight became 0.00 instead of 0.02; result changed by 0.5 dB at one step. Rare at current steps (0 non-converged fits in typical runs, 4-5 in ~160 dull/guess sessions), common with steps 2/3/4 (88-99).
Fix: backtracking line search on the log posterior (halve the step while it drops). My damped version converges; its effect on overall error was not measured. Must be done before any change to step sizes.

B. UX LOGIC (code-verified, not tested on a phone)
5. ui/RefineScreen.kt:168-192. You can answer without ever hearing B: the answer button is live at once and defaults to "I prefer A". A double tap records a second "A" for the new pair. Fix: enable only after both sides have played. Related simulation: an always-A answerer gets a 1.31 dB RMS curve.
6. ui/FinderScreen.kt:243-265. Same: A autoplays and enables the button. Also, A is always the lower value (SoundFinder.kt:51), so it is not blind: A always means less bass/treble/vocals. Fix: randomise which button holds which value, and require both heard.
7. ui/FinderScreen.kt:326-365. The final "is it better?" test is labelled "What I had" / "New", so it is not blind. Refine and Compare are. Fix: blind it.
8. ui/RefineScreen.kt:210-232. The single final A/B is a weak guard. A pure guesser's curve is adopted whenever they happen to pick its side: arithmetic, about 40% with 20% "can't tell" (50% without). Idea, not measured: require two agreeing blind trials.
9. data/SoundFinder.kt:150-165. Level matching can give back the headroom that auto-headroom took. From Flat, computed (clip.py, K-weighted pink): +3.5 dB broad bass peaks 3.0 dB over full scale against 0.4 for the cut side; a +6 dB bass result peaks 4.6 over. With loud masters the limiter would then act mostly on the boosted side. The limiter effect is my inference, not measured. Fix: compute the worst overshoot across both sides and lower both (and the reference) by the same amount.

C. MODEL RESULTS (simulated; baseline = no change)
Untouched error 1.87 dB. Result error / retest / mean answers:
- typical 0.52 / 0.57 / 22.4
- dull (0.4) 0.78 / 0.79 / 19.2
- keen (2) 0.43 / 0.48 / 23.5
- 25% random lapses 0.76 / 0.85 / 21.8
- bias toward A (z+1) 0.57 / 0.61 / 22.6
- pure guess, 20% "can't tell": 2.15 error, curve size 1.14 dB RMS, 16.4 answers
- pure guess, never "can't tell": 2.45, size 1.56, 21.6
So the doc's "much smaller change" for guessers is relative: they still get 1.1-1.6 dB RMS, against 1.8 for real listeners.
Alternatives: DONE_INFO 0.02: typ 0.51, dull 0.73 (≈24 answers). min 24 / max 36: 0.47 / 0.70 (28-33 answers). Steps 2/3/4: 0.53 / 0.72. Steps 1/2/3: 0.56 / 0.85. guessPrior 0 or 2 and no guess models: within 0.04 for typical. No change here is worth much; keep the current settings.
Always-louder bias with music whose spectrum differs from pink: not completed.

D. CHECKED, CORRECT
- Ordered-logistic probabilities, first and second derivatives, and z = g·m + c.
- Laplace evidence: the omitted prior determinant is common to all listeners, including the no-data case.
- BALD = H(mean p) − mean H(p).
- Sample allocation by largest remainder, fixed sample seed. The run seed only swaps sides.
- Undo/restore on leaving Refine and Finder, by reading.
- BS.1770 K-weighting biquad coefficients match what I know of the 48 kHz table. I opened BS.1770-5 but did not compare the table line by line. Flat log-frequency averaging is a pink-noise proxy; the standard's 400 ms gating does not apply to it.
- data/CurveDifference.kt and data/AbComparison.kt: no bugs found (brief read).
- data/LoudnessMatch.kt (app volumes): read only, not tested.

E. RESEARCH
- Supported: Olive/Welti segments are 64% near the Harman target, 15% wanting 4-6 dB more bass, 21% wanting 2 dB less (https://acousticstoday.org/issues/2022AT/Spring2022/files/basic-html/page63.html). So the SoundFinder comment "about 2-3 dB less and 3-6 dB more" slightly misquotes it; write "2 less, 4-6 more". That page gives no treble figures, so "segments differ in bass and treble" (Refiner.kt shapedPrior comment) is supported for bass only.
- Supported: 10-20 pairwise answers for up to four parameters (Nielsen, DTU thesis, https://backend.orbit.dtu.dk/ws/portalfiles/portal/108304925/phd325_Nielsen_JB.pdf), hearing-impaired subjects. It does not cover 10 parameters.
- Supported: paired-comparison answers are noisy (Vyas et al., https://doi.org/10.1016/j.smhl.2021.100231, via PubMed).
- Relevant to step sizes: octave-band increment JND 2.8 dB (4.5 dB for the 250 Hz low-pass band), broadband 1.5 dB, rising to 5-6 dB per band at d'=2 (Caswell-Midwinter & Whitmer 2019, https://doi.org/10.1177/2331216518820220, via PubMed; hearing-impaired, speech-shaped noise). Pairs 3-7 dB apart are sensible. A 1 dB CurveDifference.NOTICEABLE_DB "most people can't hear it" is consistent with this for band changes, but not established for music.
- Not addressed by anything I opened: the 0.08 curvature, the 0.6 tie threshold, the prior SDs 3/2.5/1.5/1.5, "K-weighted: 63 Hz only about 3 dB down at listening level", and "louder wins" as a measured bias. Treat these as design assumptions.
- The "about an eighth" (steps) and "about twice as close" (CHANGELOG) claims come from the app's own simulated listeners, not from people. I did not re-run the Kotlin tests. RefinerShapeTest listeners share the model's likelihood, as mine do, so both overstate real accuracy.

Sources: the URLs and DOIs above.
