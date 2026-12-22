package io.github.dragjon.eigentone.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dragjon.eigentone.R
import io.github.dragjon.eigentone.data.Repo
import io.github.dragjon.eigentone.data.RoomDesign
import io.github.dragjon.eigentone.data.Studio
import io.github.dragjon.eigentone.data.StudioLibrary
import io.github.dragjon.eigentone.data.StudioLibrary.Category
import io.github.dragjon.eigentone.data.StudioRoom
import io.github.dragjon.eigentone.engine.MonoSwitch
import io.github.dragjon.eigentone.engine.StudioFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Studio's library: recorded speakers, ready-made rooms, rooms of the user's own design and loaded files. Tapping one
 * plays through it at once, so it's judged on the music playing; nothing is kept until Use. A room can be adjusted
 * with a few sliders and saved as the user's own.
 */
@Composable
fun StudioLibraryScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val state by Repo.state.collectAsStateWithLifecycle()
    val shell by MonoSwitch.status.collectAsStateWithLifecycle()
    val before by rememberSaveable(stateSaver = PresetSaver) { mutableStateOf(Repo.state.value.current) }
    // Everything here is a preview until Use, so it isn't an undo step or kept if Android closes the app.
    var used by remember { mutableStateOf(false) }
    KeepSavedSound(remember { Repo.state.value })
    androidx.compose.runtime.DisposableEffect(Unit) {
        Repo.comparing.value = true
        onDispose {
            Repo.comparing.value = false
            if (!used) Repo.edit { before }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<Category?>(null) }
    var pickedId by rememberSaveable { mutableStateOf<String?>(null) }
    var adjusting by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf<RoomDesign?>(null) }
    var naming by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var filesChanged by remember { mutableIntStateOf(0) }
    val files = remember(filesChanged) { StudioFiles.loaded(context) }
    val rooms = state.studioRooms
    // Shown on the page, as this full screen sits outside the app's snackbar.
    var loadError by remember { mutableStateOf<String?>(null) }

    fun hear(id: String) {
        pickedId = id
        Repo.edit { p -> p.copy(tone = p.tone.copy(studio = id, studioMix = if (p.tone.studioMix < Studio.OFF) 1.0 else p.tone.studioMix)) }
    }

    fun restore() {
        Repo.edit { before }
        pickedId = null
        adjusting = false
        draft = null
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        loading = true
        loadError = null
        scope.launch {
            val result = withContext(Dispatchers.Default) { runCatching { StudioFiles.import(context, uri) } }
            loading = false
            filesChanged++
            result.onSuccess { id ->
                category = Category.YOUR_FILES
                hear(id)
                MonoSwitch.refresh()
            }.onFailure { loadError = it.message ?: it.javaClass.simpleName }
        }
    }

    fun goBack() = when {
        pickedId != null -> restore()
        category != null || query.isNotEmpty() -> { category = null; query = "" }
        else -> onClose()
    }
    BackHandler { goBack() }

    val searching = query.isNotBlank()
    val title = when {
        searching -> stringResource(R.string.ui_search_results)
        category != null -> categoryName(category!!)
        else -> stringResource(R.string.ui_studio_library)
    }
    val everything = remember(rooms, files) { Category.entries.flatMap { c -> StudioLibrary.idsIn(c, rooms, files).map { c to it } } }

    Column(
        Modifier
            .fillMaxSize()
            .background(Palette.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding(),
    ) {
        Row(Modifier.padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { goBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.ui_back), tint = Palette.Text)
            }
            Text(title, style = MaterialTheme.typography.titleLarge, color = Palette.Text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            InfoButton(Help.studioResponse)
        }
        val names = everything.associate { (_, id) -> id to studioName(id, rooms) }
        if (pickedId == null || !adjusting) {
            OutlinedTextField(
                colors = fieldColors(),
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                placeholder = { Text(stringResource(R.string.ui_studio_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.ui_clear_search)) }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            )
            if (!searching && category == null) {
                FirstPage(
                    Modifier.weight(1f),
                    counts = Category.entries.associateWith { StudioLibrary.idsIn(it, rooms, files).size },
                    onCategory = { category = it },
                    onDesign = {
                        val d = RoomDesign()
                        draft = d
                        adjusting = true
                        hear(d.id())
                    },
                )
            } else {
                val shown = if (searching) {
                    everything.filter { (_, id) -> names[id].orEmpty().contains(query.trim(), ignoreCase = true) }
                } else {
                    everything.filter { it.first == category }
                }
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 8.dp)) {
                    if (category == Category.YOUR_FILES && !searching) {
                        item(key = "load") {
                            Button(
                                onClick = { picker.launch(arrayOf("audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave")) },
                                enabled = !loading,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            ) { Text(stringResource(if (loading) R.string.ui_studio_loading else R.string.ui_studio_load)) }
                            loadError?.let { error ->
                                Text(
                                    stringResource(R.string.ui_studio_load_failed, error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Palette.Danger,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    if (category == Category.YOUR_ROOMS && !searching) {
                        item(key = "design") {
                            Button(
                                onClick = {
                                    val d = RoomDesign()
                                    draft = d
                                    adjusting = true
                                    hear(d.id())
                                },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            ) { Text(stringResource(R.string.ui_studio_design)) }
                        }
                    }
                    if (shown.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                stringResource(R.string.ui_studio_nothing_here),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Palette.TextDim,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    shown.forEach { (c, id) ->
                        item(key = "$c:$id") {
                            val mine = rooms.firstOrNull { it.design == id && c == Category.YOUR_ROOMS }
                            EntryRow(
                                name = names[id].orEmpty(),
                                detail = studioDetail(id),
                                selected = id == pickedId,
                                onDelete = when {
                                    mine != null -> { { Repo.update { s -> s.copy(studioRooms = s.studioRooms - mine) } } }
                                    c == Category.YOUR_FILES -> {
                                        {
                                            StudioFiles.delete(context, id)
                                            filesChanged++
                                            if (pickedId == id) restore()
                                        }
                                    }
                                    else -> null
                                },
                                onClick = {
                                    focus.clearFocus()
                                    draft = RoomDesign.parse(id)
                                    adjusting = false
                                    hear(id)
                                },
                            )
                        }
                    }
                }
            }
        }

        val picked = pickedId
        if (picked != null) {
            val mix = state.current.tone.studioMix
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (adjusting) Modifier.weight(1f) else Modifier)
                    .background(Palette.Surface)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 8.dp),
            ) {
                Text(
                    studioName(picked, rooms),
                    style = MaterialTheme.typography.titleMedium,
                    color = Palette.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                val silent = when {
                    !state.enabled -> stringResource(R.string.ui_eigentone_is_off_so_you_won)
                    state.bypass -> stringResource(R.string.ui_bypass_is_on_so_you_won)
                    !shell.stageReady -> stringResource(R.string.ui_crossfeed_needs_shell)
                    shell.studioError != null && shell.studioMix <= 0.0 -> stringResource(R.string.ui_studio_failed, shell.studioError.orEmpty())
                    else -> null
                }
                if (silent != null) {
                    Text(silent, style = MaterialTheme.typography.bodySmall, color = Palette.Text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                } else {
                    NothingPlayingHint(Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                }
                SliderSetting(
                    title = stringResource(R.string.ui_studio_mix),
                    tip = Help.studio,
                    readout = "${(mix * 100).roundToInt()}%",
                    value = mix.toFloat(),
                    range = 0f..1f,
                    default = 1f,
                    onChange = { v -> Repo.editTone { it.copy(studioMix = v.toDouble().coerceAtLeast(Studio.OFF)) } },
                )
                val design = draft
                if (design != null) {
                    if (adjusting) {
                        RoomSliders(design, onChange = { draft = it }, onFinished = { draft?.let { hear(it.id()) } })
                    } else {
                        TextButton(onClick = { adjusting = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text(stringResource(R.string.ui_studio_adjust))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = ::restore, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.ui_cancel)) }
                    if (design != null && rooms.none { it.design == design.id() }) {
                        FilledTonalButton(onClick = { naming = "" }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.ui_save), maxLines = 1) }
                    }
                    Button(
                        onClick = {
                            val id = design?.id() ?: picked
                            Repo.edit { before.copy(tone = before.tone.copy(studio = id, studioMix = Repo.state.value.current.tone.studioMix)) }
                            Repo.commit()
                            used = true
                            onClose()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.ui_use_this)) }
                }
            }
        }
    }

    naming?.let { name ->
        val design = draft
        AlertDialog(
            onDismissRequest = { naming = null },
            title = { Text(stringResource(R.string.ui_studio_save_room)) },
            text = {
                OutlinedTextField(
                    colors = fieldColors(),
                    value = name,
                    onValueChange = { naming = it.take(60) },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.ui_studio_room_name_hint)) },
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && design != null,
                    onClick = {
                        val id = design!!.id()
                        Repo.update { s -> s.copy(studioRooms = s.studioRooms + StudioRoom(java.util.UUID.randomUUID().toString(), name.trim(), id)) }
                        hear(id)
                        naming = null
                    },
                ) { Text(stringResource(R.string.ui_save)) }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text(stringResource(R.string.ui_cancel)) } },
        )
    }
}

