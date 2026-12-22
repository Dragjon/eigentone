package io.github.dragjon.eigentone.data

import kotlin.math.log10

/** One headphone model's rated sensitivity: dB SPL from 1 V at 1 kHz, as its maker states it. */
data class HeadphoneModel(val brand: String, val model: String, val type: String, val sensitivityDbV: Double) {
    val name: String get() = "$brand $model"

    /** How it's stored in [AppState.headphoneProfiles]. */
    val id: String get() = "${HeadphoneLevels.MODEL_PREFIX}$brand|$model"
}

/**
 * How loud headphones play at full volume, in dBA, for Safe volume (user request: per model where open data has it).
 *
 * - Bluetooth: no open data gives a maximum per model (RTINGS measures one but forbids reuse), and the headphones'
 *   own amplifier sets it, not their sensitivity. So it's the reference the standards and Android share: music at
 *   −10 dBFS plays at 100 dBA, the most IEC 62368-1 allows a headset sold on its own, and the scale Android's own
 *   sound dose uses (MelProcessor: 0 dBFS ↔ 110 dBA).
 * - Wired: the model's sensitivity, from the bundled CC BY 4.0 data, and the voltage the phone gives at full volume:
 *   level = sensitivity (dB/V) + 20·log10(volts) + the music's level below full scale. EU phones give about 0.5 V,
 *   others about 1 V (measured on Apple's USB-C adapters).
 * - Volume-limited children's headphones: 85 dBA, the EN 71 toy limit.
 *
 * Pure, so it can be tested; the data is read from the app's assets by [parse].
 */
object HeadphoneLevels {
    const val STANDARD_DBA = 100.0
    const val KIDS_DBA = 85.0

    /** Where music sits below full scale: the level the standards' programme noise is set to. */
    const val PROGRAMME_DBFS = -10.0
    const val EU_VOLTS = 0.5
    const val OTHER_VOLTS = 1.0

    /** How far the estimate can reasonably be out either way, from the spread between phones and recordings. */
    const val UNCERTAINTY_DB = 5

    const val MODEL_PREFIX = "model:"
    const val KIDS = "kids"
    const val TYPICAL = "typical"

    /** Where the phone's own volume limits and warnings follow the EU's: the EU, EEA, UK and Switzerland. */
    private val EUROPE = setOf(
        "at", "be", "bg", "hr", "cy", "cz", "dk", "ee", "fi", "fr", "de", "gr", "hu", "ie", "it", "lv", "lt", "lu",
        "mt", "nl", "pl", "pt", "ro", "sk", "si", "es", "se", "is", "li", "no", "gb", "uk", "ch",
    )

    enum class Source { TYPICAL_BLUETOOTH, TYPICAL_WIRED, KIDS, MODEL }

    /** What full volume is taken to be, and why. */
    data class Reference(val fullDba: Double, val source: Source, val model: HeadphoneModel? = null, val volts: Double? = null, val matched: Boolean = false)

    /** Reads the bundled table, skipping its comment lines and header. */
    fun parse(lines: Sequence<String>): List<HeadphoneModel> = lines
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .drop(1)
        .mapNotNull { line ->
            val cells = csvCells(line)
            val db = cells.getOrNull(3)?.toDoubleOrNull() ?: return@mapNotNull null
            HeadphoneModel(cells[0], cells[1], cells[2], db)
        }
        .toList()

    /** The phone's voltage at full volume to assume, from the country it's in. */
    fun defaultVolts(countryIso: String?): Double = if (countryIso?.lowercase() in EUROPE) EU_VOLTS else OTHER_VOLTS

    /** Full volume for a wired model at [volts]. */
    fun wiredFullDba(model: HeadphoneModel, volts: Double): Double = model.sensitivityDbV + 20 * log10(volts) + PROGRAMME_DBFS

    /**
     * What full volume is for this output. [choice] is the person's own pick ([TYPICAL], [KIDS] or a model's id), or
     * null to work it out; [names] are names the headphones may go by, such as their correction preset's, which a
     * wired model is matched from.
     */
    fun reference(wired: Boolean, choice: String?, names: List<String>, models: List<HeadphoneModel>, volts: Double): Reference {
        val typical = Reference(STANDARD_DBA, if (wired) Source.TYPICAL_WIRED else Source.TYPICAL_BLUETOOTH)
        return when {
            choice == KIDS -> Reference(KIDS_DBA, Source.KIDS)
            choice == TYPICAL -> typical
            // A model's sensitivity only says how loud it plays from a given voltage, which only a wired one gets.
            !wired -> typical
            choice != null && choice.startsWith(MODEL_PREFIX) ->
                models.firstOrNull { it.id == choice }?.let { Reference(wiredFullDba(it, volts), Source.MODEL, it, volts) } ?: typical
            else -> names.firstNotNullOfOrNull { match(it, models) }
                ?.let { Reference(wiredFullDba(it, volts), Source.MODEL, it, volts, matched = true) } ?: typical
        }
    }

    /**
     * The model [name] refers to, if one clearly does: every word of the model's name is in it, and the brand too
     * when the name has one. The longest such model wins, so "HD 650" beats "HD 6".
     */
    fun match(name: String, models: List<HeadphoneModel>): HeadphoneModel? {
        val words = words(name).toSet()
        if (words.isEmpty()) return null
        val joined = words(name).joinToString("")
        // Every run of whole words, joined up, so "HD650" and "HD 650" match but "HD 6" isn't found inside "HD 650".
        val list = words(name)
        val runs = list.indices.flatMap { from -> (from + 1..list.size).map { list.subList(from, it).joinToString("") } }.toSet()
        return models
            .filter { m ->
                val modelWords = words(m.model)
                modelWords.isNotEmpty() &&
                    (words.containsAll(modelWords) || modelWords.joinToString("") in runs || words(m.name).joinToString("") in runs) &&
                    // A bare number or letter is too common to match on alone.
                    (modelWords.joinToString("").length >= 3) &&
                    (words(m.brand).all { it in words } || words(m.brand).joinToString("") in joined)
            }
            .maxByOrNull { words(it.model).joinToString("").length }
    }

    /** Models whose name contains every word typed, for the picker. */
    fun search(query: String, models: List<HeadphoneModel>): List<HeadphoneModel> {
        val typed = words(query)
        if (typed.isEmpty()) return models
        return models.filter { m -> val n = words(m.name).joinToString(" "); typed.all { it in n } }
    }

    private fun words(s: String): List<String> =
        s.lowercase().replace(Regex("""[^a-z0-9]+"""), " ").trim().split(' ').filter { it.isNotEmpty() }

    /** Splits a CSV line, allowing quoted cells with commas in them. */
    private fun csvCells(line: String): List<String> {
        val cells = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' && quoted && i + 1 < line.length && line[i + 1] == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { cells += cell.toString(); cell.clear() }
                else -> cell.append(c)
            }
            i++
        }
        cells += cell.toString()
        return cells.map { it.trim() }
    }
}
