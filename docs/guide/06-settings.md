# 6. Settings

[← Device tab](05-device-tab.md) · [Guide contents](README.md) · [Next: Shell access →](07-shell-access.md)

**On this page:** [Volume](#volume) · [Level](#level) · [Audio chain](#audio-chain) · [App volume](#app-volume) · [Leave alone](#leave-alone) · [Video and games](#video-and-games) · [Appearance](#appearance) · [Accessibility](#accessibility) · [Controls](#controls) · [Shell access](#shell-access) · [Engine](#engine) · [Help and reset](#help-and-reset) · [Troubleshooting](#troubleshooting) · [Status](#status-advanced) · [Open source](#open-source)

Open Settings with **⚙** at the top right, and tap it again to go back. The header shows the version you're running, such as *Eigentone 0.47.0*.

Settings here apply **whatever preset is in use**, unlike the Equaliser and Effects tabs, which change the preset itself. They save as you change them. They're grouped under **Sound**, **Apps**, **Look and feel**, **Setup** and **Help**, and each section folds closed with a summary of what's on.

# Sound

## Volume

### Night mode

Brings quiet and loud parts closer together, so you can hear details at low volume without sudden loud moments. Good for films at night or listening in bed. High values can make music sound flatter.

Night mode keeps the overall level of typical music the same whatever the preamp or headroom, so turning it on lifts quiet parts and holds loud ones rather than making everything louder. While it's on, it takes over from a preset's [compressor](03-effects.md#compressor).

### Volume leveller

Slowly evens out loud and quiet passages, which helps when apps and tracks differ in level. Higher values sound flatter. Night mode and the compressor take priority while they're on, and the section says when the leveller is waiting for them.

### Night mode schedule

Turns night mode on at the times you choose.

| Setting | What it does |
|---|---|
| **Starts at** | The time night mode turns on |
| **Ends at** | The time it turns off. It can be after midnight |
| **Scheduled strength** | How strong night mode is during those hours |

It only works while Eigentone is running, and it won't lower a stronger night mode you've set by hand. If the start and end are the same, it says so, as night mode would never turn on.

## Level

### Automatic headroom

Boosting can push audio past its maximum and cause **clipping**, a harsh crackle. This turns the level down by your largest boost so that can't happen, so the sound may get quieter as you add EQ. The section shows the level going into the EQ. Turn the phone's volume up to make up for it.

With it on, the [preamp](03-effects.md#preamp) can't raise the level above what headroom allows, and says the level it's held at.

### Limiter

A safety net that holds back sudden peaks so they don't distort. It rarely needs turning off. Reverb and big boosts rely on it.

| Setting | What it does |
|---|---|
| **Limiter threshold** | Where it starts working. Keep it near −1 dB. Much lower values make loud parts quieter and flatter |
| **Attack** (Advanced) | How fast it catches a peak. Shorter catches more of it. Longer lets the very start of a hit through, which sounds more natural but can let a little over |
| **Release** (Advanced) | How fast it lets go after a peak. Short release keeps the level up but can make the sound pump. Long release is smoother |
| **Ratio** (Advanced) | How firmly peaks are held at the threshold. 50 : 1 is a hard wall, and lower values let peaks go a little over |
| **Post-gain** (Advanced) | Turns the level back up after limiting, to make up for a lower threshold. It's capped so the loudest peaks stay at or below full scale, so it can't clip |

### Level-matched bypass

Louder usually sounds better, which makes comparisons unfair. This keeps **Bypass** at about the same loudness as your sound, so you're comparing tone, not volume. The match is an estimate. Shown with Advanced controls on, or when it's off.

## Audio chain

A map of the path your sound takes, from the app to your ears, with each stage's state.

| Stage | What it shows |
|---|---|
| **Apps playing** | Which apps are playing now |
| **Each app** | App volumes, Even out apps, apps left alone and per-app presets, and which app is left alone or whose preset is layering now |
| **Before mixing** | The shell access stage, with Mono, Stereo width, Crossfeed, Studio and Reverb, and whether video apps and games skip them |
| **Level in** | The input level, balance, and whether automatic headroom is making room for boosts |
| **EQ curve** | The preset, headphone correction, tone, ear correction and quiet listening |
| **Dynamics** | Night mode (and its schedule), the compressor, the leveller, Clarity, Bass character and the limiter, with which one is in charge |
| **Phone's effects** | The phone's own virtual surround, when used |

Each stage says **Running**, **Set, but waiting** (such as *Waiting for shell access* or *Waiting for an app to play*), **Off**, or why it **didn't start**. When Eigentone is off, Bypass is on, or an app is being [left alone](#leave-alone), the chain says so, as the sound then goes straight to the output.

This is the fastest way to answer "why isn't this effect doing anything?".

# Apps

## App volume

**Needs [shell access](07-shell-access.md).**

### Even out apps

Some apps play much louder than others, such as a game against a podcast. This learns how loud each app usually plays, from its own sound while it plays, and turns each one up or down so they meet in the middle.

- It learns slowly, over minutes of listening, so a quiet song or a loud scene doesn't move it.
- An app only changes once it's been heard for 2 minutes, and changes are eased in a little at a time.
- It needs at least two apps to compare.
- It goes no further than 15 dB down or 6 dB up.

Each app is listed as **Learning**, **As it is**, or with the change it's getting, such as *−4.5 dB*. Apps you've set by hand below keep your setting.

Tap an app's delete button to choose.

| Choice | Effect |
|---|---|
| **Forget** | Learns its loudness again from the start |
| **Leave out** | Also keeps it at its own volume from now on. It's listed as **Left out**, and you can bring it back |

It reads apps' levels through shell access only while something plays.

### Each app's volume

**Add an app** and set how loud it plays, from **Muted** to twice its own volume, so a loud app can be turned down or a quiet one up against the rest.

- **Turned down**, Android lowers the app's sound itself, the way it lowers music for a notification.
- **Turned up**, a loudness effect raises that app's sound alone, with a limiter that holds the loudest moments back rather than letting them distort.

Neither adds delay or records anything. Some games play through a low-latency route that effects can't reach, so they can be turned down but not up.

Apps not added play as usual. **Remove** hands an app back its own volume, as does turning Eigentone off.

## Leave alone

Apps that play as if Eigentone were off, such as one with its own equaliser, or a game. While one plays, your EQ, headphone correction and effects step aside, whichever preset is in use. They come back when another app plays, or 10 seconds after it stops.

**Needs notification access or [shell access](07-shell-access.md)**, so Eigentone knows which app is playing. Most games don't tell Android what they're playing, so they're only noticed with shell access.

Tap **Leave an app alone** and choose it. The app playing now is offered first. While it plays, the strip at the top, the notification and the audio chain say it's left alone. Its delete button takes it off the list.

- **Anything else playing at the same time goes without the EQ too**, because Android mixes every app's sound together before the EQ.
- **It can get louder**, as the room your EQ keeps for its boosts isn't needed.
- **Balance stays**, and so does an [app volume](#app-volume) you've set. Even out apps leaves it out.
- **Width, Crossfeed, Studio, Reverb and Mono skip it**, so it has no added delay.
- **A [per-app preset](04-presets.md#per-app-presets) isn't used** while the app is on this list.
- Listening tests and comparisons still play while it's open, so you can hear them.

# Look and feel

## Video and games

Three settings in Settings, under Apps, all about delay. They apply to every preset.

Real width, Crossfeed, Studio and Reverb through shell access work on the sound **after** an app has played it, which delays it by about 200 ms in a way the app can't see. While any of your presets uses one of them, media goes this way all the time, even on a preset that doesn't, so switching between presets never breaks up. Music doesn't mind. In a video, though, the sound falls behind the picture, most of all on Bluetooth, which adds its own delay. And a game can't hold its picture back at all, so a shot or a jump sounds late.

| Switch | What it does |
|---|---|
| **Keep video in sync** | Apps that play video, such as YouTube, Netflix and your gallery, skip Width, Crossfeed, Studio and Reverb, and stay in sync |
| **Keep games in sync** | Games skip them too. This covers apps that call themselves games, and sound any app marks as a game's |
| **Low latency** | The EQ works on shorter pieces of sound, so it adds less delay, for games and video. Bass control gets less precise |

Your EQ and everything else still apply to those apps. While Mono is blending, both switches pause, because hearing both sides matters more than sync.

## Appearance

### Theme

**Device** follows your phone's light or dark setting, including any schedule. **Light** suits bright places, and **Dark** suits low light.

### Colour

The colour the app's Material You theme is made from.

| Choice | Effect |
|---|---|
| **Your phone's colours** | Follows your wallpaper, on Android 12 and newer |
| **Blue**, **Teal**, **Green**, **Amber**, **Orange**, **Red**, **Pink**, **Purple** | A fixed colour. The app icon on your home screen changes to match |
| **Your own colour** (rainbow) | Make your own with the controls below |

For your own colour:

- **Soft** gently adapts the colour, and is pale at night. **Vivid** uses the colour as you pick it on near-plain greys, as Samsung phones do.
- **Hue**, **Saturation** and **Lightness** pick the colour. In **Vivid**, a colour too dark to read at night, or too light to read by day, is moved just far enough to be read.
- **Background tint** sets how much of the colour the greys take.
- **Match my phone's colours**, on Android 12 and newer, sets the sliders as close as they get to your phone's own colours.

To share a look, send someone the style and the four numbers.

Neither the theme nor the colour affects the sound.

## Accessibility

| Setting | What it does |
|---|---|
| **Text size** | **Phone's** uses your phone's text size. **Large** and **Larger** make the app's text bigger still, by about a seventh or a third. Your phone's font size still applies on top |
| **Larger controls too** | Buttons, sliders and the space between them grow with the text, so the whole app is larger, as Android's display size makes it. Some pages then need more scrolling |
| **Higher contrast** | Draws grey text, outlines, dividers and slider tracks closer to the main text colour, so they're easier to make out |
| **Vibration** | A light tap when a slider or fader passes its default or reaches an end, and when you flip the power switch, Bypass or Save. Your phone's own touch feedback setting can also turn these off |
| **Longer messages** | Messages at the bottom of the screen, and the Undo they offer, stay twice as long |

## Controls

### Advanced controls

Shows every control. With it off, a control still shows while its setting differs from the default, so nothing you've changed is ever hidden.

Advanced controls reveal the parametric EQ, fader touch and view options, the band count and Smoothen, preset strength and the preamp, bass frequency and character, each compressor band, the limiter's timing, level-matched bypass, the audio route, per-app presets, the peak finder and sweep, and the status details.

# Setup

## Shell access

Sets up, starts and forgets shell access. It has its own page, [Shell access](07-shell-access.md).

## Engine

The engine section's ⓘ explains **Power and Bypass**. The switch turns Eigentone on or off, and it keeps running in the background until you turn it off. Bypass removes the EQ and effects for a moment so you can compare.

### Audio route (Advanced)

| Route | What it covers |
|---|---|
| **Auto** | Tries Global first. The default, and right for nearly everyone |
| **Global** | Every app Android allows, through one effect on the phone's whole output |
| **Per app** | Only players that announce their audio to equaliser apps. Those players must start **after** Eigentone |

If the EQ makes no difference, try **Per app**. Another EQ app holding the global effect is the usual cause, see [Troubleshooting](08-troubleshooting.md#the-eq-makes-no-difference).

### EQ precision (Advanced)

How closely the sound follows your EQ curve.

| Setting | Bands | Trade-off |
|---|---|---|
| **Standard** | 128 | Plenty for headphone corrections, the graphic EQ and tone |
| **Fine** | 256 | Follows narrow parametric filters about twice as closely, but every change to the whole sound, such as Bypass, comparisons and switching presets, takes about twice as long to apply |

Changing it restarts the EQ, which can interrupt the sound for a moment. If the phone refuses Fine, Standard is used, and Status shows the bands in use.

### Start automatically

Turns the EQ back on after a phone restart or app update, if it was on before.

### Allow background use

Battery optimisation can stop apps in the background. Allowing background use helps keep the EQ running when the phone is locked. Once allowed, the row says so.

# Help

## Help and reset

| Row | What it does |
|---|---|
| **Take the tour** | A short walk around the main screen, pointing out each part in turn. Nothing changes while it runs |
| **Show the welcome again** | The setup shown on first run. Nothing you've set is lost by running it again |
| **Getting the best sound** | A few short tips, in the order that makes the most difference |
| **Reset sound settings** | Returns to Flat and clears night mode, balance, ear correction, quiet listening and level settings. Asks first. Your saved presets, hearing checks and output choices are kept |

## Troubleshooting

| Row | What it does |
|---|---|
| Warnings | If another audio app has taken control of the effect, it's named here, with a suggestion to close or turn it off. Other audio effect apps installed on the phone are listed too, as they're the usual cause when the EQ doesn't reach an app |
| **Copy status details** | Copies technical details about your phone and the audio engine, for reporting a problem. Nothing is sent anywhere unless you paste it somewhere |
| **Debug console** | Shows what Eigentone is doing as it happens, such as which apps it attached to, what the phone accepted, and any errors. **Everything** adds Android's own messages from inside Eigentone, such as the audio system's. Copy or share it with a bug report |
| **Share crash report** | Shown after a crash. A technical record of the last crash, kept only on this phone. You choose whether to share it |
| **Delete crash report** | Removes it |

## Status (Advanced)

| Fact | What it means |
|---|---|
| **Running** | Whether the audio effect is loaded |
| **Mode** | Which audio route is in use, Global or Per app |
| **EQ bands** | How finely your curve is reproduced. 128 is the most Standard asks for, 256 with Fine |
| **In control** | Whether Eigentone controls the effect. If another audio app takes over, Eigentone's settings may stop applying |
| **Bands accepted** | Eigentone reads its settings back from Android to confirm they were applied. They should match, such as 128/128 |
| **Repairs** | How many times Eigentone has rebuilt the effect after losing it since it last started, such as when Android's audio system restarts. Occasional repairs are fine. A rising number suggests a problem on this phone |
| **Output** | Where Eigentone thinks audio is going. This decides which preset loads |
| **Attached apps** | The players Eigentone is processing in Per app mode |

## Open source

| Row | What it does |
|---|---|
| **View the source on GitHub** | Eigentone's code is public under the GNU General Public License version 3. You can check exactly what it does, build it yourself, or suggest changes |
| **Report a problem** | Opens the issue page on GitHub. Copy status details first and paste them in, so the cause is easier to find |

[← Device tab](05-device-tab.md) · [Guide contents](README.md) · [Next: Shell access →](07-shell-access.md)