/** The room's settings, each heard when let go of, as making a room takes a moment. */
@Composable
private fun RoomSliders(design: RoomDesign, onChange: (RoomDesign) -> Unit, onFinished: () -> Unit) {
    // Size on a log scale, so small rooms get as much of the slider as halls do.
    SliderSetting(
        title = stringResource(R.string.ui_room_size),
        tip = Help.roomDesign,
        readout = String.format(Locale.getDefault(), "%.0f m", design.sizeM),
        value = ln(design.sizeM).toFloat(),
        range = ln(RoomDesign.MIN_SIZE).toFloat()..ln(RoomDesign.MAX_SIZE).toFloat(),
        default = ln(RoomDesign().sizeM).toFloat(),
        onChange = { v -> onChange(design.copy(sizeM = exp(v.toDouble()), distanceM = design.distanceM.coerceAtMost(exp(v.toDouble()) * 0.5))) },
        onFinished = onFinished,
    )
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_room_decay),
        tip = Help.roomDesign,
        readout = String.format(Locale.getDefault(), "%.2f s", design.decayS),
        value = design.decayS.toFloat(),
        range = RoomDesign.MIN_DECAY.toFloat()..RoomDesign.MAX_DECAY.toFloat(),
        default = RoomDesign().decayS.toFloat(),
        onChange = { v -> onChange(design.copy(decayS = v.toDouble())) },
        onFinished = onFinished,
    )
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_room_brightness),
        tip = Help.roomDesign,
        readout = "${(design.brightness * 100).roundToInt()}%",
        value = design.brightness.toFloat(),
        range = 0f..1f,
        default = RoomDesign().brightness.toFloat(),
        onChange = { v -> onChange(design.copy(brightness = v.toDouble())) },
        onFinished = onFinished,
    )
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_room_distance),
        tip = Help.roomDesign,
        readout = String.format(Locale.getDefault(), "%.1f m", design.distanceM),
        value = design.distanceM.toFloat(),
        range = RoomDesign.MIN_DISTANCE.toFloat()..(design.sizeM * 0.5).coerceIn(1.0, RoomDesign.MAX_DISTANCE).toFloat(),
        default = RoomDesign().distanceM.toFloat().coerceAtMost((design.sizeM * 0.5).toFloat()),
        onChange = { v -> onChange(design.copy(distanceM = v.toDouble())) },
        onFinished = onFinished,
    )
    RowDivider()
    SliderSetting(
        title = stringResource(R.string.ui_room_spread),
        tip = Help.roomDesign,
        readout = "${design.spreadDeg.roundToInt()}°",
        value = design.spreadDeg.toFloat(),
        range = RoomDesign.MIN_SPREAD.toFloat()..RoomDesign.MAX_SPREAD.toFloat(),
        default = RoomDesign().spreadDeg.toFloat(),
        onChange = { v -> onChange(design.copy(spreadDeg = v.toDouble())) },
        onFinished = onFinished,
    )
}

