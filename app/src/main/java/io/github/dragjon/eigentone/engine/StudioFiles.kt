package io.github.dragjon.eigentone.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.dragjon.eigentone.data.ImpulseResponse
import io.github.dragjon.eigentone.data.Studio
import java.io.File

/**
 * Studio's impulse responses on the phone. Kept in Eigentone's own folder on shared storage, which the shell helper
 * can read, in Eigentone's own form, ready for the stage. Built-in ones are copied there from the app when chosen.
 */
object StudioFiles {
    /** Bigger than any impulse response worth loading, so a wrong file can't fill the memory. */
    private const val MAX_BYTES = 64L * 1024 * 1024
    private const val SUFFIX = ".eir"
    private const val KEEP_ROOMS = 24

    /** Raised when rendering or levelling changes within one version, so cached files are made again. */
    private const val RENDER = 2

    private fun dir(context: Context): File? = context.getExternalFilesDir("studio")?.also { it.mkdirs() }

    /** The file the helper reads for [id], made from the app's copy for a built-in one, or null if there's none. */
    fun pathOf(context: Context, id: String): String? {
        val dir = dir(context) ?: return null
        return when {
            id.startsWith(Studio.FILE) -> File(dir, id.removePrefix(Studio.FILE) + SUFFIX).takeIf { it.isFile }?.path
            id.startsWith(Studio.BUILT_IN) -> {
                val name = id.removePrefix(Studio.BUILT_IN)
                // Made from the app's WAV the first time, through the same steps as a loaded file. Named by the app's
                // version too, so an update's changed file replaces the old one.
                val made = File(dir, "builtin_${name}_${appVersion(context)}r$RENDER$SUFFIX")
                if (!made.isFile) {
                    runCatching {
                        val wav = context.assets.open("studio/$name.wav").use { it.readBytes() }
                        val part = File(dir, "builtin_$name.part")
                        part.writeBytes(ImpulseResponse.encode(ImpulseResponse.prepare(wav)))
                        dir.listFiles { f -> f.name.startsWith("builtin_${name}_") }?.forEach { it.delete() }
                        part.renameTo(made)
                    }.onFailure { android.util.Log.w("StudioFiles", "Couldn't make $name", it) }
                }
                return made.takeIf { it.isFile }?.path
            }
            id.startsWith(Studio.DESIGN) -> {
                val design = io.github.dragjon.eigentone.data.RoomDesign.parse(id) ?: return null
                // Made once for each design and kept, so going back to a room is quick. Old ones are cleared. Named by
                // the app's version too, so a room rendered or levelled differently by an update is made again.
                val made = File(dir, "design_" + Integer.toHexString(design.id().hashCode()) + "_${appVersion(context)}r$RENDER$SUFFIX")
                if (!made.isFile) {
                    runCatching {
                        val paths = ImpulseResponse.Paths(ImpulseResponse.levelled(ImpulseResponse.trimmed(design.render())))
                        val part = File(dir, made.name + ".part")
                        part.writeBytes(ImpulseResponse.encode(paths))
                        part.renameTo(made)
                    }.onFailure { android.util.Log.w("StudioFiles", "Couldn't make a room", it) }
                    // Renders from before, under the old names or an older version, go first.
                    dir.listFiles { f -> Studio.isCacheName(f.name.removeSuffix(SUFFIX)) && !f.name.startsWith("builtin_") && f.name.endsWith(SUFFIX) }
                        ?.filter { !it.name.startsWith("design_") || !it.name.endsWith("_${appVersion(context)}r$RENDER$SUFFIX") }
                        ?.forEach { it.delete() }
                    dir.listFiles { f -> f.name.startsWith("design_") && f.name.endsWith(SUFFIX) }
                        ?.sortedByDescending { it.lastModified() }
                        ?.drop(KEEP_ROOMS)
                        ?.forEach { it.delete() }
                } else {
                    made.setLastModified(System.currentTimeMillis())
                }
                made.takeIf { it.isFile }?.path
            }
            else -> null
        }
    }

    @Suppress("DEPRECATION")
    private fun appVersion(context: Context): Long =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode }.getOrDefault(0L)

    /** The names of the impulse responses the user has loaded, A to Z. */
    fun loaded(context: Context): List<String> =
        // Only the user's: rooms and built-ins cached here aren't theirs to pick as files (user report).
        dir(context)?.listFiles { f -> f.name.endsWith(SUFFIX) && !Studio.isCacheName(f.name.removeSuffix(SUFFIX)) }
            ?.map { it.name.removeSuffix(SUFFIX) }
            ?.sortedBy { it.lowercase() }
            .orEmpty()

    /** Reads a WAV the user chose and keeps it ready for the stage. Returns its id, or throws with what went wrong. */
    fun import(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val display = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (!c.moveToFirst()) null else {
                val size = c.getLong(1)
                if (size > MAX_BYTES) throw ImpulseResponse.Unreadable("the file is too big")
                c.getString(0)
            }
        } ?: "Impulse response"
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(chunk)
                if (n < 0) break
                out.write(chunk, 0, n)
                if (out.size() > MAX_BYTES) throw ImpulseResponse.Unreadable("the file is too big")
            }
            out.toByteArray()
        } ?: throw ImpulseResponse.Unreadable("the file couldn't be opened")
        val paths = ImpulseResponse.prepare(bytes)
        val dir = dir(context) ?: throw ImpulseResponse.Unreadable("the phone's storage isn't available")
        // Never a cached file's name, which would hide it from the list or be taken for a cache.
        val name = Studio.cleanName(display).let { if (Studio.isCacheName(it)) "IR $it" else it }
        // Written beside, then moved, so the helper never reads half a file.
        val part = File(dir, "$name.part")
        part.writeBytes(ImpulseResponse.encode(paths))
        val file = File(dir, name + SUFFIX)
        file.delete()
        if (!part.renameTo(file)) throw ImpulseResponse.Unreadable("it couldn't be saved")
        return Studio.FILE + name
    }

    /** Deletes a loaded impulse response. */
    fun delete(context: Context, id: String) {
        if (!id.startsWith(Studio.FILE)) return
        dir(context)?.let { File(it, id.removePrefix(Studio.FILE) + SUFFIX).delete() }
    }
}
