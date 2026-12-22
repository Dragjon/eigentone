# Hearing check and room measurement

[← Back to the research index](README.md)

The accuracy of the tools that play tones and listen. The longer notes are in [hearing and rooms](source-notes/hearing-and-room.md).

## Hearing check

**A normal ear isn't flat.** Comparing raw thresholds across frequencies took that for hearing loss. A normal ear would have been given:

| 250 Hz | 500 Hz | 1 kHz | 2 kHz | 4 kHz | 8 kHz |
|---|---|---|---|---|---|
| +4 dB | +0.5 dB | −0.5 dB | −2.5 dB | −4.5 dB | +4.5 dB |

(Computed from ISO 226's thresholds.) They're now taken off first. ISO 226 is for loudspeakers in the open. ISO 389's headphone figures would fit better, but weren't read.

**One lucky answer used to count.** Clinics accept a level only when it's heard about two times in three. In a simulation where one answer in ten is a false "heard":

| | Spread of errors | Errors of 10 dB or more | Tones for each frequency |
|---|---|---|---|
| Heard once | 4.9 dB | 5.1% | 5.6 |
| Heard two of three | 2.5 dB | 0.4% | About 10 |

A [US Navy report](https://apps.dtic.mil/sti/tr/pdf/ADA173829.pdf) found two answers at a level nearly as consistent as three, and faster (second-hand). ASHA's own guideline wasn't found.

**Level.** At full volume, a very sensitive earphone could play the loudest tone, −15 dBFS, at about 107 dB SPL (computed).

## Measuring a speaker

- **The microphone.** Android asks phones to keep `VOICE_RECOGNITION` recordings flat within 3 dB from 100 Hz to 4 kHz, with no noise suppression ([documentation](https://source.android.com/docs/core/audio/implement-pre-processing), second-hand). Eigentone trusts phone microphones only in and just above that range.
- **The tones.** Steady tones build up standing waves, so warbling ones are used. Read back through the app's own filters, they came out from 0.8 dB low at 25 Hz to 3.2 dB low at 16 kHz (simulated), which asked for about 1.5 dB of false treble. That's now taken off.

## What to aim for

| Place | Target | Source |
|---|---|---|
| Room | A gentle rise in the bass and a slight fall in the treble | [Olive, Welti and McMullin 2013](https://aes.org/publications/elibrary-page/?id=17042), second-hand |
| Car | About 10 dB more bass than flat, and 2 dB less treble | [Dennis 2015](https://www.aes.org/e-lib/browse.cfm?elib=17950), second-hand |

- Summaries of the car study disagree. One says 13 dB more bass, another 10. The paper costs money and wasn't read.
- Feeling the bass through the seat lowers how much people want, by up to 3 dB (second-hand). Eigentone aims for 8 dB in a car.
- A closed car lifts deep bass by itself. The "12 dB for each octave" often quoted comes from forums, and a [paper on real cars](https://saemobilus.sae.org/papers/low-frequency-design-considerations-automotive-audio-systems-950181) says interiors are too complex to predict (second-hand). An early version aimed for flat and cut that lift by up to 12 dB, which sounded thin.

## Still open

- Random gaps between tones, and silent ones to catch guessing.
- Warning when the volume is high enough for the tones to be loud, and stopping the check if the volume changes.
- A USB headset's microphone is trusted over the full range, and shouldn't be.
