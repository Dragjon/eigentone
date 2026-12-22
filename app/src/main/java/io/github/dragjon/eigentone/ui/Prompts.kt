package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import io.github.dragjon.eigentone.R
import androidx.compose.ui.res.stringResource
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.AutoEqCatalog
import io.github.dragjon.eigentone.data.BuiltIns
import io.github.dragjon.eigentone.data.HeadphoneTargets
import io.github.dragjon.eigentone.data.CrashLog
import io.github.dragjon.eigentone.data.EngineStatus
import io.github.dragjon.eigentone.data.OutputInfo
import io.github.dragjon.eigentone.data.Profiles
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.ShareCode
import io.github.dragjon.eigentone.dsp.AutoEqParser
import io.github.dragjon.eigentone.engine.MediaWatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val EARBUD_EQ_PROMPT = "earbud-eq"
private fun correctionPrompt(outputKey: String) = "correction:$outputKey"

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PromptCard(title: String, body: String, problem: String? = null, actions: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Palette.SurfaceHigh)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Palette.Text)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = Palette.TextDim)
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.Danger) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
    }
}

/**
 * Offers help that depends on what's connected, one card at a time: a correction for these headphones,
 * then a reminder about EQ built into the headphones themselves.
 */
@Composable
fun OutputPrompts(state: AppState) {
    val output by Repo.output.collectAsStateWithLifecycle()
    // Held here rather than in the card: picking a target changes the sound, which stops the card being
    // offered, and the tuner must stay open through that.
    var tuning by rememberSaveable { mutableStateOf(false) }
    if (tuning) {
        CorrectionTuner(onDismiss = {
            tuning = false
            // Once the targets have been compared, the card has done its job.
            Repo.dismissPrompt(targetPrompt(output.key))
        })
    }
    // Here for the same reason: trying a correction from the list stopped the card being offered, which closed the list
    // and its comparison of measurements with it.
    var searching by rememberSaveable { mutableStateOf(false) }
    if (searching) {
        AutoEqDialog(onDismiss = { searching = false }) {
            searching = false
            Repo.assignToOutput(output.key, Repo.state.value.current.id)
        }
    }
    if (!state.enabled || !Profiles.supportsModes(output.key)) return
    val needsCorrection = correctionPrompt(output.key) !in state.dismissedPrompts &&
        Profiles.presetIdFor(state, output.key) == null &&
        !state.current.filters.any { it.gainDb != 0.0 } && state.current.tone.importedCurve.isEmpty()
    when {
        needsCorrection -> CorrectionPrompt(output) { searching = true }
        targetPrompt(output.key) !in state.dismissedPrompts &&
            HeadphoneTargets.worthSuggesting(state.current.tone, state.current.id) && !tuning -> TargetPrompt(output) { tuning = true }
        output.key.startsWith("Bluetooth") && EARBUD_EQ_PROMPT !in state.dismissedPrompts -> {
            PromptCard(
                stringResource(R.string.ui_your_headphones_may_have_their_own_eq),
                stringResource(R.string.ui_eq_in_a_headphone_app_such),
            ) {
                Button(onClick = { Repo.dismissPrompt(EARBUD_EQ_PROMPT) }) { Text(stringResource(R.string.ui_got_it)) }
            }
        }
    }
}

/** Corrections are applied as published, so this says when that leaves far less bass than most people prefer. */
@Composable
private fun TargetPrompt(output: OutputInfo, onTune: () -> Unit) {
    PromptCard(stringResource(R.string.ui_target_prompt_title), stringResource(R.string.ui_target_prompt_body)) {
        Button(onClick = onTune) { Text(stringResource(R.string.ui_target_prompt_action)) }
        TextButton(onClick = { Repo.dismissPrompt(targetPrompt(output.key)) }) { Text(stringResource(R.string.ui_not_now)) }
    }
}

private fun targetPrompt(outputKey: String) = "target:$outputKey"

