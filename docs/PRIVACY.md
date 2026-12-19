# Privacy

[← Back to the README](../README.md)

> [!IMPORTANT]
> Eigentone has **no ads, no analytics and no account**, and it sends nothing about you anywhere.

## What's never collected

- What you listen to, or which apps you use
- Your presets, settings or hearing check results
- Audio of any kind: nothing is recorded or kept
- Usage statistics, crash reports or device identifiers, unless you choose to share a crash report yourself

## Permissions

| Permission | Why it's needed | When it's used |
|---|---|---|
| **Internet** | Downloads headphone profiles from AutoEq's public GitHub repository | Only when you ask for a correction |
| **Microphone** | Android requires it for the spectrum analyser and Safe volume's level, which read the level of playing audio. Measuring a speaker also listens to test tones, reading only each tone's level. Nothing is recorded or kept, apart from the last half minute of levels for Safe volume's graph | Only if you turn the analyser or Safe volume's level on, or measure a speaker |
| **Notification access** | The only way Android reveals which app is playing, for per-app presets and to name it in the strip. Notifications are ignored | Only if you grant it |
| **Shell access** (wireless debugging, or Shizuku) | Lets Eigentone reroute media to blend, widen or add a room to it, set each app's volume, and read and set the Bluetooth codec. Its helper only listens on the phone itself, answers only Eigentone, and lends Eigentone three permissions: audio routing and two for the Bluetooth codec. The sound is processed as it plays and never recorded | Only if you set it up |
| **Write secure settings** (granted through shell access) | Switches wireless debugging on for about half a minute after a restart, to start shell access again, then back off | Only after you've set up shell access |
| **Network state** | To know when the phone is on Wi-Fi, where wireless debugging works | Only with shell access |
| **Notifications, background and start at boot** | Keep the EQ running, with a visible notification | While Eigentone is on |

## Crash reports

Crash reports stay on the phone. You choose whether to share one, from the Settings tab.
