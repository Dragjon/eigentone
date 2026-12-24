# Features

[← Back to the README](../README.md)

Everything Eigentone does, grouped by what you'd use it for. For every setting explained in full, screen by screen, see the [user guide](guide/README.md).

> [!TIP]
> Most of this is tucked away until you want it. With **Advanced controls** off, the app shows the essentials, and anything you've changed always stays in view. Switch it on under Settings → Controls to see every control.

**On this page:** [Shape the sound](#shape-the-sound) · [Fit it to you](#fit-it-to-your-headphones-and-your-ears) · [Find problems by ear](#find-problems-by-ear) · [Volume and hearing safety](#volume-and-hearing-safety) · [Dynamics and space](#dynamics-and-space) · [Shell access](#shell-access) · [Presets and automation](#presets-and-automation) · [Using the app](#using-the-app)

<p align="center">
  <img src="../fastlane/metadata/android/en-US/images/phoneScreenshots/01-equaliser-0.46.0.png" width="30%" alt="Equaliser tab: the EQ curve over the live spectrum, and the graphic EQ faders">
  <img src="../fastlane/metadata/android/en-US/images/phoneScreenshots/04-effects-0.46.0.png" width="30%" alt="Effects tab: crossfeed, mono and Studio, through shell access">
  <img src="../fastlane/metadata/android/en-US/images/phoneScreenshots/06-earbuds-0.46.0.png" width="30%" alt="Earbuds tab: headphone correction and the preset that loads automatically">
</p>

## Shape the sound

| Feature | What it does |
|---|---|
| **Graphic EQ** | 10, 15 or 31 faders. Drag them one at a time, or draw a whole curve in one sweep. The faders show the whole sound, the preset's own curve plus your change, so each one reads the real dB at its band. |
| **Parametric EQ** | Up to 20 filters: bell, low and high shelf, tilt, notch, band pass, and high and low pass with a slope from 6 to 48 dB per octave. Each filter can shape both channels or just the left or right. |
| **Dynamic filters** | Bells and shelves can turn their range down only while it gets loud, like a compressor for just that part of the sound. |
| **Shape library** | 350 curves, searchable by genre, instrument, situation or problem. Some are worked out from published research, and say so. Hear each on your music before keeping it, and layer them. |
| **Your own shapes** | Type in a curve from any other app's EQ. |
| **Tone** | Bass, vocals and treble, with a bass frequency and character (natural, punch or sustain). |
| **EQ files** | Import ParametricEQ and GraphicEQ files, and export any sound as a 127-point GraphicEQ file. Imported GraphicEQ curves keep every point rather than being rounded to faders. |

## Fit it to your headphones and your ears

| Feature | What it does |
|---|---|
| **Headphone correction** | From AutoEq's published measurements, with a strength control. Eigentone offers one when headphones connect. |
| **Compare measurements** | Hear different reviewers' measurements of your headphones, and keep the one you prefer. |
| **Correction tuner** | Use less of a correction, or add some bass or treble back. |
| **Headphone targets** | Move a correction to Harman, more or less bass, no bass lift, or the diffuse-field reference, worked out from what that correction actually aims for. |
| **Hearing check** | Builds a gentle curve for how you hear, with a separate EQ for each ear if they differ, saved per pair of headphones. |
| **Find my sound** | A guided A/B listening test that narrows down bass, vocals, treble and space. The result has to beat your current sound before you keep it. |
| **Refine my sound** | Fine-tunes your current sound by asking which of two versions you prefer, and stops once it's sure. |
| **Compare two sounds** | Switch instantly between two presets at matched loudness, with an optional blind test. |
| **Compare curves** | Draw two presets on one graph, and read in plain words where they differ. |

> [!NOTE]
> The hearing check isn't a medical test. It only measures differences between frequencies and ears, relative to your phone's volume.

## Find problems by ear

| Feature | What it does |
|---|---|
| **Find peaks for me** | A guided listening test that finds peaks and dips in your headphones, or any speaker including the phone's own, and suggests narrow filters to fix them. |
| **Frequency sweep** | A climbing tone that lets you mark peaks and dips by ear, and turns them into narrow filters. |
| **Measure a speaker** | For a Bluetooth speaker or a car: tones played and heard from three spots where you sit become a gentle correction that loads whenever it connects. Each tone covers a third of an octave, as a real-time analyser reads it, so one peak or null can't throw it off. The correction aims for the balance listeners prefer there rather than a flat line: a car keeps more bass, a room a little more. A USB measurement microphone is used when one is plugged in. |

## Volume and hearing safety

| Feature | What it does |
|---|---|
| **Volume in 1% steps** | A volume slider at the top of the strip's drawer, on every tab. Android's steps are about 7% apart, so Eigentone turns the sound down by the rest between them. The phone's buttons still move by Android's steps. |
| **Safe volume** | For headphones and earbuds: about how loud the sound is at your ears, in dBA, and how long a week that's safe, by the WHO's safe listening standard. It's worked out from the phone's volume, how loud your headphones get and what Eigentone's sound adds, with a chart of which ranges of sound raise the level most, with and without Eigentone. |
| **Live level** | Safe volume's graph draws the music's level as it plays, from the live analyser or its own switch, so it works with the spectrum off. |
| **Your headphones' level** | Nearly 400 wired models from their makers' figures, found from your correction preset or picked by hand, and volume-limited children's headphones. Adjust the estimate if you know your headphones play louder or quieter. |

## Dynamics and space

| Feature | What it does |
|---|---|
| **Clarity** | A dynamic EQ, with a harshness tamer and a boom tamer that only act while those ranges get loud. Beside the compressor they tighten its band by their amount. |
| **Multiband compressor** | Free, fully adjustable and saved per preset, with three bands, adjustable crossovers, a live response curve and starting styles. An All tab sets a setting on every band at once. Thresholds follow the preamp, so automatic headroom never changes how hard it works. |
| **Volume leveller** | Slowly evens out loud and quiet passages, which helps when apps and tracks differ in level. |
| **Night mode** | Keeps loud moments down for quiet listening, on a schedule if you like. |
| **Quiet listening** | Equal-loudness compensation from the ISO 226 contours, which adds back the bass and treble you stop hearing at low volume, with a usual volume per pair of headphones. |
| **Limiter** | Catches peaks before they clip, with adjustable timing under Advanced controls. |
| **Stereo** | Balance, kept for each device, stereo width and virtual surround. With shell access, real width, crossfeed and mono too. |
| **Reverb** | Small, medium and large rooms, medium and large halls, and a plate. Every app with shell access, otherwise apps that announce their audio. |

## Shell access

Android only lets an EQ app shape each channel on its own. Shell access gives Eigentone the access Android's own developer tools have, through wireless debugging on the phone itself, with no root and no computer, so it can work on every app's sound as it plays. It's set up once and keeps working with wireless debugging off. The Shizuku app works too.

| Feature | What it does |
|---|---|
| **Mono** | Blends left and right, from a little to full mono, saved with each preset. Calls, alarms and notifications are left as they are. |
| **Real stereo width** | Widens everything already in stereo by mixing the channels, keeping the bass centred. |
| **Crossfeed** | Sends some of each side's lower sound to the other ear, as speakers would, at the strengths bs2b uses. |
| **Studio** | Plays every app through an impulse response. Two studio speaker setups recorded with a dummy head (SADIE II), 31 everyday places recorded by MIT, a Gothic chapel, your own WAV files including HeSuVi's, or a room you design from its size, reverb time and brightness. |
| **App volumes** | A volume for each app, from muted to twice as loud, and **Even out apps**, which learns how loud each plays and brings them together. |
| **Bluetooth codec** | The codec playing and LDAC's live bitrate, a codec and LDAC quality kept per pair of headphones, and a quiet warning with a fix when the sound keeps breaking up. |
| **In sync** | These effects add about 200 ms, so apps that play video and games can skip them while the EQ still applies. |
| **Handy extras** | Finer volume readings on phones that keep finer steps, and every permission Eigentone asks for, allowed in one tap. |

## Presets and automation

| Feature | What it does |
|---|---|
| **Automatic presets** | Load a preset per output, per earbud noise mode and per app. |
| **Leave an app alone** | Choose apps that play as if Eigentone were off, such as one with its own equaliser. The EQ steps aside while one plays, and comes back after. |
| **Layered app presets** | An app's preset can be added on top of your device's preset instead of replacing it, so you can tune one app without losing your headphones' own sound. Where both change the same sound, choose Add, Softened or Larger. |
| **A tab for what's playing** | Named and drawn for it: Phone, Headphones, Earbuds, Speaker or Car, with an animation when the device changes. Its page offers what suits that device. |
| **Preset search and folders** | Find and organise your presets, with starred favourites listed first. |
| **Shortcuts** | App icon shortcuts to your favourite presets, a Quick Settings tile and a home-screen widget. |
| **The strip** | A frosted bar under the top bar names the output and the app playing, with an icon for each effect. Tap it to open a drawer with the volume and every effect, each leading to its setting. |
| **Notification** | Names the device and lists the apps whose sound Eigentone is shaping. |
| **Share codes and backups** | Send a preset as a short code, or back up your presets to a file. |

## Using the app

| Feature | What it does |
|---|---|
| **Simple by default** | A short welcome and a tour of the main screen for new users, and an Advanced controls switch that shows every setting. |
| **Undo and redo** | For every edit. Changes that act at once offer Undo, and then Redo, in a message. |
| **Save or discard** | A bar says what changed in the preset, or in the device tab's settings, and keeps or drops it. |
| **Live spectrum and level meter** | What's playing, drawn behind the EQ curve, and a meter that turns red when your settings could push peaks past full scale. |
| **Clip warning** | Says when settings could clip, worked out from the worst case. |
| **Themes and colour** | Light and dark, following your phone by default. Material You colours on every Android version: your wallpaper's from Android 12, a swatch, or any hue you pick. |
| **Accessibility** | Larger text, higher contrast, vibration on or off, and messages that stay on screen longer. |
