# Research

[← Back to the README](../../README.md)

What was looked up, measured and tried while building Eigentone, so none of it has to be done twice. Most of it is from 17 to 23 December 2026.

[How the sound is built](../HOW-IT-WORKS.md) says what the app does. These pages say what that rests on, how sure it is, and what's still unknown.

## Topics

| Page | What's in it |
|---|---|
| [Loudness and Safe volume](loudness-and-safe-volume.md) | Hearing limits, how Android and Apple estimate level, what headphones reach at full volume, and which data can be used |
| [Android's audio effects](android-audio-effects.md) | How the EQ's bands really work, what clicks, the order of effects, and surround going silent |
| [System-wide audio and shell access](system-wide-audio-and-shell-access.md) | Mono, capture, wireless debugging, how other apps do it, and how the helper stays alive |
| [Bluetooth](bluetooth.md) | Codecs, LDAC on Samsung, delay, breakups, and reading noise modes |
| [Listening tests](listening-tests.md) | What people prefer, how many answers a test needs, and how Refine and Find my sound do on simulated listeners |
| [Hearing check and room measurement](hearing-check-and-room-measurement.md) | Thresholds, test tones, microphones, and target curves for rooms and cars |
| [Impulse responses](impulse-responses.md) | Every set considered for Studio, with its licence, and how blending is levelled |
| [Warmth](warmth.md) | Added harmonics, as valve amplifiers make: what other apps do, whether people prefer it, and why it was tried and dropped |
| [Interface](interface.md) | Colour, the Safe volume graph, moving flow lines, wording, and what works in a GitHub README |
| [Phone findings](phone-findings.md) | What was measured or seen on real phones, and how to test on one |
| [December 2026 review](review-2026-12.md) | What a full read of the code found, what was fixed, and what was left alone |

## How sure each thing is

| Word | What it means |
|---|---|
| **Read** | Read in the original source, such as Android's code or a paper |
| **Second-hand** | From a search summary or a page quoting the original, which wasn't opened |
| **Measured** | Measured on a real phone |
| **Seen** | Happened on a real phone, or was reported by someone using one, without being measured |
| **Simulated** | Worked out in a program. For listening tests, that means model listeners, not people |
| **Assumed** | A reasoned guess, with nothing found to back it |

## Source notes

The longer notes behind the topics, with a link for nearly every claim:

- Loudness: [platforms](source-notes/loudness-platforms.md), [standards and studies](source-notes/loudness-standards.md), [wired headphones](source-notes/loudness-wired.md), [Bluetooth headphones](source-notes/loudness-bluetooth.md)
- Android: [effects](source-notes/android-effects.md), [capture and shell access](source-notes/capture-and-shell.md), [Bluetooth latency modes](source-notes/bluetooth-latency.md)
- Listening: [Refine and Find my sound](source-notes/listening-tests.md), [hearing and rooms](source-notes/hearing-and-room.md), [impulse responses](source-notes/impulse-responses.md)
- [Search log](source-notes/search-log.md): all 90 searches and the pages they found

## Adding to it

Put a finding on its topic page with where it came from and one of the words above. When something turns out wrong, correct it there and say so, rather than adding a second version. Leave out anything personal, such as addresses, serial numbers and testers' logs.