@Composable
private fun CorrectionPrompt(output: OutputInfo, onSearch: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun useCorrection() {
        busy = true
        problem = null
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val entries = AutoEqCatalog.loadIndex(context.cacheDir)
                    val entry = AutoEqCatalog.bestMatch(entries, output.label) ?: return@runCatching null
                    val parsed = AutoEqParser.parse(AutoEqCatalog.loadProfile(entry)) ?: return@runCatching null
                    Triple(entry, parsed, AutoEqCatalog.loadCorrectionInfo(entry))
                }
            }
            busy = false
            found.fold(
                onSuccess = { match ->
                    if (match == null) {
                        onSearch()
                    } else {
                        Repo.importPreset(match.first.title, match.second, match.third)
                        Repo.assignToOutput(output.key, Repo.state.value.current.id)
                    }
                },
                onFailure = { problem = appText(R.string.ui_couldn_t_get_the_headphone_list) },
            )
        }
    }

    PromptCard(
        stringResource(R.string.ui_correct, output.label),
        stringResource(R.string.ui_a_correction_evens_out_these_headphones),
        problem = problem,
    ) {
        Button(
            enabled = !busy,
            onClick = ::useCorrection,
        ) { Text(if (busy) stringResource(R.string.ui_looking) else stringResource(R.string.ui_find_a_correction)) }
        TextButton(enabled = !busy, onClick = { Repo.dismissPrompt(correctionPrompt(output.key)) }) { Text(stringResource(R.string.ui_not_now)) }
    }
}