@Composable
private fun FirstPage(modifier: Modifier, counts: Map<Category, Int>, onCategory: (Category) -> Unit, onDesign: () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Button(onClick = onDesign, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ui_studio_design)) }
        Spacer(Modifier.height(4.dp))
        Category.entries.chunked(2).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { c ->
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(PanelShape)
                            .background(Palette.Surface)
                            .clickable(role = Role.Button) { onCategory(c) }
                            .heightIn(min = 88.dp)
                            .padding(12.dp),
                    ) {
                        Text(categoryName(c), style = MaterialTheme.typography.titleSmall, color = Palette.Text)
                        Spacer(Modifier.height(2.dp))
                        Text(categoryDetail(c), style = MaterialTheme.typography.bodySmall, color = Palette.TextDim)
                        Spacer(Modifier.weight(1f))
                        Text("${counts[c] ?: 0}", style = Readout, color = Palette.TextDim, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                if (row.size < 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EntryRow(name: String, detail: String, selected: Boolean, onDelete: (() -> Unit)?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) Palette.LitFill.copy(alpha = QUIET_TINT) else Palette.Background)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.ui_hear, name), onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = if (onDelete == null) 12.dp else 0.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, color = if (selected) Palette.Lit else Palette.Text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = Palette.TextDim, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.ui_delete, name), tint = Palette.TextDim)
            }
        }
    }
}

