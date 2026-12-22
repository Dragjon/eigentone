# 7. Shell access

[← Settings](06-settings.md) · [Guide contents](README.md) · [Next: Troubleshooting →](08-troubleshooting.md)

**On this page:** [What it is](#what-it-is) · [What it adds](#what-it-adds) · [Setting it up](#setting-it-up) · [Once it's set up](#once-its-set-up) · [After a restart or an update](#after-a-restart-or-an-update) · [Using Shizuku instead](#using-shizuku-instead) · [Is it safe?](#is-it-safe) · [Turning it off](#turning-it-off) · [Problems](#problems)

## What it is

Android lets an equaliser app shape each channel's sound, but keeps some things for itself and its developer tools, such as mixing left and right, or setting the Bluetooth codec. No ordinary EQ app can do them.

**Shell access** lets Eigentone do them too, without root. You pair Eigentone once with **wireless debugging**, a developer feature built into Android 11 and newer. It's the same route the Shizuku app uses, and it all happens on the phone itself, with no computer and no USB cable.

It's optional. Everything else in Eigentone works without it.

## What it adds

| Group | Features |
|---|---|
| **Sound** | [Mono](03-effects.md#mono) blend, [Real](03-effects.md#width) stereo width, [Crossfeed](03-effects.md#crossfeed), [Studio](03-effects.md#studio) rooms and speakers, and [Reverb](03-effects.md#reverb) for every app instead of only some |
| **Apps** | [Volume for each app](06-settings.md#each-apps-volume), [evening out](06-settings.md#even-out-apps) loud and quiet apps, and presets for games too |
| **Bluetooth** | See the [codec](05-device-tab.md#codec) playing with LDAC's live bitrate, choose another, keep LDAC at its best, and a [warning](05-device-tab.md#breaking-up) when the connection breaks up |
| **Handy** | Finer volume readings, and every permission Eigentone asks for, [allowed in one tap](#allow-everything-eigentone-uses) |

The Sound effects reroute other apps' media through Eigentone before Android mixes it, which adds about 200 ms of delay to media. Music doesn't mind. For video and games, see [Keep video and games in sync](06-settings.md#video-and-games). Calls, alarms and notifications are never rerouted.

## Setting it up

You need **Wi-Fi** (any network, no internet needed) and about two minutes. You only do this once.

### 1. Start in Eigentone

Open **Settings → Shell access → Set up shell access**, or tap **Set up shell access** under any feature that needs it. Eigentone shows a notification that guides you through the rest, so you can follow it from Android's own settings without switching back.

### 2. Turn on Developer options

If Developer options are off, the notification says **Turn on Developer options first**.

1. Open Android's **Settings → About phone**.
2. On Samsung phones, tap **Software information**.
3. Tap **Build number** 7 times. On Xiaomi, Redmi and POCO phones, tap **MIUI version** or **OS version** instead.
4. Your phone may ask for your PIN. A message then says you're a developer.

The notification changes to **Developer options are on**.

### 3. Open Wireless debugging

Tap the notification. It opens **Developer options → Wireless debugging**. Turn **Wireless debugging** on, and allow it for this network if asked.

### 4. Pair

1. Tap **Pair device with pairing code**. Android shows a six-digit code.
2. Pull down the notification shade. Eigentone's notification now says **Ready for the pairing code**.
3. Tap **Enter code** on the notification, type the code Android shows, and send it.

The notification says **Pairing…**, then **Eigentone is paired**. Shell access starts straight away, and the power switch in Eigentone shows a small shell icon while it runs.

If the code didn't match, the notification says so. Try again with the code Android shows now, as it changes each time.

### 5. Turn wireless debugging off, if you like

Once paired, you can turn **Wireless debugging** off. Everything keeps working, on Wi-Fi or mobile data.

## Once it's set up

Here's what happens behind the scenes, for the curious.

Pairing lets Eigentone start a small **helper** with the shell's rights. The helper **lends Eigentone three of the shell's permissions**, the same way Android's own test tools borrow them.

- One lets it reroute other apps' sound.
- Two let it read and set the Bluetooth codec.

Eigentone keeps them until its process ends, so Studio, width, crossfeed, Mono, reverb, app volumes and the codec work **with wireless debugging off**, on Wi-Fi or mobile data.

The Shell access section in Settings shows the state.

| Shown | Meaning |
|---|---|
| **Ready** | All set, and the usual state. Eigentone already holds the permissions, so everything works with wireless debugging off. The helper only runs for a moment after a restart or an update |
| **Ready, and running** | All set, with the helper running right now |
| **Set up, but not running yet, as after a restart** | It'll start again when something needs it, or tap **Start shell access** |
| **Set up, but stopped** with a reason | Such as wireless debugging turned off, which Android does when Wi-Fi drops or changes |

### Allow everything Eigentone uses

The first time shell access starts, it also allows what Eigentone otherwise asks for one screen at a time, which is its notification, notification access (naming the app playing) and background use. This happens once, so you can still turn any of them off. The button in Settings → Shell access does it again.

## After a restart or an update

The lent permissions end when the phone restarts or Eigentone updates, so they need lending again.

- **On Wi-Fi**, Eigentone switches wireless debugging on for about half a minute to do it, then back off. You don't need to do anything. If you'd turned wireless debugging on yourself, it's left on.
- **On mobile data only**, it waits until you're on Wi-Fi. Until then, the status strip shows **Shell stopped** and lists what's waiting. Tap it once you're on Wi-Fi.

If you ever see **Shell stopped**, tap it to start shell access again.

## Using Shizuku instead

If you already use [Shizuku](https://shizuku.rikka.app/), Eigentone can use it instead of its own pairing. When Shizuku is running, Eigentone asks for its permission. **Allow in Shizuku** and **Open Shizuku** appear where they're needed.

## Is it safe?

- The helper only blends sound, lends those three permissions, and grants Eigentone's own permissions. It does nothing for any other app.
- It only answers Eigentone, on this phone, with a secret the two share.
- Pairing also lets Eigentone switch wireless debugging on, which it only does to lend the permissions again after a restart.
- Nothing is recorded. Rerouted sound is processed and played, never stored or sent.
- It also undoes a Mono audio or balance an earlier version of Eigentone set in Android's settings.

Wireless debugging itself only accepts devices you've paired, on a Wi-Fi network you've allowed. [Privacy](../PRIVACY.md) lists exactly what each permission is for.

## Turning it off

- **Forget pairing** (Settings → Shell access) stops the helper and deletes Eigentone's key. Mono, Studio and the rest stop until you pair again.
- You can also remove Eigentone from **Paired devices** in Wireless debugging.

## Problems

| Problem | What to try |
|---|---|
| The notification never says **Ready for the pairing code** | Make sure the phone is on Wi-Fi, keep Wireless debugging open with the pairing code showing, then pull down the notification shade |
| **Pairing didn't work** | Keep Wireless debugging on with the code showing, and try again |
| **Paired, but shell access didn't start** | Keep Wireless debugging on and tap **Start shell access** in Eigentone |
| Wireless debugging turns itself off | Android does this when Wi-Fi drops or changes. Once paired, it doesn't matter, as it isn't needed |
| An effect says **Waiting for shell access** | Tap **Start shell access**, on Wi-Fi |
| Video or games sound late | Turn on [Keep video in sync and Keep games in sync](06-settings.md#video-and-games) |

More in [Troubleshooting](08-troubleshooting.md).

[← Settings](06-settings.md) · [Guide contents](README.md) · [Next: Troubleshooting →](08-troubleshooting.md)
