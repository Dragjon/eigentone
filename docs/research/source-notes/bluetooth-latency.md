# Source notes: Bluetooth latency modes in Android

[← Back to the research index](../README.md)

The reading notes behind [Bluetooth](../bluetooth.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer.

## Latency modes in AudioFlinger

*Read 2026-12-18.*

Coverage
- Threads.cpp: verbatim text read for characters 0 to about 79,768 of 90,465. The page stops mid-function in PlaybackThread::onFirstRef(). The last ~10.7k characters were only summarized by a model, so that part is unverified.
- AudioFlinger.cpp: verbatim text read for characters 0 to about 39,879, then from 39,879 to the truncation point at createRecord() (about 79k of 87,739 characters). The rest is unread.
- AudioPolicyManager.cpp: verbatim text read for characters 0 to about 79,718 of 99,430. The page stops mid-function in startOutput(). The last ~19.7k characters were only summarized by a model, so that part is unverified.
- Not read: the thread-level setRequestedLatencyMode/getSupportedLatencyModes, MixerThread, settingsAllowed(), the AIDL/binder permission wrapper, and the HAL side.

1. Threads.cpp (verbatim, readable range)
- The only latency-mode references are:
  static std::string toString(audio_latency_mode_t mode) { const auto result = legacy2aidl_audio_latency_mode_t_AudioLatencyMode(mode); return result.has_value() ? media::audio::common::toString(*result) : "UNKNOWN"; }
  void ThreadBase::sendHalLatencyModesChangedEvent_l() { sp<ConfigEvent> configEvent = sp<HalLatencyModesChangedEvent>::make(); sendConfigEvent_l(configEvent); }
  In ThreadBase::processConfigEvents_l(): case CFG_EVENT_HAL_LATENCY_MODES_CHANGED: { onHalLatencyModesChanged_l(); } break;
- No setRequestedLatencyMode, mRequestedLatencyMode, AUDIO_LATENCY_MODE_LOW, or track-condition logic appears in the readable range. If the decision code exists, it is in the unread tail or in a file I did not fetch.

2. AudioFlinger.cpp (verbatim)
- AudioFlinger::setRequestedLatencyMode(audio_io_handle_t output, audio_latency_mode_t mode): returns BAD_VALUE if output == AUDIO_IO_HANDLE_NONE; takes mutex(); calls checkPlaybackThread_l(output); returns BAD_VALUE if the thread is null; otherwise returns thread->setRequestedLatencyMode(mode). No permission check.
- AudioFlinger::getSupportedLatencyModes(audio_io_handle_t output, std::vector<audio_latency_mode_t>* modes) const: same pattern, delegating to thread->getSupportedLatencyModes(modes). No permission check.
- AudioFlinger::setBluetoothVariableLatencyEnabled(bool enabled): takes mutex(); status = INVALID_OPERATION; loops over mPlaybackThreads, setting status = NO_ERROR if any thread's setBluetoothVariableLatencyEnabled(enabled) returns NO_ERROR; if status == NO_ERROR, calls mBluetoothLatencyModesEnabled.store(enabled); returns status.
- isBluetoothVariableLatencyEnabled(bool* enabled) const: BAD_VALUE if null, else *enabled = mBluetoothLatencyModesEnabled.load(). supportsBluetoothVariableLatency(bool* support) const: takes hardwareMutex() and loops over mAudioHwDevs.
- Permissions: none of the three latency functions calls settingsAllowed(). Neighbors do, e.g. setMasterVolume, setMode, setStreamMute, setParameters, which use: if (!settingsAllowed()) { return PERMISSION_DENIED; }. Access control for the latency calls may be in the binder or policy layer, which I did not read.
- dumpInternals_l prints "Bluetooth latency modes are %senabled\n" based on mBluetoothLatencyModesEnabled.
- The binder method list includes setRequestedLatencyMode, getSupportedLatencyModes, setBluetoothVariableLatencyEnabled, isBluetoothVariableLatencyEnabled, supportsBluetoothVariableLatency.

3. AudioPolicyManager.cpp
- No LatencyMode, "latency mode", or BluetoothVariableLatency references in the readable range.
- Nothing ties AUDIO_USAGE_GAME to a low-latency request there. The closest code is deep-buffer flag handling in getOutputForDevices(), which is unrelated to latency mode.
- The readable range does include A2DP device handling (e.g. getHwOffloadFormatsSupportedForBluetoothMedia), but nothing on latency modes. Whether the policy selects LOW for GAME on A2DP remains unanswered.

Pages read (final URLs; all HTTP 200)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/services/audioflinger/Threads.cpp (offsets 0 and 39884)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/services/audioflinger/AudioFlinger.cpp (offsets 0 and 39879)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/main/services/audiopolicy/managerdefault/AudioPolicyManager.cpp (offsets 0 and 39859)

To finish: read the rest of Threads.cpp past PlaybackThread::onFirstRef() (PlaybackThread::setRequestedLatencyMode, MixerThread, the HAL update path), the rest of AudioPolicyManager.cpp past startOutput(), and the AIDL/binder permission wrapper for AudioFlinger's latency methods. These were outside the three URLs given, and the fetch tool's length limit blocked them.
