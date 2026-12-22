# Phone findings

[← Back to the research index](README.md)

What real phones did, and how to test on one. "Measured" and "seen" are as in the [index](README.md#how-sure-each-thing-is). One phone behaving a certain way doesn't mean others do.

## By phone

| Phone | Android | What was found |
|---|---|---|
| Galaxy A54 | 16 | The main test phone. Only Android's stock effects are installed. No low-latency Bluetooth mode |
| Mi 11 Ultra | 14 | Surround went silent when added after the EQ. [Solved](android-audio-effects.md#surround-going-silent) |
| Redmi Note 10S | 13 | "Allow restricted settings" is the last row of Xiaomi's App info |
| Redmi Note 12 | 14 | Reading whether an app is restricted fails with a `SecurityException`, so Eigentone goes by where it was installed from |
| Galaxy Fold8, from a user | 17 | Effects lost after a call or a change of output, though every setting read back as right (issue #5) |
| Galaxy, from a user | 17 | An effect setting refused after 256 of 256 bands were accepted (issue #6) |
| vivo V70, from a user | Not noted | 96% of the battery between 3 and 4 am, from the stage running on silence (issue #7) |

Issue #5 was never reproduced. On a Galaxy A54, sound through the EQ matched to within about 1 dB before and after a call and an earbuds round trip, against a 13 to 15 dB difference with Bypass. The fix makes the effect again after a change of output, which is known to be harmless there, not known to cure the Fold8.

## Figures measured on a Galaxy A54

| What | Figure |
|---|---|
| Studio, four-second church | 41 to 49% of one core |
| App open with music, Equaliser tab | 88% of a core, then 72% after drawing less. 36 frames a second, then 25 |
| Stage waiting on silence | About 50 wakes a second whatever is asked for, down from 200 |
| Capture waiting to be read | 12 to 25 ms when steady, 70 to 90 ms as a song starts |
| Wireless debugging on after a restart | 29 seconds |
| Making the effect again | 80 to 115 ms, not heard |

The two drawing figures aren't a clean comparison: Battery saver was on for the second and wasn't noted for the first.

## Not explained

- The LDAC menu once offered only Automatic and AAC while the phone offered LDAC too. A restart fixed it.
- The effect was made again about 6 seconds after one start, as an output came or went. Which output wasn't confirmed.
- A small breakup near the end of one song came with "RecordThread: buffer overflow" in the log, just after a volume change.

## Testing on a phone

**Updating a release copy with a debug build.** They have different signatures, so Android refuses, and uninstalling loses the presets. Someone with the release key can sign the debug build with it for the test, and must take that line out again before committing.

**Finding out what's playing where.** `adb shell dumpsys media.audio_flinger` shows each output, its effects in order, each track's usage, and a history of the level every 50 ms. Around −120 dB is silence. Don't run it over and over, as it causes breakups.

**Reading the log.** Over Wi-Fi, `logcat` through a pipe can hang. Write it to a file on the phone and read that.

**Changing the helper.** Raise `ShellMain.PROTOCOL` whenever its commands change. Otherwise the old helper keeps running after an update, and doesn't know the new ones. This has happened twice, and the second time it left everything silent.

**Measuring sound through the air.** Pink noise on the phone's speaker, a computer's microphone, and Bypass on and off, compared by octave. The player has to keep going in the background, which Files and YouTube Music didn't.

**Small traps:**

- `uiautomator dump` fails while anything on screen moves, such as the spectrum. Use a screenshot.
- `pkill -f` with the helper's name also ends the shell that ran it.
- The play key resumes whichever app played last, which may not be the one being tested.
- Samsung's settings pages come out black in screenshots.
- In Git Bash, set `MSYS_NO_PATHCONV=1` for paths on the phone.