@Composable
private fun categoryName(c: Category): String = stringResource(
    when (c) {
        Category.SPEAKERS -> R.string.ui_studio_cat_speakers
        Category.REAL -> R.string.ui_studio_cat_real
        Category.CHURCHES -> R.string.ui_studio_cat_churches
        Category.SMALL -> R.string.ui_studio_cat_small
        Category.MEDIUM -> R.string.ui_studio_cat_medium
        Category.LARGE -> R.string.ui_studio_cat_large
        Category.YOUR_ROOMS -> R.string.ui_studio_cat_your_rooms
        Category.YOUR_FILES -> R.string.ui_studio_cat_your_files
    },
)

@Composable
private fun categoryDetail(c: Category): String = stringResource(
    when (c) {
        Category.SPEAKERS -> R.string.ui_studio_cat_speakers_detail
        Category.REAL -> R.string.ui_studio_cat_real_detail
        Category.CHURCHES -> R.string.ui_studio_cat_churches_detail
        Category.SMALL -> R.string.ui_studio_cat_small_detail
        Category.MEDIUM -> R.string.ui_studio_cat_medium_detail
        Category.LARGE -> R.string.ui_studio_cat_large_detail
        Category.YOUR_ROOMS -> R.string.ui_studio_cat_your_rooms_detail
        Category.YOUR_FILES -> R.string.ui_studio_cat_your_files_detail
    },
)

/** What an impulse response is called, wherever it came from. */
@Composable
internal fun studioName(id: String, rooms: List<StudioRoom>): String {
    return when {
        id.isEmpty() -> stringResource(R.string.ui_studio_none)
        id.startsWith(Studio.BUILT_IN) -> when (id.removePrefix(Studio.BUILT_IN)) {
            Studio.SPEAKERS_ROOM -> stringResource(R.string.ui_studio_speakers_room)
            Studio.SPEAKERS_NEAR -> stringResource(R.string.ui_studio_speakers_near)
            else -> StudioLibrary.realOf(id)?.let { realString(it.key, false) }?.takeIf { it != 0 }?.let { stringResource(it) }
                ?: id.removePrefix(Studio.BUILT_IN)
        }
        id.startsWith(Studio.FILE) -> id.removePrefix(Studio.FILE)
        else -> rooms.firstOrNull { it.design == id }?.name
            ?: StudioLibrary.roomOf(id)?.let { room -> roomString(room.key, false).takeIf { it != 0 }?.let { stringResource(it) } }
            ?: stringResource(R.string.ui_studio_your_design)
    }
}

