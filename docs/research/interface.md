# Interface

[← Back to the research index](README.md)

Research behind how things look, move and read. The rules themselves are in [DESIGN.md](../../DESIGN.md) and [Design philosophies](../DESIGN-PHILOSOPHIES.md).

## Shades of one colour

Safe volume's ring needs to look like a softer version of its dot, in every theme. Three ways were tried:

| Way | What went wrong |
|---|---|
| Mixing with the page colour | Turned a muddy tan |
| Changing lightness in HSL | HSL's lightness isn't what the eye sees. A purple's strength went from 0.09 to 0.20, so the ring looked twice as vivid as the dot, and amber's hue slid from 81° to 73°, towards orange |
| Changing lightness in Oklab | Works. Hue stays put, lightness moves by 0.16, and strength drops to 85% |

Oklab was made so that equal steps look equal. Use it, not HSL, to get one colour from another.

## The Safe volume graph

- Loudness meters use set time spans: 0.4 s for "momentary" and 3 s for "short-term" ([Unreal](https://dev.epicgames.com/documentation/unreal-engine/analyzers-and-output-metering-in-audio-insights-in-unreal-engine), [iZotope Insight](https://s3.amazonaws.com/izotopedownloads/docs/insight200/en/history/index.html), second-hand).
- The shaded bands are a [fan chart](https://www.mathworks.com/matlabcentral/fileexchange/48006-fanchart-visualize-percentiles-of-time-series-data): nested ranges around a middle line, with the widest the lightest. It took over from drawn peaks, which looked busy.
- Apple's Health app shows headphone levels as ranges too.
- What didn't work: a filled glow, which merged into the bands. A dark outline round the dot. Letting the ring run over the numbers. Trimming old readings at the left edge, which made the line wobble.

The dot's height and colour say how loud it is. The ring says how far the sound right now stands above the 3-second line, so it beats with the music.

### How the ring moves

| Choice | Based on | How sure |
|---|---|---|
| Still until the sound is 3 dB above the line, fully open at 12 | Beat detectors fire only when the sound passes [its recent average by a margin](https://gamedev.net/tutorials/programming/math-and-physics/beat-detection-algorithms-r1952). People hear changes of about [1 dB](https://journals.sagepub.com/doi/10.1177/03057356221126203) in piano notes, so 3 is a clear step | Second-hand. The 3 itself is assumed |
| Opens in about 0.1 s, closes in about 0.55 s | Peak meters rise in 5 to 10 ms and take [about 1.5 s to fall 20 dB](https://www.soundonsound.com/sound-advice/q-whats-difference-between-ppm-and-vu-meters). The ring borrows the shape, not the figures | Second-hand |
| Springs, not timed animations | A new reading comes about ten times a second. A timed animation starts again from still each time, and a spring keeps its speed | Known from how Compose works |
| Half strength at rest, full when open, never gone | [New objects](https://link.springer.com/article/10.3758%2Fs13414-018-1548-1) and [movement starting](https://pubmed.ncbi.nlm.nih.gov/12930472/) both draw the eye, so a ring that comes and goes would pull attention away from the level | Second-hand. No study of rings like this was found |

## Lines that show flow

For the Audio chain's moving beads: Home Assistant's energy cards and "marching ants" selections were the models. Faster beads read as more flow, so a steady speed says only "it's running". Keep them small, and stop them when nobody's looking.

## Swiping

An empty touch handler that never uses the touch still blocks what's under it, and one with no handler lets touches through. That was behind taps falling through the open drawer. For swiping between filters, the sliders have to get their drags first.

The filter panels use the same pager as the welcome, which turns on a fifth of a swipe or a flick. Two versions made by hand came first. In one, only the current panel moved, by less than half as far as the finger, so nothing showed what was coming. In the other, the next panel was built as the drag began, which stuttered on a Galaxy A54 (seen, in a test build). Now the panels on either side are kept ready, and the rest of the screen updates once the swipe settles.

## Wording

A checklist from Wikipedia's page on spotting AI writing, used on the app's text. Avoid:

- Words such as "enhance", "seamless", "crucial", "showcasing" and "leverage".
- "Serves as" or "boasts" where "is" or "has" would do.
- "Not only X but Y", and lists of three for their rhythm.
- Endings that say why something matters: "ensuring", "highlighting", "reflecting".
- "It's worth noting", and capitals on every word of a heading.

Specific beats smooth: name the button and give the number.

## Pictures in a GitHub README

- GitHub removes `style` but keeps `width`, `height` and `nowrap`, and adds `max-width: 100%` to pictures.
- A row that scrolls sideways needs **one** table cell with `nowrap` holding every picture. A cell for each picture squeezes them.
- GitHub has more than one dark theme, so a solid background shows as a box. Use transparent pictures, and `<picture>` for light and dark.
