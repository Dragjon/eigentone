package io.github.dragjon.eigentone.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/**
 * Reads the saved state, part by part where the whole can't be read. One setting of a kind this version can't read, as
 * after a field's type changed, otherwise cost every preset (user report). Pure, so it can be unit tested.
 */
object StateReader {
    /** What was read, and the names of the parts that weren't. */
    data class Read(val state: AppState, val lost: List<String>)

    /** Null when [text] isn't a saved state at all. */
    fun read(text: String, json: Json): Read? {
        runCatching { json.decodeFromString(AppState.serializer(), text) }.getOrNull()?.let { return Read(it, emptyList()) }
        val root = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrNull() ?: return null
        val lost = mutableListOf<String>()
        val good = LinkedHashMap<String, JsonElement>()
        fun reads(name: String, value: JsonElement) =
            runCatching { json.decodeFromJsonElement(AppState.serializer(), JsonObject(mapOf(name to value))) }.isSuccess
        for ((name, value) in root) {
            if (reads(name, value)) {
                good[name] = value
            } else {
                lost += name
                // A list, such as the presets, keeps every entry that reads.
                if (value is JsonArray) good[name] = JsonArray(value.filter { reads(name, JsonArray(listOf(it))) })
            }
        }
        val state = runCatching { json.decodeFromJsonElement(AppState.serializer(), JsonObject(good)) }.getOrNull() ?: return null
        return Read(state, lost)
    }
}
