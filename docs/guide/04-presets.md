# 4. Presets tab

[← Effects tab](03-effects.md) · [Guide contents](README.md) · [Next: Device tab →](05-device-tab.md)

**On this page:** [What a preset holds](#what-a-preset-holds) · [Your presets](#your-presets) · [Favourites](#favourites) · [Per-app presets](#per-app-presets) · [This preset](#this-preset) · [Sharing](#sharing) · [Compare presets](#compare-presets) · [Files and backup](#files-and-backup)

## What a preset holds

A preset is a whole sound. It holds

- the graphic EQ faders and the parametric filters,
- the headphone correction or imported curve it was made from, and its target,
- tone (bass, vocals, treble, bass frequency and character),
- preset strength and preamp,
- Space (width and its kind, crossfeed, mono, Studio, reverb),
- Clarity and the compressor.

Settings that apply whatever preset is in use, such as night mode, the limiter and balance, aren't part of a preset. See [Settings](06-settings.md).

## Your presets

**Search presets** at the top finds a preset by name.

The list has these groups, in order.

| Group | What's in it |
|---|---|
| **Your presets** | Presets you've saved. The one in use is ticked |
| Your folders | Any folder you've put presets in, each as its own group |
| **General** | Built-in starting points. **Flat** (no EQ), **Warm bass**, **Clear vocals**, **Bright air**, **V-shape** and **Phone speaker** |

Built-in presets can't be deleted or changed, but you can save your edits to one as a new preset.

Each of your presets has three buttons.

| Button | What it does |
|---|---|
| **☆** | Adds it to [favourites](#favourites), or removes it |
| **✎ Edit** | Rename it, put it in a folder (optional), or **Duplicate** it as a copy to change |
| **🗑 Delete** | Deletes it. A message offers **Undo** |

Tap a preset's name to switch to it. A preset with unsaved changes is marked as edited.

### Saving changes

Changing a preset shows **Save** and **Discard** at the bottom of the screen.

- **Update** writes your edits into your own preset.
- **Save as new** keeps the original and saves a copy. A built-in preset can only be saved as new.
- **Discard** (or **Discard edits**) puts the preset back as it was saved.

Edits are kept when you switch to another preset and back, until the app closes, so you can compare first.

## Favourites

Star the presets you switch between. The notification's and widget's **Next preset** button moves through your starred presets, or through all of them if none are starred. Favourites are also listed first.

## Per-app presets

Shown with Advanced controls on, or once an app has a preset.

Loads a preset when a chosen app starts playing, such as one sound for Spotify and another for YouTube.

**Needs notification access.** Android only reveals which app is playing to apps with notification access. Eigentone ignores your notifications, only checks the playing app, and that stays on your phone. If Eigentone was installed from a file, Android treats this as a restricted setting, and the section shows the [two steps](01-getting-started.md#see-whats-playing) to allow it.

### Setting one up

1. Tap **Allow per-app presets** if you haven't yet.
2. Tap **Add an app**. Apps played since Eigentone started come first, under **Played lately**, then every app on the phone. The app doesn't need to be playing.
3. Choose the preset it plays with. The sound you're hearing now doesn't change, unless that app is the one playing.

Each app you've set up is listed with its preset, and whether it's added to your device's preset or used in place of it. The one playing now is lit. Tap an app to choose another preset. **Clear** removes one. If its preset was deleted, it says so.

### When presets meet

With layering off, an app's preset replaces your device's while it plays. When an app without a preset of its own starts playing, your device's preset (from [automatic preset](05-device-tab.md#automatic-preset)) comes back, or the preset you had before if the device has none. If you've picked another preset meanwhile, that stays. Connecting headphones loads the output's preset.

### Layer over the device's preset

| Setting | Effect |
|---|---|
| **On** | An app's preset is added on top of your headphones' or speaker's preset while that app plays. You can tune one app without losing your headphones' own sound |
| **Off** | An app's preset replaces the device's preset while that app plays |

Only the app preset's EQ and level are added. Its compressor, width, reverb and clarity aren't. Mono is the exception, so an app's preset can turn mono on while it plays, layered or not.

### When both presets overlap

Only matters where both presets boost the same sound, or both cut it. Where one boosts and the other cuts, they simply cancel out.

| Method | How it combines |
|---|---|
| **Add** | Counts both in full, like two equalisers in a row |
| **Softened** | Counts the smaller change at half |
| **Larger** | Counts only the bigger change, so two bass boosts never add up to more than either one |

## This preset

### Save as new

Saves the current sound as a new preset of your own, with its filters, graphic EQ, tone, surround, compressor and preamp.

## Sharing

### Share this sound

Creates a **text code** holding this whole sound, which you can send to someone in any messaging app. It holds EQ settings only, and nothing about you.

### Add a shared sound

Paste a code someone shared with you. It's added as a new preset, and your others are kept. Codes from before version 0.34.0 no longer work.

## Compare presets

### Compare two sounds

Switch instantly between two presets, or a preset and your current sound, at about the same loudness, so a louder one doesn't win just for being louder. Nothing changes unless you choose one.

**Blind comparison** hides which sound is which until you've chosen, in a random order, so a name can't sway you. Your choice is revealed at the end.

### Compare curves

Draws two presets' curves together, the first solid and the second dashed, and describes in words where the first differs from the second. It opens on the last two you chose.

| Range | Frequencies | What you hear there |
|---|---|---|
| Deep bass | 20 to 60 Hz | Rumble you feel more than hear |
| Bass | 60 to 250 Hz | Kick drums and bass lines |
| Lower mids | 250 to 500 Hz | Warmth, or muddiness if there's too much |
| Midrange | 500 Hz to 2 kHz | The body of voices and instruments |
| Presence | 2 to 5 kHz | Where voices sound forward and clear |
| Treble | 5 to 10 kHz | Cymbals and detail |
| Air | Above 10 kHz | Sparkle and space |

It's a picture of the curves, not a measurement of what you hear, so try both with Compare two sounds to decide.

## Files and backup

### Import EQ file

Adds a preset from an **AutoEq** or **Equalizer APO** file, in ParametricEQ or GraphicEQ format. A GraphicEQ file keeps every point, with no rounding to faders. This is how to bring in a correction from the AutoEq website or another app.

### Export EQ file

Saves this preset's sound as a **GraphicEQ** text file, which AutoEq-compatible apps and Equalizer APO can read. Surround, Space effects and settings outside the preset aren't included.

### Export filters file

Saves this preset's filters as a **ParametricEQ** text file, for AutoEq-compatible apps and Equalizer APO. It only works for presets made of filters, because faders and imported curves can't be written that way. Use Export EQ file for those.

### Back up presets

Saves to a file your presets, your shapes, which preset each output and app uses, favourites, ear corrections and hearing checks. Settings that aren't part of a preset, such as balance and night mode, aren't included.

Back up before uninstalling, switching between a release and your own build, or moving to a new phone.

### Restore presets

Adds presets, your shapes, per-app choices, ear correction and hearing checks from a backup file. Anything with the same identity is replaced, and everything else is kept, so restoring never deletes a preset you've made since.

[← Effects tab](03-effects.md) · [Guide contents](README.md) · [Next: Device tab →](05-device-tab.md)
