package com.uydubulucu.app

import java.util.Locale
import kotlin.math.abs

/** Uydu kaydı. Boylam doğu pozitif, batı negatiftir. */
data class Satellite(val name: String, val longitude: Double, val short: String) {
    /** Örn. "42°D" veya "7.3°B" */
    val tag: String get() = lonTag(longitude)

    /** Açılır listede görünen ad */
    val menuLabel: String get() = "$name ($tag)"

    /** Haritada görünen kısa ad */
    val mapLabel: String get() = "$short $tag"
}

fun lonTag(longitude: Double): String {
    val dir = if (longitude >= 0) "D" else "B"
    val a = abs(longitude)
    val text = if (a % 1.0 == 0.0) a.toInt().toString() else String.format(Locale.US, "%.1f", a)
    return "$text°$dir"
}

object Satellites {
    /**
     * Yaygın uydular. Konumlar zamanla değişebilir; listede olmayan uydu için
     * "Özel boylam" seçeneği kullanılabilir.
     */
    val all: List<Satellite> = listOf(
        Satellite("Türksat 3A / 4A / 5B", 42.0, "Türksat"),
        Satellite("Türksat 5A", 31.0, "Türksat"),
        Satellite("Hotbird (Eutelsat 13B/13C/13E)", 13.0, "Hotbird"),
        Satellite("Astra 1", 19.2, "Astra"),
        Satellite("Astra 3", 23.5, "Astra"),
        Satellite("Astra 2", 28.2, "Astra"),
        Satellite("Astra 4A / SES-5", 4.8, "Astra"),
        Satellite("Eutelsat 7 West A", -7.3, "E7W"),
        Satellite("Thor / Intelsat 10-02", -0.8, "Thor"),
        Satellite("Eutelsat 9B", 9.0, "E9B"),
        Satellite("Eutelsat 16A", 16.0, "E16A"),
        Satellite("Badr (Arabsat)", 26.0, "Badr"),
        Satellite("Eutelsat 36B", 36.0, "E36B"),
        Satellite("Hellas Sat 3", 39.0, "Hellas"),
        Satellite("Azerspace / Africasat-1a", 46.0, "Azerspace"),
    )
}
