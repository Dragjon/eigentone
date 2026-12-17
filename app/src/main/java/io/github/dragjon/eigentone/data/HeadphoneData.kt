package io.github.dragjon.eigentone.data

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

/** Reads [HeadphoneLevels]' bundled sensitivity table and the country the phone is in, which sets its likely output. */
object HeadphoneData {
    private const val ASSET = "headphone_sensitivity.csv"

    @Volatile private var cached: List<HeadphoneModel>? = null

    /** Every model in the table, read once. A small file (about 12 KB), so reading it where it's first wanted is fine. */
    fun models(context: Context): List<HeadphoneModel> = cached ?: runCatching {
        context.assets.open(ASSET).bufferedReader().useLines { HeadphoneLevels.parse(it) }
    }.getOrDefault(emptyList()).also { cached = it }

    /** The country, from the mobile network, else the SIM, else the language setting. */
    fun country(context: Context): String? {
        val phone = context.getSystemService(TelephonyManager::class.java)
        return listOf(phone?.networkCountryIso, phone?.simCountryIso, Locale.getDefault().country)
            .firstOrNull { !it.isNullOrBlank() }
    }
}
