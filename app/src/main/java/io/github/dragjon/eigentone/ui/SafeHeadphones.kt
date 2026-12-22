package io.github.dragjon.eigentone.ui

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.AppState
import io.github.dragjon.eigentone.data.HeadphoneLevels
import io.github.dragjon.eigentone.data.HeadphoneModel
import io.github.dragjon.eigentone.data.Repo
import java.util.Locale
import kotlin.math.roundToInt

/** Voltages offered for the phone's output: Europe's typical, most others', and a strong adapter's. */
private val VOLT_CHOICES = listOf(0.5, 1.0, 2.0)
private const val TRIM_RANGE_DB = 15f
private const val PICKER_LIST_MAX_DP = 360

/**
 * Safe volume's rows for which headphones these are (user request: per model where open data has it): the model, the
 * phone's output for wired ones, and a correction for anyone who knows better. Kept at once: they change an estimate,
 * not the sound, so there's nothing to hear and save.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeadphoneRows(
    state: AppState,
    outputKey: String,
    wired: Boolean,
    reference: HeadphoneLevels.Reference,
    models: List<HeadphoneModel>,
    names: List<String>,
    volts: Double,
    autoVolts: Double,
    trim: Double,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val picked = when (reference.source) {
        HeadphoneLevels.Source.MODEL -> stringResource(R.string.ui_safe_headphones_model, reference.model!!.name, reference.fullDba.roundToInt())
        HeadphoneLevels.Source.KIDS -> stringResource(R.string.ui_safe_headphones_kids)
        else -> stringResource(R.string.ui_safe_headphones_typical)
    }
    val detail = if (trim == 0.0) picked else stringResource(R.string.ui_safe_headphones_adjusted, picked, signedDb(trim, decimals = 0))
    ActionRow(stringResource(R.string.ui_safe_headphones), Help.safeHeadphones, detail = detail) { picking = true }
    if (wired) {
        RowDivider()
        SettingBlock(stringResource(R.string.ui_safe_phone_output)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoltChip(stringResource(R.string.ui_safe_output_auto, voltsText(autoVolts)), state.phoneOutputVolts <= 0.0) {
                    Repo.update { it.copy(phoneOutputVolts = 0.0) }
                }
                VOLT_CHOICES.forEach { v ->
                    VoltChip(stringResource(R.string.ui_safe_output_volts, voltsText(v)), state.phoneOutputVolts == v) {
                        Repo.update { it.copy(phoneOutputVolts = v) }
                    }
                }
            }
            Text(
                stringResource(R.string.ui_safe_output_detail),
                style = MaterialTheme.typography.bodySmall,
                color = Palette.TextDim,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
    if (picking) {
        HeadphonePicker(outputKey, state.headphoneProfiles[outputKey], wired, models, names, volts, trim) { picking = false }
    }
}

/** Where the full-volume figure comes from, said under it in the sum. */
@Composable
internal fun sourceText(reference: HeadphoneLevels.Reference): String = when (reference.source) {
    HeadphoneLevels.Source.TYPICAL_BLUETOOTH -> stringResource(R.string.ui_safe_source_bluetooth)
    HeadphoneLevels.Source.TYPICAL_WIRED -> stringResource(R.string.ui_safe_source_wired)
    HeadphoneLevels.Source.KIDS -> stringResource(R.string.ui_safe_source_kids)
    HeadphoneLevels.Source.MODEL -> {
        val model = reference.model!!
        val text = stringResource(
            R.string.ui_safe_source_model,
            model.name,
            String.format(Locale.getDefault(), "%.1f", model.sensitivityDbV),
            voltsText(reference.volts ?: 0.0),
        )
        if (reference.matched) text + " " + stringResource(R.string.ui_safe_source_matched) else text
    }
}

private fun voltsText(v: Double): String =
    if (v == v.roundToInt().toDouble()) v.roundToInt().toString() else String.format(Locale.getDefault(), "%.1f", v)

@Composable
private fun VoltChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Palette.LitFill.copy(alpha = QUIET_TINT),
            selectedLabelColor = Palette.LitBright,
            labelColor = Palette.Text,
        ),
    )
}

/**
 * Picks the headphones: found from the correction preset, typical, children's, or, for wired ones, a model from the
 * open data, searched by name. Bluetooth ones get no model list, and say why: a model's sensitivity doesn't set their
 * top volume, their own amplifier does.
 */
