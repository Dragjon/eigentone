package io.github.dragjon.eigentone.data

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Reads the saved state and backups, piece by piece where the whole can't be read. One setting of a kind this version
 * can't read, as after a field's type changed, otherwise cost every preset (user report). Only the value that won't
 * read is dropped, however deep: a preset with one bad effect keeps its name, its filters and every other effect. Pure,
 * so it can be unit tested.
 */
object StateReader {
    /** What was read, and where the parts that weren't are, such as `presets[2].tone.mono`. */
    data class Read<T>(val state: T, val lost: List<String>)

    /** Null when [text] isn't a saved state at all. */
    fun read(text: String, json: Json): Read<AppState>? = read(text, json, AppState.serializer())

    @OptIn(ExperimentalSerializationApi::class)
    fun <T> read(text: String, json: Json, reader: DeserializationStrategy<T>): Read<T>? {
        runCatching { json.decodeFromString(reader, text) }.getOrNull()?.let { return Read(it, emptyList()) }
        val root = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull() ?: return null
        val lost = mutableListOf<String>()
        val good = keep(root, reader.descriptor, "", lost) { runCatching { json.decodeFromJsonElement(reader, it) }.isSuccess } ?: return null
        val state = runCatching { json.decodeFromJsonElement(reader, good) }.getOrNull() ?: return null
        return Read(state, lost)
    }

    /**
     * As much of [value] as [reads], or null when none of it does. [reads] tries a value in its place in the whole, so
     * each piece is judged by the same reader as everything else.
     */
    @OptIn(ExperimentalSerializationApi::class)
    private fun keep(value: JsonElement, shape: SerialDescriptor, path: String, lost: MutableList<String>, reads: (JsonElement) -> Boolean): JsonElement? {
        if (reads(value)) return value
        val kept: JsonElement? = when {
            value is JsonObject && shape.kind == StructureKind.CLASS -> keepFields(value, shape, path, lost, reads)
            value is JsonObject && shape.kind == StructureKind.MAP -> {
                val entries = LinkedHashMap<String, JsonElement>()
                for ((name, entry) in value) {
                    keep(entry, shape.getElementDescriptor(1), "$path[$name]", lost) { reads(JsonObject(mapOf(name to it))) }?.let { entries[name] = it }
                }
                JsonObject(entries)
            }
            // Faders go by their place, so without one the rest would each move to the wrong frequency.
            value is JsonArray && shape.kind == StructureKind.LIST && shape.getElementDescriptor(0).kind == PrimitiveKind.DOUBLE -> null
            value is JsonArray && shape.kind == StructureKind.LIST -> JsonArray(
                value.mapIndexedNotNull { i, entry -> keep(entry, shape.getElementDescriptor(0), "$path[$i]", lost) { reads(JsonArray(listOf(it))) } },
            )
            else -> null
        }
        if (kept != null && reads(kept)) return kept
        lost += path
        return null
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun keepFields(value: JsonObject, shape: SerialDescriptor, path: String, lost: MutableList<String>, reads: (JsonElement) -> Boolean): JsonObject? {
        fun at(name: String) = if (path.isEmpty()) name else "$path.$name"
        fun place(name: String) = (0 until shape.elementsCount).firstOrNull { shape.getElementName(it) == name }
        val (optional, needed) = value.entries.partition { (name, _) -> place(name)?.let(shape::isElementOptional) ?: true }
        // What it can't do without comes first, such as a preset's id and name, so the rest can be tried beside it.
        val fields = LinkedHashMap<String, JsonElement>()
        needed.forEach { (name, field) -> fields[name] = field }
        if (!reads(JsonObject(fields))) {
            for ((name, field) in needed) {
                val part = keep(field, shape.getElementDescriptor(place(name)!!), at(name), mutableListOf()) { reads(JsonObject(fields + (name to it))) } ?: continue
                fields[name] = part
                lost += at(name)
                break
            }
            if (!reads(JsonObject(fields))) return null
        }
        // Tried beside those alone, as fields don't depend on each other, rather than reading all that's kept each time.
        val base = JsonObject(LinkedHashMap(fields))
        for ((name, field) in optional) {
            // One this version doesn't know is ignored by the reader too.
            val child = place(name)?.let(shape::getElementDescriptor) ?: continue
            keep(field, child, at(name), lost) { reads(JsonObject(base + (name to it))) }?.let { fields[name] = it }
        }
        return JsonObject(fields)
    }
}
