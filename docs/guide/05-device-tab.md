# 5. Device tab

[← Presets tab](04-presets.md) · [Guide contents](README.md) · [Next: Settings →](06-settings.md)

**On this page:** [Which output](#which-output) · [Safe volume](#safe-volume) · [Correction](#correction) · [Automatic preset](#automatic-preset) · [Bluetooth](#bluetooth) · [Your ears](#your-ears) · [Quiet listening](#quiet-listening) · [Listening tools](#listening-tools)

The fourth tab is named after what's playing, such as **Earbuds**, **Headphones**, **Phone** or **Speaker**. It fits the sound to that output and to your ears. Everything here is kept **for this output**, and comes back whenever it's connected again.

## Which output

The top of the tab names the output, such as *soundcore Liberty 5*, and reminds you that what you set here is kept for it and used again whenever it's connected. Different headphones, the phone speaker, a USB DAC and a car each get their own.

## Safe volume

Shown for headphones and earbuds.

Loud sound wears out the tiny hair cells in your inner ear, and they don't grow back. What matters is **how loud and for how long**, added up over a week.

The World Health Organization's safe listening standard allows 80 dBA for 40 hours a week. Every 3 dBA louder halves the time. Children are allowed less, 75 dBA for 40 hours, which Eigentone uses when you pick **Volume-limited children's headphones**.

| Level | Safe for, each week |
|---|---|
| 80 dBA | 40 hours |
| 83 dBA | 20 hours |
| 85 dBA | About 13 hours |
| 90 dBA | About 4 hours |
| 95 dBA | A little over 1 hour |

**dBA** is loudness counted the way the ear is harmed. Middle and upper sounds count in full, and deep bass much less. Every hearing safety limit uses it.

### Listening level

The headline figure, such as *About 72 dBA*, is the estimated level at your ears, with how long that's safe for each week. It's an estimate, give or take about 5 dBA, because Android doesn't tell apps how loud it is in your ears. It's worked out from the phone's volume, how loud your headphones get, and what Eigentone's sound adds or takes away.

### The graph

| Line | Meaning |
|---|---|
| **Level** (solid) | The music's level over the last half minute, as it plays |
| **Quiet to loud** (shaded) | How far the music swings between its quiet and loud moments |
| **Estimate** (dashed) | The estimate for typical music at this volume |

Turn the volume up or down and the dashed line moves, but music you've already heard stays at the level you heard it.

### Measure the level as music plays

Reads how loud the music coming out of the phone is, a few times a second, and draws it on the graph. Without it, the graph shows only the dashed estimate.

Android only lets apps measure the phone's sound through a tool it puts behind the **microphone permission**, so turning this on asks for it. Eigentone never uses the microphone and nothing is recorded or kept, apart from the last half minute of levels for the graph. It runs only while music plays, and it's separate from the live spectrum analyser.

### How it's worked out

Open this to see the sum behind the figure.

#### The sum

| Row | What it adds |
|---|---|
| **Headphones at full volume** | How loud your headphones get at the phone's full volume |
| **Phone volume** | How much the phone's volume takes off |
| **Eigentone's sound** | What your EQ and effects add or take away |
| **Your adjustment** | Any correction you've set (below) |
| **At your ears** | The result |

#### Where it comes from

Each bar is how much one range of sounds adds to the level at your ears, in dBA. **Outlined** bars are music at this volume without Eigentone, and **filled** bars are with it, so you can see what your EQ changes. The range marked **Most harmful** is where the ear is most easily damaged.

The ear is most easily harmed at about 2 to 4 kHz. The ear canal resonates there, making those sounds 10 to 15 dB louder by the time they reach the eardrum, and the part of the inner ear that hears them wears out first. Hearing damaged by noise usually shows first as a dip around 4 kHz.

Deep bass counts much less, with 50 Hz about 30 dB less than the same level at 1 kHz. That's why a bass boost barely changes the estimate. Very loud bass still isn't harmless, though. It can tire the ear just above its own range, and the standards may understate it, so don't turn the volume up to feel it.

#### Your headphones

How loud headphones get at full volume differs from model to model, by 20 dBA or more.

| Choice | Used for |
|---|---|
| **Find from my correction preset** | Matches your model from the correction you chose. The default |
| **Search wired models** | About 400 wired models, from makers' sensitivity figures, through The Phone Path's open headphone data (CC BY 4.0) |
| **Typical headphones** | 100 dBA at full volume, when no model matches |
| **Volume-limited children's headphones** | 85 dBA, the EU's limit for them |

**Bluetooth headphones** set their own top volume with their built-in amplifier, and no open data measures it model by model. They're counted at 100 dBA, the most a headset sold in the EU may play from typical music, which is also what Android's own sound dose assumes.

#### Phone output at full volume (wired only)

How much voltage the phone gives at full volume, which sets how loud wired headphones can go. **Automatic** picks a typical figure. Phones sold in Europe give about 0.5 V, most others about 1 V, and some adapters 2 V.

#### Louder or quieter than estimated

Moves the estimate up or down for these headphones if you know better, for example from a sound level meter or a review that measured them. It doesn't change the sound.

## Correction

Called **Correction** for headphones, and **Headphone correction** in some places. It evens out your headphones' or speaker's own peaks and dips.

### Find earbuds (or Find headphones)

Searches [AutoEq](https://github.com/jaakkopasanen/AutoEq)'s published correction profiles, made from lab measurements of thousands of models, and adds the one you pick as a preset. It needs internet access. Measurements are a starting point, and your ears and fit still matter.

### Measure with a microphone (speakers and cars)

For a speaker or a car, where the room changes the sound as much as the speaker does.

1. Put the phone where you sit.
2. Eigentone plays steady tones from deep bass to high treble, and the microphone reads how loud each one arrives.
3. It asks you to repeat this from **three spots**, and averages them, because one exact spot has dips that a step away doesn't.

The correction **cuts peaks**, which rooms are full of, and lifts dips only a little, since filling a dip mostly costs headroom without being heard. A phone's own microphone isn't even across the range, so treat the result as a good start rather than a lab measurement. A **USB measurement microphone** is used when one is plugged in. Nothing is recorded or kept, only each tone's level.

### Headphone correction

How much of this preset's own correction filters to apply. 100% is as designed, and 0% removes them while keeping your faders and tone. If a sound seems muted or dull, try turning this down. It shows which preset the correction was saved with.

### Tune correction

Adjusts the correction to taste, with a before and after. Corrections aim for neutral, which isn't always what sounds best to you. Targets are saved with the preset.

#### Target

A measured correction evens your headphones out towards a sound signature, and published ones don't all aim for the same bass. This moves it to the one you choose. The figures come from Harman's listening tests, which describe groups of people, so go by what you like.

| Target | Sound |
|---|---|
| **As published** | As AutoEq published it, which usually aims for a little less deep bass than Harman |
| **Harman** | The curve most listeners preferred in Harman's tests, about 64% of those tested |
| **Less bass** | About 2 dB less bass than Harman, which about 21% preferred |
| **More bass** | 5 dB more bass than Harman. About 15% preferred 4 to 6 dB more |
| **No bass lift** | Harman with its bass lift taken out, for a leaner sound |
| **Reference** | The older diffuse-field reference. Listeners in Harman's tests found it lean in bass and forward at 2 to 4 kHz |

#### Bass and Treble

Add or remove low end and brightness on top of the correction.

## Automatic preset

### Assigned preset

The preset that loads for this output, such as your earbuds or the phone speaker. Tap it to choose from every preset. The one you pick also starts playing straight away. **Clear** removes the assignment, with Undo. A tick shows when the preset in use is the assigned one.

### Earbud noise mode

Earbuds can sound different with noise cancelling, transparency and neither, so each mode can have its own preset. Eigentone can't read the mode from your earbuds, so set it here to match, as **Cancelling**, **Transparency** or **Off**. A mode with no preset of its own uses this output's main one.

### Switch automatically

Loads the assigned preset whenever this output connects. If a [per-app preset](04-presets.md#per-app-presets) also applies, the latest change wins. Connecting headphones loads the output's preset, and a different app starting to play loads that app's.

## Bluetooth

Shown for Bluetooth headphones. All of it needs [shell access](07-shell-access.md) running, because Android otherwise only allows it in developer options.

### Codec

How the sound is packed to send over Bluetooth. The headphones offer the codecs they support, and Android picks one. It shows the codec playing now, and for LDAC its live bitrate.

| Option | What it means |
|---|---|
| **Automatic** | Leaves it to Android |
| **LDAC** | Carries the most detail, when the headphones offer it. Some only offer it once it's switched on in their own app |
| **AAC** | Good on most phones |
| **SBC** | The basic one every pair supports |
| Others | aptX, aptX HD, LC3 and Opus, when both the phone and the headphones support them |

A choice here is kept for these headphones and asked for each time they connect.

### LDAC quality

How much LDAC sends each second. More carries more detail but needs a stronger connection, so it can break up at a distance or with the phone in a pocket. Android's own **Adaptive** moves with the connection and often settles at the lowest, so fixing it higher can sound better. It's kept for these headphones.

### Breaking up

Bluetooth counts each time the sound breaks up, as packets that didn't reach the headphones in time. Eigentone reads that count every 10 seconds while this tab is open, and warns when it breaks up 3 or more times in a minute.

When you've chosen an LDAC quality, it also checks every 30 seconds while sound plays, and sends **one silent notification per connection**, with a button to switch to a steadier quality. You can turn this notification off in Android's notification settings for Eigentone, under **Bluetooth breaking up**.

A lower LDAC quality holds the connection better. Distance, a pocket or your body between the phone and the headphones, and busy Wi-Fi nearby make breakups more likely.

## Your ears

### Balance

Shifts sound towards the left or right ear, useful if one side sounds quieter to you. Each output keeps its own.

Eigentone turns one side down itself, so it works anywhere, with no shell access. It reaches what Eigentone's EQ reaches, which leaves out calls. For calls too, set a balance in Android's accessibility settings. If you've set one there, Eigentone leaves it as it is, and the two add up.

### Hearing check

Plays quiet tones in each ear to build a gentle curve for what you hear least well. It can correct each ear separately. It takes about 4 minutes. If a call or another app cuts a tone off, tap **Play again**. Use a quiet room and the headphones you'll listen with. It isn't a medical test.

### Ear correction

A separate EQ for each ear, from the hearing check. It closes **half** of the gap between your ears at each frequency, and stays on when you change preset.

- A check also measures the headphones, so each pair keeps its own, which turns on when they connect.
- Fit can affect the result, so repeat the check if it sounds off.
- Each pair's latest check is kept, so you can turn this on later, or again after **Remove ear correction**.

## Quiet listening

### Adapt to volume

Ears lose bass, and some treble, faster than midrange as music gets quieter. This keeps the balance you hear at your usual volume as you turn it down, using the **ISO 226 equal-loudness contours**. It follows the phone's volume, so it's an estimate of the level at your ears. Each output keeps its own settings.

| Setting | What it does |
|---|---|
| **Usual volume** | The volume you normally listen at, where the music sounds balanced. Nothing is added there or louder, and more is added the further below it you go. Set your usual volume, play music, and tap **Use the current volume** |
| **Strength** | How much of the correction to use. 100% is the full amount from the contours. Lower it if quiet listening sounds too boomy. The phone speaker can use less than your headphones |

## Listening tools

Tapped the wrong answer? In Find my sound, Refine my sound, the hearing check and Find peaks for me, **Undo** goes back one question. **Stop** ends the test and puts your sound back as it was, and asks first if you've given any answers.

### Find my sound

A short listening test. You pick your favourite of two versions a few times, and Eigentone builds a preset from your answers. Play a song you know well first. Nothing is kept unless you save it.

It asks twice each about bass, vocals and treble, then about space. Both versions play at the same loudness and always stay 4 dB apart, so there's a difference to hear on every question. Your first answer picks the side, and the second picks how far. **No preference** keeps the smaller change.

### Refine my sound

Fine-tunes the sound you have now. You hear two slightly different versions at the same loudness, in a random order, and pick the better one.

- One answer can be a fluke, so Refine never follows a single answer. It learns from all of them together.
- Each next pair is the one it's least sure about.
- Broad changes come first, finer ones later.
- It expects most of what you want to be more or less bass and treble, as listening research finds, so a handful of answers about one region also says something about the rest. Changes to a single octave need clearer answers.
- When you can't tell, say so. Answers that look like guesses count for less, so you don't end up with a change made of noise.
- Use a song with bass, voices and cymbals. A solo instrument or speech makes differences harder to judge.
- It ends with up to three blind comparisons against what you had, and changes nothing unless you pick the refined version more often.
- Your ears get used to a sound within minutes, so if it wins, **Save as new preset** keeps it beside your old one. Use it for a day or two, then compare the two again.
- If your preset has no headphone correction, it suggests finding one first. Most headphones are further off than these questions can put right, and Refine works best on taste. You can carry on without it.
- Start a playlist of songs you know well first. What you like can differ a little from song to song, so a mix suits more of your music.

### Find peaks for me (Advanced)

Plays notes and asks whether each one is louder, quieter or the same as the note beside it. It asks twice about anything you flag, narrows it down, then suggests filters you can compare with music before keeping. It finds what your ears notice, and isn't a measurement. If it flags a lot of spots for one pair of headphones, some may just be how your ears hear different notes, so compare carefully.

### Frequency sweep (Advanced)

Plays a tone that climbs through the frequencies. Mark where it **jumps out** or **nearly disappears**, and Eigentone adds narrow filters there. Sweeps also reveal rattles and resonances that music can hide. If a moving tone is hard to judge, tap **Not sure? Compare with nearby notes** under the marking buttons. Your spot then takes turns with the notes beside it, a line says which one is playing, and the buttons become **Your spot is louder** and **Your spot is quieter**.

| Control | What it does |
|---|---|
| **Tone level** | How loud the tone is, before your phone's volume. It can't go above a set limit, so it stays gentle at a normal volume |
| **Hear through my EQ** | Off lets you hear the headphones without your EQ, best for finding problems. On lets you check how your sound handles them, including filters you've added |
| **Your marks** | The spots you've marked, which become filters. **Discard marks** clears them and closes the sweep |

[← Presets tab](04-presets.md) · [Guide contents](README.md) · [Next: Settings →](06-settings.md)