@Composable
private fun HeadphonePicker(
    outputKey: String,
    choice: String?,
    wired: Boolean,
    models: List<HeadphoneModel>,
    names: List<String>,
    volts: Double,
    trim: Double,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(query, models) { HeadphoneLevels.search(query, models).sortedBy { it.name.lowercase() } }
    val matched = remember(names, models) { names.firstNotNullOfOrNull { HeadphoneLevels.match(it, models) } }
    fun pick(id: String?) {
        Repo.update { s -> s.copy(headphoneProfiles = if (id == null) s.headphoneProfiles - outputKey else s.headphoneProfiles + (outputKey to id)) }
        onDismiss()
    }
    MotionDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ui_safe_headphones)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Kept with the choice of headphones it corrects (tester feedback), applied as it's dragged.
                TrimControl(outputKey, trim)
                // Space rather than a line: the panels' line colour all but disappears on a dialog, and showed as a stray
                // mark above the first choice (user feedback).
                androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
                if (wired) {
                    PickRow(
                        if (matched != null) {
                            stringResource(R.string.ui_safe_headphones_auto) + ": " + matched.name
                        } else {
                            stringResource(R.string.ui_safe_headphones_auto_none)
                        },
                        choice == null,
                    ) { pick(null) }
                }
                PickRow(stringResource(R.string.ui_safe_headphones_typical), choice == HeadphoneLevels.TYPICAL || (!wired && choice == null)) {
                    pick(if (wired) HeadphoneLevels.TYPICAL else null)
                }
                PickRow(stringResource(R.string.ui_safe_headphones_kids), choice == HeadphoneLevels.KIDS) { pick(HeadphoneLevels.KIDS) }
                if (!wired) {
                    Text(
                        stringResource(R.string.ui_safe_headphones_bluetooth_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextDim,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                } else {
                    OutlinedTextField(
                        colors = fieldColors(),
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.ui_safe_headphones_search)) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    )
                    if (found.isEmpty()) {
                        Text(
                            stringResource(R.string.ui_safe_headphones_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = Palette.TextDim,
                        )
                    }
                    LazyColumn(Modifier.heightIn(max = PICKER_LIST_MAX_DP.dp)) {
                        items(found, key = { it.id }) { model ->
                            PickRow(
                                stringResource(
                                    R.string.ui_safe_headphones_model,
                                    model.name,
                                    HeadphoneLevels.wiredFullDba(model, volts).roundToInt(),
                                ),
                                choice == model.id,
                            ) { pick(model.id) }
                        }
                    }
                    Text(
                        stringResource(R.string.ui_safe_headphones_count, models.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = Palette.TextDim,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_done)) } },
    )
}

/** How much louder or quieter these headphones are than estimated, in whole dB. */
@Composable
private fun TrimControl(outputKey: String, trim: Double) {
    // The app's own slider, as everywhere else. It brings its own side padding, which the dialog already has, so it's
    // widened by that much to line up with the rows below.
    Box(
        Modifier.layout { measurable, constraints ->
            val extra = (SLIDER_SIDE_DP * 2).dp.roundToPx()
            val wider = constraints.copy(
                minWidth = constraints.minWidth + extra,
                maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth + extra else constraints.maxWidth,
            )
            val placeable = measurable.measure(wider)
            layout(placeable.width - extra, placeable.height) { placeable.place(-extra / 2, 0) }
        },
    ) {
        SliderSetting(
            title = stringResource(R.string.ui_safe_trim),
            tip = Help.safeTrim,
            readout = signedDb(trim, decimals = 0),
            value = trim.toFloat(),
            range = -TRIM_RANGE_DB..TRIM_RANGE_DB,
            default = 0f,
            origin = 0f,
            detail = stringResource(R.string.ui_safe_trim_detail),
            onChange = { v ->
                val db = v.roundToInt().toDouble()
                Repo.update { s -> s.copy(headphoneTrims = if (db == 0.0) s.headphoneTrims - outputKey else s.headphoneTrims + (outputKey to db)) }
            },
        )
    }
}

/** The side padding [SliderSetting] brings. */
private const val SLIDER_SIDE_DP = 16

@Composable
private fun PickRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = Palette.Lit, unselectedColor = Palette.TextDim),
        )
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Palette.Text, modifier = Modifier.padding(start = 12.dp))
    }
}
