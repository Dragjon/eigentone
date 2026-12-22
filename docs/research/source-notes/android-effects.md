# Source notes: Android's audio effects

[← Back to the research index](../README.md)

The reading notes behind [Android's audio effects](../android-audio-effects.md), kept as they were written so nothing has to be looked up twice. They quote source code and pages briefly and say what was and wasn't read. Where a note and the topic page differ, the topic page is newer.

## DynamicsProcessing: blocks, bands and bins

*Read 2026-12-22.*

Not read: RDsp.h (window shape), DPBase.h/.cpp (band classes), and the Java/API docs for what "cutoff frequency" means to apps.

1. Block and FFT size
- EffectDynamicsProcessing.cpp, DP_configureVariant: `int32_t desiredBlock = pContext->mPreferredFrameDuration * pContext->mConfig.inputCfg.samplingRate / 1000.0f;`
- If desiredBlock < 8, the block is 8. Otherwise, if not a power of two, it is rounded up with `1 << (32 - __builtin_clz(desiredBlock))`.
- It then calls `configure(currentBlock, currentBlock/2, samplingRate)`, so overlap is always half the block.
- DPFrequency.cpp `configure` clamps to MIN_BLOCKSIZE 8 and MAX_BLOCKSIZE 16384, and sets `mOverlapSize = min(overlapSize, mBlockSize/2)`.

At 48 kHz:
- 20 ms: desiredBlock 960 -> FFT/block 1024, hop 512 (10.7 ms), overlap 512, window span 21.3 ms, 46.875 Hz per bin.
- 10 ms: desiredBlock 480 -> FFT/block 512, hop 256 (5.3 ms), overlap 256, window span 10.7 ms, 93.75 Hz per bin.
- Unset (mPreferredFrameDuration = 0, the DP_init default): block 8, hop 4, overlap 4, 6000 Hz per bin.

2. Window and overlap-add
- `fill_window(mVWindow, RDSP_WINDOW_HANNING_FLAT_TOP, mBlockSize, mOverlapSize);` (shape defined in RDsp.h, not read).
- Analysis and synthesis windows are both `eWindow = eWindow.array().sqrt();`.
- Overlap-add: processFirstStages does window, FFT, gains, IFFT is in processLastStages with the synthesis window. Output is summed with `outTail`.
- Eigen FFT with default scaling, so IFFT(FFT(x)) = x.

3. Band-to-bin mapping
- `bp.binStart = binStart; bp.binStop = (int)(0.5 + bp.freqCutoffHz * mBlockSize / mSamplingRate);`
- Each band starts at the previous band's binStop + 1. A band's cutoff is its upper edge; bins binStart..binStop (inclusive) get that band's factor.
- Factor is dBtoLinear(gainDb), written per bin. No interpolation.
- Disabled bands are unity: pre-EQ uses input gain only, post-EQ uses 1.0.
- Cutoffs are not sorted. Empty bands (binStop < binStart) do nothing. Non-monotonic cutoffs can overwrite earlier bands (read from code, not tested).
- Bands narrower than one bin cannot be represented; the cutoff just snaps to a bin edge.
- Worked 60 Hz example (my arithmetic from the formula): at N=1024 the bin is 1, so bins 0 and 1 (0 and 46.9 Hz) take the lower band's gain. At N=512 the bin is 1, so bins 0 and 1 (0 and 93.75 Hz) take the lower band's gain.

4. Smoothing
- None across bins: a piecewise-constant step per bin.
- None over time for EQ: factors are recomputed only when a value changes (IS_CHANGED), then applied with no ramp.
- MBC and limiter have attack/release envelopes; the EQ path does not.
- Overlap-add cross-fades frames, so a gain change takes effect over about one block (inference from OLA structure).

5. Other limits for a 60 Hz, Q 4 bass filter
- No Q or bandwidth exists. DP_setParameter builds each band with `eqBand.init(enabled != 0, cutoffFrequency, gain)`. A Q 4 bell at 60 Hz has about 15 Hz bandwidth, narrower than one bin (46.9 Hz at 20 ms, 93.75 Hz at 10 ms), so it cannot be realised as a peak.
- Frame duration is read only in DP_PARAM_ENGINE_ARCHITECTURE; configure runs only there. Changing it later has no effect until that command is resent. Unset gives the 8-sample block.
- DP_changeVariant only creates a DPFrequency for VARIANT_FAVOR_FREQUENCY_RESOLUTION; the other variant is in files not read.
- Circular block filtering (inference, not measured): per-frame gains limit the effective filter to about one block, and sharp bin edges smear in time.
- Order: pre-EQ, then MBC, then post-EQ, then limiter (broadband energy, applied in processLastStages with output gain), then IFFT.

Paths read: the four URLs above. No local files were touched.

## DynamicsProcessing: switching on and off

*Read 2026-12-22.*

Correction to the fetch summary: its summary said EffectModule::process, updateState, start and stop were not in the visible text. They are in the verbatim part. I read them directly below. Still unread: EffectChain::process_l (call order of process vs updateState), the MAX_DISABLE_TIME_MS value (defined elsewhere), and the rest of Effects.cpp after setInBuffer. Also not read: DPBase.h (ChannelBuffer / CircularBuffer definitions, so whether ring buffers start zeroed is unverified).

Caveat: these are AOSP reference sources at main. A device's vendor or HAL effect may differ, and an offloaded or HAL-side DP would not follow this path.

Naming: there is no function named DP_configure. The nearest are DP_setConfig (EFFECT_CMD_SET_CONFIG, which calls DP_reset) and DP_configureVariant (called only when ENGINE_ARCHITECTURE is set).

(a) Disabled: pass-through, no block delay, with a gap.
- DP side: DP_process returns early when not active: "if (pContext->mState != DYNAMICS_PROCESSING_STATE_ACTIVE) {" then "return -ENODATA;". It writes nothing to outBuffer. EFFECT_CMD_DISABLE only sets state to INITIALIZED.
- AudioFlinger side, IDLE: EffectModule::process runs the insert branch when the module is not process-enabled. It accumulates or copies input to output (accumulateInputToOutput() / copyInputToOutput()) with no DP call. So in IDLE the dry signal passes with no delay.
- AudioFlinger side, STOPPING/STOPPED (literal reading, unverified in effect): isProcessEnabled() is true for STOPPING and STOPPED, so DP_process is still called. Its -ENODATA return skips the copy: the copy lives only in the "data_bypass:" path, which runs when the effect has no process implementation or no float support. The code then sets "ret = -ENODATA;" in that path. [INFERRED] In the implemented path, nothing copies the dry input, so during the STOPPED window the output buffer is whatever it held. I could not confirm whether this is audible in practice.
- Window length: configure_l computes mMaxDisableWaitCnt = MAX_DISABLE_TIME_MS * samplingRate / (1000 * frameCount), with a minimum of 1. The MAX_DISABLE_TIME_MS value is NOT READ.

(b) Enable: first output is stale or zeros, not silence-then-audio.
- AudioFlinger: STARTING is not process-enabled, so the frame during STARTING uses the IDLE pass-through branch. updateState_l's STARTING case calls start_ll(), which sends EFFECT_CMD_ENABLE, and mState becomes ACTIVE.
- DP: EFFECT_CMD_ENABLE only does "pContext->mState = DYNAMICS_PROCESSING_STATE_ACTIVE;". It does not clear buffers.
- DPFrequency::reset() is an empty body ("void DPFrequency::reset() {" then "}"). So EFFECT_CMD_RESET, the RESTART state's reset_l(), DP_setConfig's DP_reset and DP_reset generally all leave the ring buffers and overlap tail untouched.
- processSamples fills missing output with zeros: "//**Prepend zeroes if necessary". Any output that is available is the ring buffer's contents. So the first samples after enable are zeros or stale processed audio from the last active period. Which one depends on the unread CircularBuffer code.
- Count [INFERRED from code]: a block is processed only once processFrames = mBlockSize - mOverlapSize samples have arrived, and overlap = blockSize/2. So the first processed output lags by roughly one block (blockSize samples, or about blockSize/2 to blockSize). Block size is preferredFrameDuration (ms) * samplingRate / 1000, rounded up to a power of 2, with a minimum of 8. If preferredFrameDuration is 0 (its default), desiredBlock is 0, which is below the minimum, so the block is 8 samples. Example: 10 ms at 48 kHz gives 480 samples, rounded to 512 (hop 256), about 10.7 ms of latency [INFERRED].

(c) Crossfade: none found on enable or disable. Neither DP nor the AudioFlinger state transitions I read contain any gain ramp. The only smoothing is inside the DSP: the sqrt-Hann analysis/synthesis window (overlap-add) and MBC/limiter attack/release envelope followers. Those smooth block-to-block changes, not the switch between dry and processed. [INFERRED] The switch is abrupt. On disable, up to one block of processed audio left in the ring buffer is never written out, so the processed tail is cut.

(d) Input gain: per FFT block, as a bin-wise multiply, with no time-domain step or ramp in this code. updateParameters() runs once at the start of each processSamples() call and writes cb.mPreEqFactorVector[k] = factor * inputGainFactor per bin. processFirstStages applies it: "cb.complexTemp[k] *= cb.mPreEqFactorVector[k];". Output gain is applied the same way in processLastStages: "cb.complexTemp[k] *= outputGainFactor;". A change therefore takes effect from the next block; overlap-add with the previous tail softens it [INFERRED].

(e) Resets on parameter or architecture changes:
- Limiter: DP_setParameter calls setLimiter(), and updateParameters copies the values. No envelope or buffer reset. Only a change in linkGroup touches mLinkedLimiters.
- MBC cutoff: if any band's cutoff changes (IS_CHANGED on freqCutoffHz), every MBC band's envelope is zeroed: "pMbcBandParams->previousEnvelope = 0;". Changes to ratio, threshold, attack, release, knee, gates and gains are assigned without a reset.
- EQ band changes: factor vectors are recomputed. No buffer reset.
- Engine architecture (DP_PARAM_ENGINE_ARCHITECTURE set): this is the only full reset. DP_changeVariant does "delete pContext->mPDynamics;" then "pContext->mPDynamics = new dp_fx::DPFrequency();", and configure() then calls initBuffers. New ring buffers, overlap tail and envelopes [INFERRED: fresh, zeroed, with a gap of about one block].
- Preferred frame duration (via ENGINE_ARCHITECTURE) sets the block size. If the value is below 8 samples it falls back to 8: "currentBlock = minBlockSize;".

Summary: enable/disable have no crossfade and no buffer clearing, so the transition is abrupt, with stale or zero output for about a block. Only an architecture change or an MBC cutoff change clears state. Everything else keeps the old buffers.

## Volume handling in effects (Android 14)

*Read 2026-12-19.*

All three URLs returned HTTP 200 on refs/heads/android14-release, so no fallback to main was needed. All three ares.

URLs read:
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/media/libeffects/dynamicsproc/EffectDynamicsProcessing.cpp (read in full)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/media/libeffects/lvm/wrapper/Bundle/EffectBundle.cpp (read at offsets 0, 39852 and 79704; the SET_VOLUME case and the command dispatcher were not reached)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/services/audioflinger/Effects.cpp (read at offsets 0 and 39871; the second read ended before EffectChain::setVolume_l)

##### 1. EffectDynamicsProcessing.cpp: EFFECT_CMD_SET_VOLUME

Verbatim behaviour:
- If `pReplyData` is NULL, the code logs "no VOLUME data to return" and breaks, with no write. The source comment says "if pReplyData is NULL, VOL_CTRL is delegated to another effect".
- Otherwise it validates `cmdSize`, then for each channel computes `gain = cmd[ch] / (1<<24)`, converts it to dB with `linearToDb`, and calls `pChannel->setOutputGain(gainDb)`. Channels above 1 reuse the first channel's value (a FIXME in the source).
- It then writes the reply: `const int32_t volRet[2] = {unityGain, unityGain}; // Apply no volume before effect.` followed by `memcpy(pReplyData, volRet, sizeof(volRet))`.
- The command returns 0.

Answer: when it is the controller, it writes unity (1<<24) for both channels into pReplyData. It does not echo the input and does not write 0. The input volume is applied internally as a DP output gain in dB. Because the reply is unity, AudioFlinger's volume is not changed by this effect.

##### 2. EffectBundle.cpp (LVM bundle): EFFECT_CMD_SET_VOLUME

Not determined. The SET_VOLUME case and the command dispatcher lie beyond the readable range. The first chunk ended in `Effect_setConfig`, the second in `Virtualizer_getParameter`, before `Volume_setParameter`.

Verified verbatim:
- `VolumeSetVolumeLevel(EffectContext*, int16_t level)` takes one `int16_t` level in millibels. It rejects `level > 0 || level < -9600` with -EINVAL. It stores `level / 100` (dB) into `volume`, or into `levelSaved` when muted, then calls `LvmEffect_limitLevel`.
- So a value of 0 maps to 0 dB (full level), not -96 dB.
- `VolumeSetMute` sets `volume = -96` when muting.
- `LvmEffect_limitLevel` sets `VC_EffectLevel = volume - gainCorrection` and clamps it to a floor of -96.
- `VolumeSetVolumeLevel` writes no reply buffer and has no `pReplyData` parameter.

Unknown: how SET_VOLUME's left/right values are mapped (the setter takes a single level), and whether that case writes `pReplyData`.

##### 3. Effects.cpp (AudioFlinger)

Verbatim, from the second read:
- `EffectModule::setVolume` forwards to `setVolumeInternal` only when the process is enabled and the effect has a CTRL, IND or MONITOR volume flag.
- `setVolumeInternal` contains `uint32_t volume[2] = {*left, *right};`, then `uint32_t *pVolume = controller ? volume : nullptr;`. For non-controllers, the reply is passed as NULL.
- For the controller, the reply buffer starts as the input volume (`{*left, *right}`), not zero. Values are copied back only when `controller && status == NO_ERROR && size == sizeof(volume)`. If the effect leaves the reply untouched, the caller gets the input volume back.
- In `EffectModule::configure()` the source says "Force initializing the volume as 0 for volume control effect for safer ramping", and calls `setVolumeInternal(&left, &right, true)` with left and right set to 0.
- `EffectChain::setVolumeForOutput_l` converts with `left / (1 << 24)` before sending the volume to the HAL. It does so only when the chain is offload or direct and not (a non-offloadable effect is enabled and a volume-control effect is enabled).
- The EffectChain constructor initializes `mVolumeCtrlIdx(-1)`.

Unknown: `EffectChain::setVolume_l` was not reached. I could not say whether the controller is the first or last enabled effect with the volume-control flag, or what volume goes to effects before and after it.

##### Still unknown
- The LVM bundle's SET_VOLUME case and dispatcher (EffectBundle.cpp, beyond about offset 79704).
- `EffectChain::setVolume_l` and its before/after volume logic (Effects.cpp, beyond about offset 79000).

Fetching the rest of those two files, or another view of them, would close these gaps. I did not fetch further pages.

## Volume handling, second attempt

*Read 2026-12-19.*

Bottom line: I could not get verbatim source for the functions in question. The fetch tool keeps truncating at the same points, and the one base64 result I got is a model summary, not verified text. Details below.

##### Item 1: Effects.cpp (EffectChain::setVolume_l, addEffect, configure())

What I attempted:
- Plain text at offsets 70000 and 79500 (https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/services/audioflinger/Effects.cpp). Both showed the same window, which ends at `EffectChain::setInputDevice_l`, and then "[Content truncated due to length...]". setVolume_l was not reached.
- The `?format=TEXT` variant (same URL plus `?format=TEXT`). This returned base64 (175104 characters). I cannot decode base64 reliably by eye. The tool's model summary of the decoded text (first 39858 characters verbatim-encoded, the rest summarized, final 35246 characters unread) is the only source for the points below. Treat them as UNVERIFIED summary, not quotes:
  - It says `setVolume_l` and `resetVolume_l` exist, and that there is no `EffectChain::setEffectEnabled` or `EffectChain::setVolume` without `_l`.
  - Controller selection: it reports a loop that scans from the end (`for (size_t i = size; i > 0; i--)`) and breaks on the first `mEffects[i - 1]->isVolumeControlEnabled()`. That would make the controller the LAST enabled volume-control effect. Not verified.
  - Early return: it reports `if (!force && ctrlIdx == mVolumeCtrlIdx &&`. Not verified.
  - Before/after: it reports that effects with index greater than the controller get the requested `*left`/`*right`, and effects before it get the controller-adjusted value. Not verified.
  - No controller: it reports `ctrlIdx` stays -1 and all effects get the requested volume. Not verified.
- Not answered at all: whether addEffect or enabling resets mLeftVolume/mRightVolume to UINT_MAX to force an update; whether `EffectModule::setEnabled` or `checkSuspendOnEffectEnabled` forces a chain volume update (item 3). Only `EffectChain::process_l` is verbatim here: it calls `resetVolume_l()` when any `updateState()` returns true. `EffectBase::setEnabled_l` and `EffectBase::setEnabled` are verbatim, but they do not touch volume.

Verbatim facts from earlier reads that still stand:
- `EffectModule::configure()` calls `setVolumeInternal(&left, &right, true)` with 0 when `isVolumeControl()`. The source comment is "Force initializing the volume as 0 for volume control effect for safer ramping". I did not see what follows that block.
- `EffectChain` constructor: `mVolumeCtrlIdx(-1), mLeftVolume(UINT_MAX), mRightVolume(UINT_MAX)`.
- `EffectModule::stop_l` calls `getCallback()->resetVolume()` when `isVolumeControl() && isOffloadedOrDirect()`.
- `EffectModule::start()` calls `getCallback()->resetVolume()` on success.

##### Item 2: EffectBundle.cpp (EFFECT_CMD_SET_VOLUME in the command dispatcher)

Not reached. Reads at offsets 90000 and 96000 both truncate in the middle of `Volume_setParameter` ("return -EINVA"). The dispatcher (`Effect_command`) and the SET_VOLUME case lie beyond what the tool returns. So I cannot say how left/right are converted, whether pReplyData is written, or whether NULL pReplyData is ignored.

Verified verbatim (unchanged from the first report): `VolumeSetVolumeLevel` takes one millibel `int16_t`, rejects values above 0 or below -9600, and stores `level / 100` dB. `VolumeSetMute` sets `volume = -96`. `LvmEffect_limitLevel` clamps `VC_EffectLevel` to a floor of -96. `Volume_getParameter` returns 0 for `VOLUME_PARAM_MAXLEVEL`.

##### Item 3: enabled-state toggles forcing a volume update

Not determined. `EffectBase::setEnabled_l` and `EffectBase::setEnabled` are verbatim and do not reference volume. `EffectModule::updateState()` and `EffectChain::process_l` (verbatim) reset volume on `updateState()` returning true, but the `updateState()` body that returns true was not confirmed. The `checkSuspendOnEffectEnabled` body is not in the readable range.

##### URLs read in this follow-up
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/services/audioflinger/Effects.cpp (offsets 70000 and 79500, plain text)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/services/audioflinger/Effects.cpp?format=TEXT (base64, offset 0 only; the remaining base64 pages were not read)
- https://android.googlesource.com/platform/frameworks/av/+/refs/heads/android14-release/media/libeffects/lvm/wrapper/Bundle/EffectBundle.cpp (offsets 90000 and 96000)

To close these gaps, the tool would need a window past about 79,900 characters of Effects.cpp and past about 96,000 characters of EffectBundle.cpp. The fetch tool does not return those regions as readable text. Decoding the remaining base64 pages (offset 39858 onward) by hand is not feasible for me, so a separate reader or a local git clone of android14-release would be the reliable route.

## The stock virtualizer's fades

*Read 2026-12-22.*

Short answer: the bundle's enable/disable is a flag flip with no fade code of its own. Any fade is inside the Concert Sound (LVCS) engine, via a variable-slope mixer whose time constant I could not get. I found no SamplesToExitCountVirt-driven fade-out.

(1) Enable crossfade and time constant
- [READ] LvmEffect_enable only sets the mode and recomputes the level: "ActiveParams.VirtualizerOperatingMode = LVM_MODE_ON;", then LVM_SetControlParameters, then LvmEffect_limitLevel. No ramp in the bundle.
- [READ] Virtualizer type is Concert Sound: "params.VirtualizerType = LVM_CONCERTSOUND;" (set at init, mode OFF).
- [READ] LVCS_Control on a mode change starts a reverb-delay timer: TimeInMs = ((DelaySize << 3 or << 2) / SamplingRate) + 1, then LVM_Timer_Init. DelaySize value not read.
- [READ] LVCS_BypassMixInit sets TransitionGain = EffectLevel/32767 only if OperatingMode == LVCS_ON and bTimerDone is set; otherwise 0. So the wet path is held at 0 until the timer completes, and the mixers use LVC_Mixer_SetTarget with LVCS_BYPASS_MIXER_TC.
- [READ] Time constant: LVCS_BYPASS_MIXER_TC is used throughout, but its value is NOT in any page I read. Time constant is unknown.
- [INFERENCE / unresolved] Enable may not ramp in at all from these pages. BypassMixInit is called at enable while bTimerDone is FALSE, so TransitionGain is 0. The re-init in LVCS_Process runs only if bTimerDone and MixerStream[1].CallbackSet == 0, but BypassMixInit itself sets CallbackSet = 1, and I found no code that clears it. So from the read code I cannot confirm the wet path ramps up after the timer. This needs checking against the full LVM/LVCS flow (or a device test) before relying on it.

(2) Disable: how long it keeps processing
- [READ] LvmEffect_disable sets "ActiveParams.VirtualizerOperatingMode = LVM_MODE_OFF;" with no counter.
- [READ] SamplesToExitCountVirt appears only in EffectCreate (set to 0) and EffectRelease (decrements NumberEffectsEnabled if > 0, then zeroes it). I found no use that sets it for a fade-out, and the summary of the last unread section also reports none.
- [READ] On disable, LVCS_Control sets MSTarget0 = 0 and MSTarget1 = MAX, and BypassMixInit sets TransitionGain = 0. The wet mixer is thus ramped to 0 by the mixer slope, with the same unknown time constant.
- [READ] LVCS_MixerCallback sets OperatingMode = LVCS_OFF when the on-to-off mixer ramp completes (headphone device, CallbackParam 0). LVCS_Process copies input straight through only once mode is OFF. So processing continues until the mixer ramp completes, not for a sample count.
- Duration: unknown. It equals the mixer time constant (not read) plus any timer wait. No number is stated.

(3) VirtualizerSetStrength smooth ramp?
- [READ, verbatim] VirtualizerSetStrength stores VirtStrengthSaved = strength, sets "ActiveParams.CS_EffectLevel = (int)((strength * 32767) / 1000);", calls LVM_SetControlParameters, then LvmEffect_limitLevel. No ramp in this function itself.
- [READ] Downstream, LVCS_Control's "EffectLevel changed" branch calls LVCS_BypassMixInit, which retargets the mixers with the slope time constant (so a change in EffectLevel is ramped, not stepped).
- [INFERENCE] That CS_EffectLevel becomes pParams->EffectLevel in LVCS is not read. If it does, strength changes are smoothed by the mixer, but only while mode is ON and the timer is done. Ramp length unknown.
- [READ] limitLevel is also called here and recomputes VC_EffectLevel (volume compensation). It applies LVM_SetVolumeNoSmoothing only on the first call (firstVolume flag), so the smoothing of later changes was not read.

(4) Latency and enable/disable jump
- [READ] LvmBundle_process calls LVM_Process directly on the block, with no extra buffer in the bundle.
- [READ] The reverb-delay timer is sized from DelaySize, which implies a delay line in the reverb path (inference that it is real algorithmic delay).
- [READ] LVCS_Process_CS mixes the processed output with pInput, a direct copy of the input, with no delay applied to the dry side. So if the wet path has group delay, the crossfade mixes misaligned signals.
- [INFERENCE] Any such delay is not quantified in the read code. A step or comb-like artifact during the crossfade is possible; the size is unknown. Latency values in the stereo enhancer, reverb and EQ were not read.

Also read (for the Virtualizer in the bundle): VirtualizerForceVirtualizationMode calls android::LvmEffect_enable / LvmEffect_disable on routing changes (temp disable), with no fade around them [READ].

Summary: no fade code in the bundle; LVCS uses a variable-slope mixer (time constant unknown); disable waits for mixer completion (not a sample counter); strength change is a level set that is only smoothed if LVCS maps it to EffectLevel (inference); delay is not quantified. The unresolved question is whether enable actually ramps in. If you need numbers, read LVCS_Tables.h / LVCS.h for LVCS_BYPASS_MIXER_TC and the top-level LVM.cpp flag mapping, or measure on a device.

## Silent equalizers on Xiaomi, and the bundle's volume flags

*Read 2026-12-19.*

**1. Spotify community thread (no sound with in-app equalizer)**

Summary (under 200 words):
- Devices and versions reported: Xiaomi 12 (Android 14, HyperOS 1.0.11, Spotify 8.9.66.543); Xiaomi 13 (Android 14, Spotify 8.9.68.456); Redmi Note 13 Pro 5G (Android 14, Spotify 8.9.70.556); other posters mention Xiaomi 12T Pro, Xiaomi 14, Xiaomi 10T Pro, Xiaomi 14T, and Redmi Note 10 Pro (Android version not given). Most reports are Xiaomi/Redmi phones, but the page does not say that every affected user is on Xiaomi.
- What happens: with the in-app equalizer on, the next track, a skip, or a seek is silent. The timeline keeps moving and the track appears to play. Toggling pause/play restores sound, and the problem persists after restarts. It occurs on wireless headphones (JLab, JBL speaker) and on the phone speaker. Disabling the equalizer removes it. One poster says a phone restart fixes it once, until the app is restarted.
- Cause and fix: none identified by the posters. Xiaomi is not named as the cause. Spotify staff (Ivelina, Eni, Yordan) asked for details and a screen recording, then said their tech team would investigate. Reinstalling, clearing cache and data, and updating the phone did not help. A user reports that turning the equalizer off fixed it. Another says the problem began after an app update.
- Dates: the earliest post's screenshot is dated 2024-08-17. The thread mentions "the last two Spotify updates", and no other post dates appear in the fetched text. No resolution is recorded.

**2. EffectBundle.cpp (AOSP NXP LVM bundle)**

(a) Descriptor flags. I read these directly in the verbatim part of the page. The model-extracted summary wrongly said the descriptors were beyond the truncation point. They are all in the first 40k characters.
- Virtualizer (gVirtualizerDescriptor): `(EFFECT_FLAG_TYPE_INSERT | EFFECT_FLAG_INSERT_LAST | EFFECT_FLAG_DEVICE_IND | EFFECT_FLAG_VOLUME_CTRL)`. Includes VOLUME_CTRL.
- Equalizer (gEqualizerDescriptor): `(EFFECT_FLAG_TYPE_INSERT | EFFECT_FLAG_INSERT_FIRST | EFFECT_FLAG_VOLUME_CTRL)`. Includes VOLUME_CTRL, and no DEVICE_IND.
- Bass boost (gBassBoostDescriptor): `(EFFECT_FLAG_TYPE_INSERT | EFFECT_FLAG_INSERT_FIRST | EFFECT_FLAG_DEVICE_IND | EFFECT_FLAG_VOLUME_CTRL)`. Includes VOLUME_CTRL.
- For comparison, the separate Volume effect (gVolumeDescriptor) also has VOLUME_CTRL.

(b) EFFECT_CMD_SET_VOLUME. The verbatim text does not reach the command dispatch or Volume_setParameter, so I cannot confirm which effect handles that command. The summary's description of VolumeSetVolumeLevel and VolumeSetMute is beyond the part I could verify, so treat it as unconfirmed. What I did verify: the bundle's LvmEffect_limitLevel() sets `VC_EffectLevel = volume - gainCorrection`, clamped at -96. So the bundle does apply volume itself, through the LVM volume-control parameter, using the stored `volume` field.

(c) Silence or zeros. In the verified part, LvmBundle_process() only calls LVM_Process() and does not zero the output. Enabling the virtualizer only sets VirtualizerOperatingMode to ON. The only verified path where the virtualizer affects level is in LvmEffect_limitLevel(), which adds a virtualizer term to the energy estimate. That can lower the VC level, down to the -96 clamp. Also, LvmBundle_init() sets SpeakerType to LVM_HEADPHONES. The summary's claims about device gating in VirtualizerIsDeviceSupported() and VirtualizerForceVirtualizationMode() are unverified, since that code is beyond the part I read. I found no mute or zeroing path in the verified code.
