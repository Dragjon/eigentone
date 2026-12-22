# 8. Troubleshooting

[← Shell access](07-shell-access.md) · [Guide contents](README.md) · [Next: Glossary →](09-glossary.md)

Find the symptom, then work down its list. When an effect seems to do nothing, the quickest check is **Settings → Audio chain**, which shows every stage the sound passes through and says why anything is waiting or didn't start.

**Symptoms:** [The EQ makes no difference](#the-eq-makes-no-difference) · [Only some apps are affected](#only-some-apps-are-affected) · [The EQ stops when the screen is off](#the-eq-stops-when-the-screen-is-off) · [Settings stop applying after a call or a change of headphones](#settings-stop-applying-after-a-call-or-a-change-of-headphones) · [Crackling or distortion](#crackling-or-distortion) · [It got quieter](#it-got-quieter) · [The EQ does nothing in one app](#the-eq-does-nothing-in-one-app) · [The wrong preset loads](#the-wrong-preset-loads) · [Allow notification access is greyed out](#allow-notification-access-is-greyed-out) · [Shell stopped](#shell-stopped) · [Video or games sound late](#video-or-games-sound-late) · [Bluetooth breaks up](#bluetooth-breaks-up) · [The spectrum or Safe volume graph is empty](#the-spectrum-or-safe-volume-graph-is-empty) · [An effect says it's waiting](#an-effect-says-its-waiting) · [Reporting a problem](#reporting-a-problem)

## The EQ makes no difference

1. **Is Eigentone on, and Bypass off?** The power switch should be on, and Bypass not highlighted.
2. **Is another audio app in control?** Other EQ and sound apps, and some phones' own sound features (such as Dolby Atmos or a built-in equaliser), can take over the same effect. **Settings → Troubleshooting** names any app that has control and lists other audio effect apps installed. Turn them off or close them, then turn Eigentone off and on.
3. **Check Status** (Settings → Status, with Advanced controls on). **In control** should say Yes, and **Bands accepted** should match, such as 128/128.
4. **Try the Per app route.** Settings → Engine → **Audio route → Per app**, then close and reopen your music app, as players must start after Eigentone in this mode.
5. **Is the headphones' own EQ on?** An EQ in your earbuds' companion app adds to Eigentone's. Set it to flat or off there.

## Only some apps are affected

- In **Per app** mode, only players that announce their audio are reached, and only if they start after Eigentone. Switch to **Auto** or **Global** in Settings → Engine.
- **Reverb** without shell access only reaches apps that announce their audio. With [shell access](07-shell-access.md) running it reaches every app's media.
- Calls, alarms and notifications are deliberately left alone by the shell access effects (Mono, width, crossfeed, Studio, reverb).
- Some games play through a low-latency route that effects can't reach.

## The EQ stops when the screen is off

Android's battery optimisation, or the phone maker's own battery manager, is closing Eigentone.

1. Settings → Engine → **Allow background use**.
2. Turn on **Start automatically** in the same section.
3. On some brands, also do the following.

| Brand | Where |
|---|---|
| **Xiaomi, Redmi, POCO** | App info → **Autostart** on, and **Battery saver → No restrictions** |
| **Samsung** | Settings → Battery → Background usage limits. Make sure Eigentone isn't in **Sleeping apps** or **Deep sleeping apps**, and add it to **Never sleeping apps** |
| **Oppo, Realme, OnePlus** | App info → Battery usage → allow **background activity** and **auto launch** |
| **Vivo** | Settings → Battery → Background power consumption management → allow Eigentone |
| **Huawei, Honor** | Settings → Battery → App launch → set Eigentone to **Manage manually** with all three switches on |

Menu names vary between versions. [dontkillmyapp.com](https://dontkillmyapp.com) has guides for each brand.

## Settings stop applying after a call or a change of headphones

Some phones quietly reset parts of the effect when the output changes, without telling apps. Since 0.46.0, Eigentone sets its effect up again whenever the output changes, which fixes this on the phones we've seen it on.

If it still happens, try these.

1. Turn Eigentone off and on, and check whether the sound comes back.
2. Copy the **Debug console** log (Settings → Troubleshooting, with **Everything** selected) straight after it happens, and [open an issue](https://github.com/Dragjon/eigentone/issues) with it. The log shows each output's format, which helps find the cause.

## Crackling or distortion

The sound is probably **clipping**, going past the loudest digital audio can be. The [output meter](02-equaliser.md#output-meter) beside the graph turns red when it does.

- Turn on **Automatic headroom** (Settings → Level).
- Keep the **Limiter** on, with its threshold near −1 dB.
- Turn the preset's **Preamp** down (Effects → Preset level).
- Use less **Reverb amount** or fewer large boosts.

If it crackles only on Bluetooth, see [Bluetooth breaks up](#bluetooth-breaks-up).

## It got quieter

That's usually **automatic headroom** doing its job. It turns the level down by your largest boost so boosts can't clip. Turn the phone's volume up to make up for it. Cutting what you don't want, rather than boosting what you do, keeps the level up.

For fair comparisons, keep **Level-matched bypass** on (Settings → Level), so Bypass doesn't sound better just by being louder.

## The EQ does nothing in one app

Check **Settings → Apps → [Leave alone](06-settings.md#leave-alone)**. The strip at the top says when the app playing is left alone.

## The wrong preset loads

- The **latest change wins** between a device's [automatic preset](05-device-tab.md#automatic-preset) and a [per-app preset](04-presets.md#per-app-presets). Connecting headphones loads the output's preset, and a different app starting to play loads that app's.
- Check **Settings → Status → Output** to see which output Eigentone thinks is in use.
- For earbuds with noise modes, check **Earbud noise mode** on the device tab matches the mode they're in. Eigentone can't read it from the earbuds.

## Allow notification access is greyed out

Android blocks this for apps installed from a file, as a **restricted setting**. Eigentone shows two steps in its place.

1. **Allow restricted settings** in Eigentone's App info, under **⋮** at the top right (on Xiaomi, at the bottom of App info). If it isn't offered yet, try step 2 once, then come back.
2. **Turn Eigentone on** in notification access.

See [See what's playing](01-getting-started.md#see-whats-playing).

## Shell stopped

The status strip says **Shell stopped** when shell access has stopped and some effects are waiting for it, usually after a restart or an update while not on Wi-Fi. Tap it, on Wi-Fi. If it won't start, see [Shell access → Problems](07-shell-access.md#problems).

## Video or games sound late

Mono, Real width, Crossfeed, Studio and Reverb through shell access add about 200 ms. Turn on **Keep video in sync** and **Keep games in sync** in Settings, under Video and games. **Low latency** there cuts the EQ's own delay too. Bluetooth adds its own delay on top, which most video apps already correct for.

## Bluetooth breaks up

- Choose a lower **LDAC quality** on the device tab, or tap the button on the **Bluetooth breaking up** notification.
- Keep the phone closer, out of a back pocket, and away from busy Wi-Fi.
- AAC is steadier than LDAC on most phones.

## The spectrum or Safe volume graph is empty

- Both need the **microphone permission**, because Android keeps level reading behind it. Nothing is recorded.
- The Safe volume graph needs **Measure the level as music plays** on, or the spectrum analyser.
- Some phones refuse the analyser. The Equaliser tab then says so, and everything else still works.
- Nothing shows while nothing is playing.

## An effect says it's waiting

| Message | Meaning |
|---|---|
| **Waiting for shell access** | Tap **Start shell access**, on Wi-Fi |
| **Waiting for an app to play** | Reverb without shell access, until an app announces its audio |
| **Waiting, as night mode is using the compressor** | Android has one compressor, so a preset's compressor and the leveller step aside while night mode is on, and the leveller also steps aside for a preset's compressor. Shown in the audio chain |
| A dynamic filter says it has to wait | Android's multiband compressor has six bands, shared by the compressor, Clarity, Bass character and dynamic filters. Filters higher in the list get a band first |
| Bass character does nothing | Your phone may not allow the extra compressor bands that Punch and Sustain need |
| Surround falls back to Gentle | Your phone refused its own virtual surround |

## Reporting a problem

1. Settings → Troubleshooting → **Copy status details**.
2. Open the **Debug console**, choose **Everything**, reproduce the problem, then copy the log.
3. Settings → Open source → **Report a problem** opens the [issue page](https://github.com/Dragjon/eigentone/issues). Paste both in, with your phone model and Android version, and what you expected to hear.

Nothing is sent anywhere unless you paste it. If Eigentone crashed, **Share crash report** appears under Troubleshooting too.

[← Shell access](07-shell-access.md) · [Guide contents](README.md) · [Next: Glossary →](09-glossary.md)