/** Sharing, and adding a sound someone else shared. */
@Composable
fun ShareRows(snack: (String) -> Unit) {
    val context = LocalContext.current
    var pasting by remember { mutableStateOf(false) }
    RowDivider()
    ActionRow(stringResource(R.string.ui_share_this_sound), Help.share) {
        val preset = Repo.state.value.current
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "${preset.name} for Eigentone")
            .putExtra(Intent.EXTRA_TEXT, ShareCode.encode(preset))
        context.startActivity(Intent.createChooser(send, appText(R.string.ui_share, preset.name)))
    }
    RowDivider()
    ActionRow(stringResource(R.string.ui_add_a_shared_sound), Help.addShared) { pasting = true }
    if (pasting) {
        var code by remember { mutableStateOf("") }
        var failed by remember { mutableStateOf(false) }
        MotionDialog(
            onDismissRequest = { pasting = false },
            containerColor = Palette.Tooltip,
            title = { Text(stringResource(R.string.ui_add_a_shared_sound)) },
            text = {
                OutlinedTextField(colors = fieldColors(), 
                    value = code,
                    onValueChange = {
                        code = it
                        failed = false
                    },
                    label = { Text(stringResource(R.string.ui_share_code)) },
                    isError = failed,
                    supportingText = if (failed) ({ Text(stringResource(R.string.ui_that_isn_t_a_valid_share_code)) }) else null,
                    maxLines = 5,
                )
            },
            confirmButton = {
                TextButton(enabled = code.isNotBlank(), onClick = {
                    if (Repo.importShareCode(code)) {
                        pasting = false
                        snack(appText(R.string.ui_added, Repo.state.value.current.name))
                    } else {
                        failed = true
                    }
                }) { Text(stringResource(R.string.ui_add)) }
            },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

fun appLabel(context: Context, packageName: String): String = runCatching {
    val manager = context.packageManager
    manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
}.getOrDefault(packageName)

/**
 * The way past Android's restricted setting, all at once: what blocks it, then both steps, each with a button to its
 * screen. Xiaomi's App info has Allow restricted settings as the last row of the page, where stock Android puts it
 * under ⋮ (seen on a Redmi Note 12).
 */
@Composable
fun RestrictedAccessSteps() {
    val context = LocalContext.current
    val xiaomi = android.os.Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)
    // One panel, set apart from the explanation above it, with each step a row that opens its own screen, so the
    // steps read as a short list rather than a wall of text and buttons (user report: cluttered).
    Column(
        Modifier
            .fillMaxWidth()
            .clip(PanelShape)
            .background(Palette.Surface)
            .padding(vertical = 12.dp),
    ) {
        Text(
            stringResource(R.string.ui_media_restricted),
            style = MaterialTheme.typography.bodyMedium,
            color = Palette.Text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        RestrictedStep(
            1,
            stringResource(R.string.ui_media_restricted_step1),
            stringResource(if (xiaomi) R.string.ui_media_restricted_where_xiaomi else R.string.ui_media_restricted_where),
        ) { context.startActivity(MediaWatcher.appInfoIntent(context)) }
        RestrictedStep(2, stringResource(R.string.ui_media_restricted_step2), stringResource(R.string.ui_media_restricted_step2_where)) {
            context.startActivity(MediaWatcher.accessIntent())
        }
        Text(
            stringResource(R.string.ui_media_restricted_missing),
            style = MaterialTheme.typography.bodySmall,
            color = Palette.TextDim,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RestrictedStep(number: Int, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(Palette.LitFill),
            contentAlignment = Alignment.Center,
        ) { Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = Palette.OnLit) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = Palette.Text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = Palette.TextDim,
            modifier = Modifier.padding(start = 8.dp).size(20.dp),
        )
    }
}

/** Lets each music or video app have its own preset. Needs access that Android treats as sensitive. */
@Composable
fun PerAppSection(state: AppState) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(MediaWatcher.isAllowed(context)) }
    var restricted by remember { mutableStateOf(MediaWatcher.restricted(context)) }
    LifecycleResumeEffect(Unit) {
        allowed = MediaWatcher.isAllowed(context)
        restricted = MediaWatcher.restricted(context)
        onPauseOrDispose { }
    }
    val playing by Repo.playingApp.collectAsStateWithLifecycle()

    SettingsSection(stringResource(R.string.ui_per_app_presets), tip = Help.perApp) {
        if (!allowed && restricted) {
            SettingBlock { RestrictedAccessSteps() }
            return@SettingsSection
        }
        if (!allowed) {
            ActionRow(
                stringResource(R.string.ui_allow_per_app_presets),
                Help.perAppAccess,
                detail = stringResource(R.string.ui_android_lists_this_under_notification_ac),
            ) { context.startActivity(MediaWatcher.accessIntent()) }
            return@SettingsSection
        }
        // Each app's preset is chosen from the list, as a device's is, without changing the sound in use. Making the
        // wanted preset the one in use first, then assigning it, was hard to follow, and with a device's preset it
        // replaced or doubled the device's own (user report).
        var adding by remember { mutableStateOf(false) }
        var choosingFor by remember { mutableStateOf<String?>(null) }
        ActionRow(
            stringResource(R.string.ui_app_preset_add),
            Help.perApp,
            detail = stringResource(R.string.ui_app_preset_add_detail),
        ) { adding = true }
        if (state.appProfiles.isNotEmpty()) RowGroup {
            state.appProfiles.entries.forEachIndexed { index, (packageName, presetId) ->
                if (index > 0) RowDivider()
                val name = Repo.findPreset(presetId)?.name
                val press = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(interactionSource = press, indication = null, role = androidx.compose.ui.semantics.Role.Button) { choosingFor = packageName }
                        .insetPress(press)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(appLabel(context, packageName), style = MaterialTheme.typography.bodyLarge, color = Palette.Text)
                        Text(
                            when {
                                name == null -> stringResource(R.string.ui_preset_was_deleted)
                                state.stackAppPresets -> stringResource(R.string.ui_app_preset_adds, name)
                                else -> stringResource(R.string.ui_app_preset_replaces, name)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (packageName == playing) Palette.Lit else Palette.TextDim,
                        )
                    }
                    TextButton(onClick = { Repo.assignToApp(packageName, null) }, danger = true) { Text(stringResource(R.string.ui_clear)) }
                }
            }
        }
        // Layering keeps the device's preset and adds the app's over it, so an app can be tuned relative to everything
        // else without losing the headphones' own preset (tester feedback). With its choice, in one group.
        RowGroup {
        SwitchSetting(
            stringResource(R.string.ui_stack_app_presets),
            Help.stackApps,
            state.stackAppPresets,
            detail = stringResource(if (state.stackAppPresets) R.string.ui_stack_app_presets_on else R.string.ui_stack_app_presets_off),
        ) { Repo.setStacking(it) }
        if (state.stackAppPresets) {
            val methods = io.github.dragjon.eigentone.data.StackMethod.entries
            SettingBlock {
                SettingLabel(stringResource(R.string.ui_stack_method), Help.stackMethod)
                SlidingToggle(
                    options = methods.map { ToggleOption(stringResource(stackMethodLabel(it))) },
                    selected = methods.indexOf(state.stackMethod),
                    onSelect = { i -> Repo.update { it.copy(stackMethod = methods[i]) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
                Text(
                    stringResource(stackMethodDetail(state.stackMethod)),
                    style = MaterialTheme.typography.bodySmall,
                    color = Palette.TextDim,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        }
        if (adding) {
            ChooseAppDialog(
                taken = state.appProfiles.keys,
                onDismiss = { adding = false },
            ) { packageName ->
                adding = false
                choosingFor = packageName
            }
        }
        choosingFor?.let { packageName ->
            AssignPresetDialog(
                state,
                appLabel(context, packageName),
                assignedId = state.appProfiles[packageName],
                onDismiss = { choosingFor = null },
            ) { preset ->
                choosingFor = null
                Repo.assignToApp(packageName, preset.id)
            }
        }
    }
}

/**
 * The apps to choose from when adding an app's preset: those heard playing lately first, then every app with a
 * launcher icon, so one can be set up without playing it first. Apps that already have a preset aren't offered.
 */
@Composable
private fun ChooseAppDialog(taken: Set<String>, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val recent by Repo.recentApps.collectAsStateWithLifecycle()
    var all by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        all = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val manager = context.packageManager
            val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
            manager.queryIntentActivities(launcher, 0)
                .map { it.activityInfo.packageName }
                .distinct()
                .filter { it != context.packageName }
                .map { it to appLabel(context, it) }
                .sortedBy { it.second.lowercase() }
        }
    }
    val lately = recent.filter { it !in taken && it != context.packageName }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_app_preset_choose_app)) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 440.dp)) {
                fun heading(text: Int) = item(key = "h$text") {
                    Text(
                        stringResource(text).uppercase(),
                        style = PanelLegendSmall,
                        color = Palette.TextDim,
                        modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                if (lately.isNotEmpty()) {
                    heading(R.string.ui_app_preset_recent)
                    items(lately.size, key = { "r" + lately[it] }) { i -> AppChoice(appLabel(context, lately[i])) { onPick(lately[i]) } }
                }
                val rest = all?.filter { it.first !in taken && it.first !in lately }
                heading(R.string.ui_app_preset_all_apps)
                if (rest == null) {
                    item(key = "loading") {
                        Text(
                            stringResource(R.string.ui_app_preset_loading),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextDim,
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp),
                        )
                    }
                } else {
                    items(rest.size, key = { "a" + rest[it].first }) { i -> AppChoice(rest[i].second) { onPick(rest[i].first) } }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_cancel)) } },
    )
}