/** A line about an impulse response: for a room, its description or its size and reverb time. */
@Composable
private fun studioDetail(id: String): String {
    return when {
        id.startsWith(Studio.BUILT_IN) -> StudioLibrary.realOf(id)?.let { place ->
            val about = realString(place.key, true).takeIf { it != 0 }?.let { stringResource(it) }.orEmpty()
            stringResource(
                when (place.source) {
                    StudioLibrary.Source.MIT -> R.string.ui_studio_source_mit
                    StudioLibrary.Source.AACHEN -> R.string.ui_studio_source_aachen
                    StudioLibrary.Source.CREMONA -> R.string.ui_studio_source_cremona
                },
                about,
            )
        } ?: stringResource(
            if (id.endsWith(Studio.SPEAKERS_NEAR)) R.string.ui_studio_speakers_near_detail else R.string.ui_studio_speakers_room_detail,
        )
        id.startsWith(Studio.FILE) -> stringResource(R.string.ui_studio_file_detail)
        else -> {
            val d = RoomDesign.parse(id) ?: return ""
            val figures = stringResource(R.string.ui_room_figures, String.format(Locale.getDefault(), "%.0f", d.sizeM), String.format(Locale.getDefault(), "%.1f", d.decayS))
            StudioLibrary.roomOf(id)?.let { roomString(it.key, true) }?.takeIf { it != 0 }?.let { stringResource(it) + " " + figures } ?: figures
        }
    }
}

/** A ready-made room's name or description string, by its key, or 0. Listed, so resource shrinking keeps them. */
private fun roomString(key: String, detail: Boolean): Int = when (key) {
    "vocal_booth" -> if (detail) R.string.ui_room_vocal_booth_detail else R.string.ui_room_vocal_booth
    "bedroom" -> if (detail) R.string.ui_room_bedroom_detail else R.string.ui_room_bedroom
    "home_studio" -> if (detail) R.string.ui_room_home_studio_detail else R.string.ui_room_home_studio
    "living_room" -> if (detail) R.string.ui_room_living_room_detail else R.string.ui_room_living_room
    "kitchen" -> if (detail) R.string.ui_room_kitchen_detail else R.string.ui_room_kitchen
    "bathroom" -> if (detail) R.string.ui_room_bathroom_detail else R.string.ui_room_bathroom
    "rehearsal_room" -> if (detail) R.string.ui_room_rehearsal_room_detail else R.string.ui_room_rehearsal_room
    "classroom" -> if (detail) R.string.ui_room_classroom_detail else R.string.ui_room_classroom
    "jazz_club" -> if (detail) R.string.ui_room_jazz_club_detail else R.string.ui_room_jazz_club
    "live_room" -> if (detail) R.string.ui_room_live_room_detail else R.string.ui_room_live_room
    "garage" -> if (detail) R.string.ui_room_garage_detail else R.string.ui_room_garage
    "stairwell" -> if (detail) R.string.ui_room_stairwell_detail else R.string.ui_room_stairwell
    "recital_hall" -> if (detail) R.string.ui_room_recital_hall_detail else R.string.ui_room_recital_hall
    "opera_house" -> if (detail) R.string.ui_room_opera_house_detail else R.string.ui_room_opera_house
    "concert_hall" -> if (detail) R.string.ui_room_concert_hall_detail else R.string.ui_room_concert_hall
    "sports_hall" -> if (detail) R.string.ui_room_sports_hall_detail else R.string.ui_room_sports_hall
    "church" -> if (detail) R.string.ui_room_church_detail else R.string.ui_room_church
    "car_park" -> if (detail) R.string.ui_room_car_park_detail else R.string.ui_room_car_park
    "arena" -> if (detail) R.string.ui_room_arena_detail else R.string.ui_room_arena
    "cathedral" -> if (detail) R.string.ui_room_cathedral_detail else R.string.ui_room_cathedral
    else -> 0
}

