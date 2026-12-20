# 3. Effects tab

[← Equaliser tab](02-equaliser.md) · [Guide contents](README.md) · [Next: Presets tab →](04-presets.md)

**On this page:** [Preset level](#preset-level) · [Tone](#tone) · [Space](#space) · [Width](#width) · [Keep video and games in sync](#keep-video-and-games-in-sync) · [Crossfeed](#crossfeed) · [Mono](#mono) · [Studio](#studio) · [Reverb](#reverb) · [Clarity](#clarity) · [Compressor](#compressor)

Everything on the Effects tab belongs to the preset in use and is saved with it. A note at the top of the tab names the preset you're changing. Each section folds closed, and its summary line says what's on, such as *Studio 100%* or *Punchy*.

Some effects here need [shell access](07-shell-access.md). They're marked **Shell** below. Until shell access is running they show *Needs shell access* with a link to set it up, and the rest of your sound keeps working.

## Preset level

Shown with Advanced controls on, or while either setting differs from its default.

### Preset strength

More or less of everything this preset does to the tone. 100% is as saved, 0% is flat, and 150% exaggerates it. An easy way to soften a sound that's too much, or to hear what a preset is doing by turning it down. Surround, the preamp and cut-off filters (high and low pass) aren't affected.

### Preamp

Raises or lowers the overall level before the EQ, in dB. It's saved with the preset, so changing it marks the preset as edited.

Use it to turn a preset down when its boosts make it clip, or to match the level of two presets. When [automatic headroom](06-settings.md#automatic-headroom) is on, it already turns the level down by your largest boost, so a preamp set above that changes nothing. The preamp then says the level it's held at.

## Tone

Quick controls on top of the EQ curve. The **Reset** button in the section's header appears once you've changed anything, and puts the tone back to the preset's saved settings.

### Bass

Raises or lowers the low end, up to the frequency set below it.

### Bass frequency (Advanced)

Where the bass change fades out. Low values affect only deep rumble, and higher values reach into punch and warmth.

### Bass character (Advanced)

How the added bass behaves over time.

| Option | Effect |
|---|---|
| **Natural** | A plain lift |
| **Punch** | Lets each kick or bass hit through, then eases its tail, so hits stand out |
| **Sustain** | Catches each hit and brings its tail up, so bass sounds fuller and lasts longer |

Punch and Sustain work on the deep bass below about 110 Hz. They need a phone that allows the extra bands of Android's multiband compressor, and they share those bands with the compressor and dynamic filters.

### Vocals

Raises or lowers the range around 2.5 kHz, where voices and many instruments are easiest to pick out.

### Treble

Raises or lowers everything above about 8 kHz.

### Extra bass

Only appears on presets from an earlier version that had a second bass control, so those presets didn't change when the two became one. Set it to zero to remove it.

## Space

Where the sound seems to be. It holds Width, then Crossfeed and Mono, then Studio and Reverb, then the two sync switches.

### Width

**Width** chooses the kind of width the slider below it sets. The choice is saved with the preset, so an app's preset can use its own.

| Kind | How it works | Delay | Needs |
|---|---|---|---|
| **Gentle** | Leans small frequency ranges left and right with the EQ. Subtle, and it can move a centred voice slightly | None | Nothing |
| **Real** | Makes what differs between left and right louder, up to twice as loud, so everything already in stereo spreads out while the centre stays put. Bass stays centred | About 90 ms | Shell. Gentle stands in until shell access is running |
| **Surround** | Your phone's own virtual surround, which tries to move the sound outside your head. The strongest, but it varies by phone and can colour the sound | Depends on the phone | Nothing. If your phone refuses it, Gentle takes over |

The slider under it is labelled **Stereo width** or **Virtual surround**, depending on the kind. Higher values can make vocals feel less centred. None of these track head movement or create real surround channels.

Surround uses an effect Android has deprecated, so a future Android version could remove it.

### Keep video and games in sync

Two switches at the end of the Space section. Unlike the rest of this tab, they apply to every preset.

Real width, Crossfeed, Studio and Reverb through shell access work on the sound **after** an app has played it, which delays it by about 90 ms in a way the app can't see. Music doesn't mind. In a video, though, the sound falls behind the picture, most of all on Bluetooth, which adds its own delay. And a game can't hold its picture back at all, so a shot or a jump sounds late.

| Switch | What it does |
|---|---|
| **Keep video in sync** | Apps that play video, such as YouTube, Netflix and your gallery, skip Width, Crossfeed, Studio and Reverb, and stay in sync |
| **Keep games in sync** | Games skip them too. This covers apps that call themselves games, and sound any app marks as a game's |

Your EQ and everything else still apply to those apps. While Mono is blending, both switches pause, because hearing both sides matters more than sync.

### Crossfeed

**Shell.** On headphones, each ear hears only its own side, so sound panned hard left or right, as in many older recordings from the 1960s, can feel unnatural and tiring. Speakers don't do this, because each ear hears both.

Crossfeed sends some of each side's lower sound to the other ear, a fraction of a millisecond later, as speakers would. Sound in the centre, such as vocals and bass, isn't changed, so the tone stays as it was. Higher values bring the sides further in. At full it matches the strongest setting of bs2b, the crossfeed most players use, and its milder settings sit lower on the slider.

It adds about 90 ms to media. Calls, alarms and notifications are left as they are.

### Mono

**Shell.** Blends left and right, from a little to full mono. It helps

- with only one earbud in,
- if you hear better on one side,
- with recordings that put voices hard left or right.

It's saved with the preset, so an app's preset can turn it on only while that app plays, whether layered or not.

Android's effects work on each channel alone, so no EQ app can mix them as an effect. Eigentone blends media, games and other apps' sound through shell access, as it plays, and leaves calls, alarms and notifications as they are. It adds about 90 ms, so speech in videos can land slightly late. For calls too, turn on **Mono audio** in Android's accessibility settings.

Bypass, turning Eigentone off and the hearing check all turn it off for as long as they last.

If you used an earlier version that switched Android's own Mono audio for full mono, and one left it on, Eigentone turns it off the next time shell access runs, and tells you until then. A **Turn off in Accessibility settings** link appears in that case.

If you use the Shizuku app instead of Eigentone's own pairing, **Allow in Shizuku** and **Open Shizuku** appear here when Shizuku needs your OK.

### Studio

**Shell.** Plays every app's media through an **impulse response**, a recording of how a room or a pair of speakers changes sound.

- A recording of a **room** puts the music in that room.
- A recording of **speakers**, made with a dummy head, makes headphones sound like speakers in front of you, more fully than Crossfeed.

| Control | What it does |
|---|---|
| **Studio** slider (Mix) | At 100% you hear only the impulse response. Lower mixes in the plain sound. The level is matched, so turning it on shouldn't jump in loudness |
| **Impulse response** | Opens the Studio library to choose one |

It adds about 100 ms to media, so video may be slightly out of sync unless you turn on Keep video in sync.

#### The Studio library

Search with words like *hall*, *booth* or *speakers*, or browse the groups.

| Group | What's in it |
|---|---|
| **Speakers** | Two recordings from the University of York's SADIE II database, made with a dummy head listening to a pair of studio speakers, 45 degrees either side. **Speakers in a room** keeps the treated room's reflections. **Speakers, no room** keeps only the sound straight from the speakers. Both are best at 100% on headphones |
| **Real places** | Rooms recorded by MIT's McDermott lab, from an art gallery and a cinema to a forest, a car, a subway train and a small bathroom |
| **Churches** | A Gothic chapel (St Nicholas Chapel at Aachen Cathedral, from three spots) and an Italian church, recorded |
| **Small rooms** | Designed rooms such as a vocal booth, bedroom, home studio, kitchen and bathroom |
| **Medium rooms** | Designed rooms such as a rehearsal room, classroom, jazz club, studio live room, garage and stairwell |
| **Large spaces** | Designed rooms such as a recital hall, opera house, concert hall, sports hall, church, car park, arena and cathedral |
| **Your rooms** | Rooms you've designed and saved |
| **Your files** | Impulse responses you've loaded |

Tap any entry to hear it straight away. Recorded entries show who recorded them and their licence.

#### Load a WAV file

**Load a WAV file…** uses an impulse response of your own. Up to 4 seconds of it is used.

- Mono and stereo files work.
- So do 4-channel true stereo files, and HeSuVi's 14-channel files, of which the front pair of speakers is used.
- A correction filter made in a tool such as Room EQ Wizard works too, at 100%.

Free impulse responses can be found at the OpenAIR library and in HeSuVi's download. Loaded files stay on this phone and any preset can use them.

#### Design a room

Builds a room from settings, with two speakers in front of you in a box-shaped room. Start from a designed room and tap **Adjust this room**, or choose **Design a room**.

| Setting | What it changes |
|---|---|
| **Size** | The room's longest side, in metres |
| **Reverb time** | How long a sound takes to die away, in seconds |
| **Brightness** | How hard the surfaces are. Soft ones take the highs out of the echo |
| **Distance to speakers** | Moves you away from the speakers, so you hear more room and less speaker |
| **Speaker spread** | The angle between the speakers |

Each change is heard once you let go of the slider. **Save as my room** keeps it under Your rooms.

### Reverb

Adds the echo of a room. Choose **Off**, **Small room**, **Medium room**, **Large room**, **Medium hall**, **Large hall** or **Plate** (the bright, dense echo of a studio reverb plate).

Where it reaches depends on shell access.

- **With shell access running**, it reaches every app's media, through the same capture as Real width and crossfeed, which adds about 90 ms.
- **Without it**, Android only allows reverb on apps that announce their audio to equaliser apps. The section says which apps it reaches.

The EQ still applies to everything either way. Bypass turns reverb off.

#### Reverb amount

How loud the room's echo is against the music, up to as loud as the music itself at 100%. Too much can sound distant or muddy. Keep the [limiter](06-settings.md#limiter) on to hold peaks, and use as little as you enjoy.

## Clarity

Turns a range of frequencies down **only while it's too loud**, so the rest of the time your sound is untouched. A normal EQ cut would dull it all the time.

| Control | What it does |
|---|---|
| **Harshness tamer** | Holds back sharp treble around 4 to 9 kHz, such as sibilance (harsh *s* sounds) and cymbals, when it gets loud. Too much can make music sound dull, so use as little as helps |
| **Boom tamer** | Holds back deep bass below about 110 Hz when it surges, so heavy tracks stay under control without thinning out the rest |

When the compressor is on too, each tamer tightens the compressor's matching band by its amount instead of replacing it. Both follow the preamp, so changing the preamp or automatic headroom doesn't change how hard they work.

## Compressor

A **multiband compressor** brings loud and quiet parts closer together, separately for bass, mids and treble. It's saved with each preset. Start from a style and adjust by ear.

| Style | Character |
|---|---|
| **Gentle** | The same light setting on all three bands (2 : 1 from −24 dB) |
| **Punchy** | Firmest on the bass (3 : 1) and lightest on the treble (2 : 1), with a slower attack that lets drum hits through |
| **Clear speech** | Holds the bass down hard (4 : 1 from −30 dB) and lifts the mids where voices sit, all with a fast attack, so speech stays forward and even. For podcasts and audiobooks |

While [night mode](06-settings.md#night-mode) is on, it takes over from the compressor. The compressor in turn replaces the [volume leveller](06-settings.md#volume-leveller) while it's on.

### Band settings (Advanced)

Choose **Every band** to set all three together, or pick one band. With Advanced controls off, these show once a band has been changed by hand.

| Setting | What it does |
|---|---|
| **Compress this band** | Turn off to leave this range untouched |
| **Threshold** | Anything louder than this gets turned down. Lower values compress more of the music. The phone's volume doesn't change it, because it comes before the volume control. It's measured against the music before the preamp, so changing the preamp or automatic headroom doesn't change how hard it works |
| **Ratio** | How strongly levels above the threshold are turned down. At 4 : 1, going 4 dB over the threshold comes out only 1 dB over. Around 2 : 1 is subtle |
| **Makeup** | Turns the band back up afterwards, to make up for the level compression took away |
| **Attack** | How quickly it reacts once a sound crosses the threshold. Slower values let the start of drum hits through, which keeps them punchy |
| **Release** | How quickly it lets go afterwards. Very short values can make the sound flutter, and long values make it steadier |
| **Knee** | How gradually compression starts around the threshold. Higher values are smoother and less noticeable |
| **Crossover** | Where one band ends and the next begins. By default bass ends at 200 Hz and treble starts at 2.5 kHz |

[← Equaliser tab](02-equaliser.md) · [Guide contents](README.md) · [Next: Presets tab →](04-presets.md)