@Composable
private fun AppChoice(label: String, onClick: () -> Unit) {
    androidx.compose.material3.DropdownMenuItem(
        modifier = Modifier.fillMaxWidth().menuPress(),
        contentPadding = MenuItemPadding,
        text = { Text(label, style = MaterialTheme.typography.bodyLarge, color = Palette.Text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        onClick = onClick,
    )
}

private fun stackMethodLabel(method: io.github.dragjon.eigentone.data.StackMethod): Int = when (method) {
    io.github.dragjon.eigentone.data.StackMethod.ADD -> R.string.ui_stack_add
    io.github.dragjon.eigentone.data.StackMethod.SOFTENED -> R.string.ui_stack_softened
    io.github.dragjon.eigentone.data.StackMethod.LARGER -> R.string.ui_stack_larger
}

private fun stackMethodDetail(method: io.github.dragjon.eigentone.data.StackMethod): Int = when (method) {
    io.github.dragjon.eigentone.data.StackMethod.ADD -> R.string.ui_stack_add_detail
    io.github.dragjon.eigentone.data.StackMethod.SOFTENED -> R.string.ui_stack_softened_detail
    io.github.dragjon.eigentone.data.StackMethod.LARGER -> R.string.ui_stack_larger_detail
}

/** What to send when something goes wrong, and anything else that might be interfering. */
@Composable
fun DiagnosticsSection(status: EngineStatus, output: OutputInfo, onConsole: () -> Unit) {
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.read(context)) }
    val rivals = remember { otherEffectApps(context) }
    var copied by remember { mutableStateOf(false) }
    // "Copied" is a moment's confirmation, so the row goes back to saying what it does.
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }

    SettingsSection(stringResource(R.string.ui_troubleshooting), contents = stringResource(R.string.ui_fold_troubleshooting)) {
        if (!status.hasControl && rivals.isNotEmpty()) {
            Text(
                stringResource(R.string.ui_another_audio_app_has_control_try, rivals.joinToString()),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.Danger,
                modifier = Modifier.padding(16.dp),
            )
            RowDivider()
        }
        ActionRow(
            if (copied) stringResource(R.string.ui_copied) else stringResource(R.string.ui_copy_status_details),
            Help.diagnostics,
            opens = false,
            actionIcon = androidx.compose.ui.res.painterResource(R.drawable.ic_copy),
        ) {
            val text = buildList {
                add(CrashLog.deviceSummary(context))
                add("Running: ${status.running}, mode: ${status.mode}, bands: ${status.bandCount}, accepted: ${status.readback ?: "not checked"}")
                add("In control: ${status.hasControl}, repairs: ${status.rebuilds}")
                add("Output: ${output.key}")
                status.error?.let { add("Error: $it") }
                status.spatialError?.let { add("Surround: $it") }
                if (rivals.isNotEmpty()) add(appText(R.string.ui_other_audio_effect_apps, rivals.joinToString()))
            }.joinToString("\n")
            context.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Eigentone status", text))
            copied = true
        }
        RowDivider()
        ActionRow(stringResource(R.string.ui_debug_console), Help.console, detail = stringResource(R.string.ui_debug_console_detail), onClick = onConsole)
        crash?.let { report ->
            RowDivider()
            ActionRow(stringResource(R.string.ui_share_crash_report), Help.crashReport, detail = stringResource(R.string.ui_eigentone_crashed_recently_nothing_is_se)) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Eigentone crash report")
                    .putExtra(Intent.EXTRA_TEXT, report)
                context.startActivity(Intent.createChooser(send, appText(R.string.ui_share_crash_report)))
            }
            RowDivider()
            ActionRow(stringResource(R.string.ui_delete_crash_report), Help.crashReport, opens = false, danger = true) {
                CrashLog.clear(context)
                crash = null
            }
        }
    }
}

private fun otherEffectApps(context: Context): List<String> {
    val manager = context.packageManager
    val panels = manager.queryIntentActivities(
        Intent("android.media.action.DISPLAY_AUDIO_EFFECT_CONTROL_PANEL"),
        PackageManager.MATCH_ALL,
    )
    return panels.map { it.activityInfo.packageName }
        .distinct()
        .filter { it != context.packageName }
        .map { appLabel(context, it) }
}
