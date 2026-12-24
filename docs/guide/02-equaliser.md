# 2. Equaliser tab

[← Getting started](01-getting-started.md) · [Guide contents](README.md) · [Next: Effects tab →](03-effects.md)

**On this page:** [The graph](#the-graph) · [Graphic or Parametric](#graphic-or-parametric) · [Graphic EQ](#graphic-eq) · [Shapes](#shapes) · [The shape library](#the-shape-library) · [Parametric EQ](#parametric-eq) · [Filter settings](#filter-settings) · [Dynamic filters](#dynamic-filters) · [Refine this sound](#refine-this-sound)

The Equaliser tab shapes how loud each range of frequencies is, from deep bass on the left to high treble on the right. Everything on this tab is saved with the preset.

## The graph

The graph at the top shows the whole curve of the preset in use, including its headphone correction, your faders and filters, and the tone settings from the Effects tab. The left axis is in decibels (dB), with 0 meaning no change. The bottom axis runs from 20 Hz to 20 kHz.

### Spectrum analyser

Behind the curve, grey bars show how loud each frequency of what's playing is, while this screen is open. Tap the **bar chart icon** under the graph to turn it on or off.

Android only lets apps read the levels of playing audio through a tool it keeps behind the **microphone permission**, so turning the analyser on asks for it. Eigentone never uses the microphone itself and records nothing. The lowest bands look coarse, which is a limit of what Android hands over.

### Output meter

The slim bar beside the graph shows how loud the sound is after your EQ. Tap it to read about it.

- The **fill** is the average level, and the **line** is the peak, held for a moment so short peaks can be read.
- The top is full scale, the loudest digital audio can be.
- It turns **red** when peaks could go past full scale, where sound can distort. If it does, turn the [preamp](03-effects.md#preamp) down, or turn on [automatic headroom](06-settings.md#automatic-headroom) or the [limiter](06-settings.md#limiter). A loud song that only reaches the top is fine.

Android can only measure the music before the EQ, so Eigentone works out what your settings add. It's an estimate, and would rather warn early. Some phones read the level before the phone's volume and others after, so treat the meter as a guide to headroom rather than to how loud it is in your ears. For that, see [Safe volume](05-device-tab.md#safe-volume).

## Graphic or Parametric

The two buttons under the graph switch between two ways of editing. **Both shape the same sound and work together.** A preset can use faders and filters at once.

| Mode | Best for |
|---|---|
| **Graphic** | Fixed faders. The quick way to shape the sound by ear |
| **Parametric** | Filters with an exact frequency, gain and width. Suits fixing one specific problem, or typing in a correction from a review |

With Advanced controls off, Parametric only appears once a preset has filters that change the sound.

## Graphic EQ

Fixed faders from deep bass to high treble. Each fader shows the **whole sound at its band**, meaning the preset's own curve plus your change. So +3 dB means 3 dB louder than no EQ at all, not 3 dB on top of the preset.

- **Picking a preset** moves the faders to its curve.
- **Reset** puts them back to the preset's saved curve.
- Where a preset cuts further than a fader can reach, such as below a phone speaker's range, the fader rests at the bottom and the readout shows the real figure.
- **Undo** and **Redo** arrows sit beside the preset name above the faders.

### Moving the faders

| Action | What happens |
|---|---|
| Drag a fader's **cap** | Moves it up or down |
| **Double tap** a fader | Returns it to the preset's saved setting |
| Tap a fader | Selects it, and shows its frequency and level |

### Touch (Advanced)

| Option | Icon | Behaviour |
|---|---|---|
| **Precision** | crosshair | Only moves a fader when you grab its cap. Your finger stays on that fader even if it drifts sideways, and moves it from where it is, so a tap never makes it jump. Best for careful changes |
| **Smooth** | wave | Sweep across the faders to draw a whole curve in one go. The faders are drawn as one continuous line |

### View (Advanced)

| Option | Icon | Behaviour |
|---|---|---|
| **Scroll** | arrows | Each fader gets a finger's width. The whole curve is drawn above them as an overview. Swipe sideways to reach the rest (in Smooth, hold near an edge while drawing to slide along). Tap or drag the overview to jump |
| **Fit all** | box | Keeps every fader in view at once |

The **sideways phone** button opens the faders across the whole screen in landscape, for the most room.

### Bands (Advanced)

| Bands | Spacing | Suits |
|---|---|---|
| **10** | One octave | Quick changes. The default |
| **15** | Two-thirds of an octave | A balance of both |
| **31** | One-third of an octave | The finest control, but harder to set by finger |

Switching keeps your curve's overall shape.

### Smoothen (Advanced)

Softens sharp steps between neighbouring faders, which often sounds more natural. Tap it again for a stronger effect.

## Shapes

Under the faders, **Shapes** offers ready-made curves to start from, which are Flat, Bass boost, Warm, Vocals, Bright, V-shape and Speech. Tap one, then adjust it to taste. It replaces the current faders. Your preset's headphone correction stays underneath, so the shape adds to that rather than removing it.

**Browse all 350 shapes** opens the shape library.

## The shape library

A searchable collection of about 350 curves.

### Finding a shape

- **Search** by genre, instrument, situation or problem. Examples are *rock*, *muddy*, *podcast* or *bass 100*.
- **Browse by type** groups them.

| Group | What's in it |
|---|---|
| All shapes | The whole library |
| Favourites | Shapes you've starred |
| Your shapes | Ones you've made or saved |
| Research & targets | Equal loudness, Harman, speech |
| Fix a problem | Muddy, harsh, thin, dull |
| Music | Pop, rock, hip-hop, jazz, classical |
| Instruments | Vocals, guitar, drums, piano |
| Speech & media | Podcasts, films, games, calls |
| Situations | Commute, gym, sleep, low volume |
| Headphones & speakers | Earbuds, speakers, car |
| Character | Warm, bright, fun, effects |
| Building blocks | Shelves, peaks, tilts |

You can also filter by what a curve does, such as **More bass**. Thumbnails run from 20 Hz on the left to 20 kHz on the right.

### Trying a shape

Tap a shape to hear it on your music straight away. It's **matched in loudness**, so a shape doesn't win just by being louder. Nothing is kept until you choose **Use this**, and the level may change slightly when you do.

| Control | What it does |
|---|---|
| **Amount** | How strongly the shape is applied. 100% is as designed, lower is subtler, higher is stronger. Double tap to return to 100% |
| **Replace** | Swaps your faders for this shape |
| **Add** | Puts the shape on top of your current faders, so you can layer them, such as a genre plus a fix for something too harsh |
| **☆** | Adds the shape to Favourites |

Shapes marked with a **source** come from published data, such as equal-loudness contours and Harman's listening tests. The rest are designed starting points, not measurements.

## Parametric EQ

A list of filters, each shown as a numbered dot on the graph.

- **Add filter** adds a new one, up to 20 per preset.
- **‹ ›** beside **Filter 1 of 10** step between filters. You can also swipe the filter's panel left or right, or tap a dot on the graph.
- **Drag a dot** on the graph to move its frequency and gain together.
- The **bin** deletes the selected filter, with Undo.
- **Undo** and **Redo** arrows sit beside Add filter.

## Filter settings

### Enabled

Turns this one filter off without deleting it, so you can hear what it was doing.

### Type

| Type | What it does |
|---|---|
| **Bell** | Raises or lowers a range around one frequency. The most common type |
| **Low shelf** | Raises or lowers everything below the frequency |
| **High shelf** | Raises or lowers everything above the frequency |
| **High pass** | Removes what's below the frequency, as steeply as the slope says. Good for rumble |
| **Low pass** | Removes what's above the frequency. Good for hiss |
| **Tilt** | Makes the whole sound brighter or warmer, turning the top end up and the bass down by the gain, or the reverse, with no change at the frequency itself |
| **Notch** | Removes a narrow range completely, such as a whine or hum |
| **Band pass** | Keeps only a range around the frequency, like a telephone or radio |

### Channel

Which side the filter shapes.

- **Both** is usual.
- **Left** or **Right** shapes one side only, for evening out headphones whose sides differ, or one ear that hears a range differently. The graph then shows each side's curve, and the filter's dot is marked L or R.

A one-sided filter isn't written to exported files, because those hold one curve for both sides. For a separate EQ for each ear from a test, use the [hearing check](05-device-tab.md#hearing-check).

### Frequency

The pitch this filter works on, in hertz (Hz). Lower numbers are bass, and higher numbers are treble. Roughly, 20 to 250 Hz is bass, 250 Hz to 4 kHz is the midrange where voices sit, and above 4 kHz is treble.

### Gain

How much this filter boosts or cuts, in decibels. Around 3 dB is a clear but gentle change. Notch, band pass, high pass and low pass have no gain.

### Q

How narrow the filter is. Low values (around 0.5 to 1) change a wide range and sound gentle. High values (4 and up) target a small range, which suits fixing one problem frequency.

### Slope (high pass and low pass only)

How steeply the filter cuts beyond its frequency, in dB per octave.

| Slope | Character |
|---|---|
| 6 | A gentle roll-off, with no Q to set |
| 12 | The usual |
| 24 to 48 | Sharp, for removing rumble or hiss while leaving the rest untouched |

Q sets the shape at the corner. 0.71 is smooth, and higher values add a small peak just before the cut.

Exported filter files can hold slopes of 12, 24, 36 and 48. For a preset with a 6 or 18 slope, use **Export EQ file**, which saves it as a curve instead.

## Dynamic filters

Any bell or shelf filter can be made **dynamic**. It then does its usual job, and also turns its range down **only while that range is louder than the threshold**, like a compressor for just that part of the sound. This suits a range that only bothers you when it's loud, such as sharp cymbals or boomy bass notes.

| Setting | What it does |
|---|---|
| **Threshold** | Where it starts working, measured against the music before the preamp. So changing the preamp or automatic headroom doesn't change how hard it works |
| **Ratio** | How hard it works. At 3 : 1, every 3 dB louder comes out 1 dB louder |

What each kind listens to

- A **bell** watches the range around its frequency, at least two-thirds of an octave wide.
- A **low shelf** watches everything below its frequency.
- A **high shelf** watches everything above.

Its limits

- Dynamic filters use the bands of Android's multiband compressor, which has six. The [compressor](03-effects.md#compressor), [Clarity](03-effects.md#clarity) and [Bass character](03-effects.md#bass-character-advanced) share them. Filters higher in the list get a band first, and one that has to wait says so.
- Some phones have fewer bands, and then dynamic filters don't run.
- They work on both channels at once, so a one-sided filter can't be dynamic.

## Refine this sound

Under the graph, **Refine this sound** fine-tunes the sound you have now, when it's close but not quite right. It's the same tool as [Refine my sound](05-device-tab.md#refine-my-sound) on the device tab.

[← Getting started](01-getting-started.md) · [Guide contents](README.md) · [Next: Effects tab →](03-effects.md)