/** A real place's name or description string, by its key, or 0. */
private fun realString(key: String, detail: Boolean): Int = when (key) {
    "small_bathroom" -> if (detail) R.string.ui_real_small_bathroom_detail else R.string.ui_real_small_bathroom
    "big_living_room" -> if (detail) R.string.ui_real_big_living_room_detail else R.string.ui_real_big_living_room
    "log_cabin" -> if (detail) R.string.ui_real_log_cabin_detail else R.string.ui_real_log_cabin
    "basement" -> if (detail) R.string.ui_real_basement_detail else R.string.ui_real_basement
    "home_garage" -> if (detail) R.string.ui_real_home_garage_detail else R.string.ui_real_home_garage
    "car" -> if (detail) R.string.ui_real_car_detail else R.string.ui_real_car
    "coffee_shop" -> if (detail) R.string.ui_real_coffee_shop_detail else R.string.ui_real_coffee_shop
    "wine_bar" -> if (detail) R.string.ui_real_wine_bar_detail else R.string.ui_real_wine_bar
    "sports_bar" -> if (detail) R.string.ui_real_sports_bar_detail else R.string.ui_real_sports_bar
    "billiards_room" -> if (detail) R.string.ui_real_billiards_room_detail else R.string.ui_real_billiards_room
    "bookstore" -> if (detail) R.string.ui_real_bookstore_detail else R.string.ui_real_bookstore
    "public_library" -> if (detail) R.string.ui_real_public_library_detail else R.string.ui_real_public_library
    "art_gallery" -> if (detail) R.string.ui_real_art_gallery_detail else R.string.ui_real_art_gallery
    "drama_studio" -> if (detail) R.string.ui_real_drama_studio_detail else R.string.ui_real_drama_studio
    "auditorium" -> if (detail) R.string.ui_real_auditorium_detail else R.string.ui_real_auditorium
    "cinema" -> if (detail) R.string.ui_real_cinema_detail else R.string.ui_real_cinema
    "hotel_ballroom" -> if (detail) R.string.ui_real_hotel_ballroom_detail else R.string.ui_real_hotel_ballroom
    "atrium" -> if (detail) R.string.ui_real_atrium_detail else R.string.ui_real_atrium
    "long_corridor" -> if (detail) R.string.ui_real_long_corridor_detail else R.string.ui_real_long_corridor
    "school_stairwell" -> if (detail) R.string.ui_real_school_stairwell_detail else R.string.ui_real_school_stairwell
    "stairwell" -> if (detail) R.string.ui_real_stairwell_detail else R.string.ui_real_stairwell
    "school_gym" -> if (detail) R.string.ui_real_school_gym_detail else R.string.ui_real_school_gym
    "swimming_pool" -> if (detail) R.string.ui_real_swimming_pool_detail else R.string.ui_real_swimming_pool
    "supermarket" -> if (detail) R.string.ui_real_supermarket_detail else R.string.ui_real_supermarket
    "food_court" -> if (detail) R.string.ui_real_food_court_detail else R.string.ui_real_food_court
    "train_station" -> if (detail) R.string.ui_real_train_station_detail else R.string.ui_real_train_station
    "subway_station" -> if (detail) R.string.ui_real_subway_station_detail else R.string.ui_real_subway_station
    "small_subway_station" -> if (detail) R.string.ui_real_small_subway_station_detail else R.string.ui_real_small_subway_station
    "subway_train" -> if (detail) R.string.ui_real_subway_train_detail else R.string.ui_real_subway_train
    "tram_shelter" -> if (detail) R.string.ui_real_tram_shelter_detail else R.string.ui_real_tram_shelter
    "forest" -> if (detail) R.string.ui_real_forest_detail else R.string.ui_real_forest
    "church_front" -> if (detail) R.string.ui_real_church_front_detail else R.string.ui_real_church_front
    "church_middle" -> if (detail) R.string.ui_real_church_middle_detail else R.string.ui_real_church_middle
    "church_back" -> if (detail) R.string.ui_real_church_back_detail else R.string.ui_real_church_back
    "chapel_nave" -> if (detail) R.string.ui_real_chapel_nave_detail else R.string.ui_real_chapel_nave
    "chapel_aisle" -> if (detail) R.string.ui_real_chapel_aisle_detail else R.string.ui_real_chapel_aisle
    "chapel_gallery" -> if (detail) R.string.ui_real_chapel_gallery_detail else R.string.ui_real_chapel_gallery
    else -> 0
}
