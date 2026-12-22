# 1. Getting started

[← Guide contents](README.md) · [Next: Equaliser tab →](02-equaliser.md)

**On this page:** [What you need](#what-you-need) · [Installing](#installing) · [The welcome](#the-welcome) · [Permissions](#permissions) · [Keeping it running](#keeping-it-running) · [The main screen](#the-main-screen) · [Saving and discarding changes](#saving-and-discarding-changes) · [Outside the app](#outside-the-app) · [Updating](#updating)

## What you need

| | |
|---|---|
| Android | 11 or newer |
| Root | Not needed |
| Account | None. Nothing about you is sent anywhere |
| Internet | Only for searching headphone corrections. Everything else works offline |
| Wi-Fi | Only for setting up [shell access](07-shell-access.md), which is optional |

## Installing

1. On your phone, open [Releases](https://github.com/Dragjon/eigentone/releases) and download the newest `Eigentone-<version>.apk`.
2. Open the downloaded file. If Android asks, allow your browser or file manager to install apps. This permission only applies to the app you installed from, and you can turn it off again afterwards.
3. Open Eigentone. The welcome starts by itself.

If you'd rather install from a computer, see [Installing and updating](../INSTALL.md).

> [!NOTE]
> Because Eigentone is installed from a file rather than a store, Android 13 and newer treat a couple of its permissions as **restricted settings**. This only matters for [seeing which app is playing](#see-whats-playing), and Eigentone walks you through it when you get there.

## The welcome

The welcome takes about a minute. Every step can be skipped, and you can run it again from **Settings → Help and reset → Show the welcome again** without losing anything you've set. Swipe or tap **Next** to move between steps. **Skip** ends the welcome.

### 1. Welcome to Eigentone

A summary of what the app does. Tap **Get started**.

### 2. Turn it on

Tap **Turn on Eigentone**. Android asks to let Eigentone show notifications. Allow it, because Android requires a notification while any app works in the background, and Eigentone's notification also gives you quick controls (see [The notification](#the-notification)).

Two optional rows sit under the switch.

#### Keep it running when locked

Android's battery optimisation can stop Eigentone in the background, so the EQ cuts out when the screen is off. Tap **Allow background use** and confirm. This doesn't make Eigentone use more battery. It only stops Android from closing it. Phones from Xiaomi, Oppo, Vivo, Huawei and some others have their own battery managers as well, which are covered in [Troubleshooting](08-troubleshooting.md#the-eq-stops-when-the-screen-is-off).

#### See what's playing

With notification access, the status bar inside the app names the app playing, and each app can have its [own preset](04-presets.md#per-app-presets). Eigentone ignores your notifications themselves. Android just happens to list this permission under notification access, because it's the only way an app can learn which app is playing. Everything else works without it.

If Eigentone was installed from a file, Android blocks this access and only says it's a restricted setting. Eigentone then shows two steps instead of the **Allow access** button.

1. **Allow restricted settings.** Opens Eigentone's App info. On most phones the option is under **⋮** at the top right. On Xiaomi phones it's at the bottom of App info. If App info doesn't offer it yet, try step 2 once, then come back to step 1, as some phones only show it after you've been refused once.
2. **Turn Eigentone on.** Opens notification access, where you switch Eigentone on.

### 3. Your headphones

If headphones are connected, Eigentone suggests a **correction** for them. A correction evens out your headphones' own peaks and dips, from published measurements by [AutoEq](https://github.com/jaakkopasanen/AutoEq). Tap **Find a correction** to search for your model.

After a correction, **Adjust bass and treble** lets you try the bass lift most people prefer and hear it against the correction alone. Corrections aim for neutral, and most people like a little more bass than that.

If nothing is connected, connect your headphones first, or do this later on the device tab.

### 4. Find your sound

A two-minute listening test that builds a preset from your answers. Play a song you know well before you start. You hear two versions at a time and pick the one you like more. It's optional and is also on the device tab under [Listening tools](05-device-tab.md#listening-tools).

### 5. How hands-on?

| Choice | What you see |
|---|---|
| **Simple** (recommended) | What most people need. Anything you change stays in view |
| **Advanced controls** | Every control, including the parametric EQ, each compressor band and the limiter's timing |

You can change this any time under **Settings → Controls**.

### 6. Do more with shell access

Optional, and only for people who want the extras. Android keeps a few things for itself and its developer tools, such as mixing left and right. Pairing Eigentone once through wireless debugging lets it do them too, without root. [Shell access](07-shell-access.md) has the full story. You can set it up later from **Settings → Shell access**.

After the welcome, a short **tour** of the main screen starts by itself, and you can close it at any time. It takes about 30 seconds and changes nothing.

## Permissions

Eigentone asks for each permission only when you use something that needs it. [Privacy](../PRIVACY.md) lists them all.

| Permission | Asked when | Why |
|---|---|---|
| Notifications | Turning Eigentone on | Android requires one while it runs, and it holds quick controls |
| Microphone | Turning on the spectrum analyser, level measuring, or measuring a speaker | Android only lets apps read the phone's output levels through a tool it keeps behind this permission. Eigentone never records. Measuring a speaker or car does use the microphone, and reads only the level of each test tone |
| Notification access | Allowing "See what's playing" or per-app presets | The only way Android reveals which app is playing |
| Background use | During the welcome, or Settings → Engine | Stops battery optimisation from closing Eigentone |
| Internet | Never asked, Android grants it | Only for searching AutoEq's headphone corrections and opening links |

Eigentone needs no Bluetooth permission. It learns your headphones' name from Android's list of audio outputs.

With shell access running, **Settings → Shell access → Allow everything Eigentone uses** grants the notification, notification access and background use in one tap, instead of one screen each. The microphone is still asked for when needed. You can turn any of them off again afterwards in Android's settings.

## Keeping it running

Eigentone keeps running in the background until you turn it off. These keep it that way.

- Allow background use (Settings → Engine → **Allow background use**).
- Turn on **Start automatically** (Settings → Engine), so the EQ comes back after a phone restart or an app update, if it was on before.
- On phones with their own battery manager, see [Troubleshooting](08-troubleshooting.md#the-eq-stops-when-the-screen-is-off).

## The main screen

The main screen, from top to bottom.

### The header

| Part | What it does |
|---|---|
| **Eigentone** and the preset name | Tap the preset name, or the ▾ beside it, to switch preset. The one in use, your favourites and your own presets come first |
| **Bypass** | Removes the EQ and effects for a moment so you can hear the difference. With level-matched bypass on (the default), it stays at about the same loudness, so the comparison is fair. It doesn't change your settings |
| **Power switch** | Turns Eigentone on or off. A small shell icon appears in it while shell access is running |
| **⚙** | Opens Settings. Tap it again to go back |

### The status strip

The rounded strip under the header shows what you're listening on (such as *soundcore Liberty 5*), which app is playing (with notification access), small icons for each effect that's on, and a tiny live spectrum.

Tap the strip, or its **⌄**, to open the **drawer**.

- **Volume slider** in 1% steps, finer than the phone's own buttons on phones that keep finer steps.
- A row for **each effect that's on**, such as Studio, Quiet listening or the compressor, with what it's set to. Tap a row to go straight to that setting.
- **Everything else is off** lists the effects not in use. Tap it to open the [audio chain](06-settings.md#audio-chain), which shows every stage the sound passes through.

When something needs your attention, the strip says so in place of the effects, for example **Shell stopped** when shell access has stopped and some effects are waiting for it. Tap it to fix it.

### The four tabs

| Tab | What it's for |
|---|---|
| **Equaliser** | Shape the frequency curve with faders or filters. [Page 2](02-equaliser.md) |
| **Effects** | Tone, space, clarity and the compressor. [Page 3](03-effects.md) |
| **Presets** | Your saved sounds, and tools for sharing, comparing and backing them up. [Page 4](04-presets.md) |
| **Device tab** | Named after what's playing, such as **Earbuds**, **Headphones**, **Phone** or **Speaker**. Fits the sound to that output and to your ears. [Page 5](05-device-tab.md) |

Settings, behind ⚙, holds what applies to every preset. [Page 6](06-settings.md)

## Saving and discarding changes

When you change anything that belongs to a preset, a bar appears at the bottom of the screen with **Save** and **Discard**.

- **Save** (or **Update** for your own preset) writes the changes into the preset. For a built-in preset such as Flat, saving creates a new preset of your own.
- **Discard** puts the preset back as it was saved.

Edits are kept if you switch to another preset and back, until the app closes, so you can compare without losing them. Settings that apply to every preset save as you change them, with no bar.

Removing things, such as deleting a preset, shows a message at the bottom with **Undo**. Turn on **Longer messages** in Settings → Accessibility if they go too fast.

## Outside the app

### The notification

While Eigentone runs, its notification shows the preset in use and which apps it's working on. It has two buttons.

| Button | What it does |
|---|---|
| **Next preset** | Moves to the next of your [favourite](04-presets.md#favourites) presets, or through all presets if none are starred |
| **Turn off** | Turns Eigentone off |

### Quick settings tile

Pull down the quick settings panel, tap the pencil to edit it, and drag **Eigentone** in. The tile turns Eigentone on and off.

### Home screen widget

Long-press your home screen, choose Widgets, and add **Eigentone**. It shows the current preset, with power, **Bypass** and **Next** buttons.

### Preset shortcuts

Press and hold Eigentone's app icon to see shortcuts to your presets. Tapping one switches to it without opening the app. You can drag a shortcut onto the home screen to pin it there.

### The app icon's colour

The app icon follows the colour swatch you pick in Settings → Appearance, in one of eight colours. Your launcher may take a moment to update it.

### Opening Eigentone from a music app

Music apps with an **Equaliser** button in their settings (such as many offline players) open Eigentone directly, because Eigentone registers as the phone's equaliser panel.

## Updating

Install a newer APK over the old one. Your presets and settings are kept. Releases are signed with the same key, so Android accepts each as an update. A copy you built yourself is signed differently and can't update a release, or the other way round, so [back up](04-presets.md#back-up-presets) first if you switch. What changed in each version is in the [changelog](../../CHANGELOG.md).

After an update, shell access needs a moment to start again. On Wi-Fi Eigentone does this by itself. See [Shell access](07-shell-access.md#after-a-restart-or-an-update).

[← Guide contents](README.md) · [Next: Equaliser tab →](02-equaliser.md)
