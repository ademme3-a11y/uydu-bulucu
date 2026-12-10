package com.uydubulucu.app

/** Uydu kaydı. Boylam doğu pozitif, batı negatiftir. */
data class Satellite(val name: String, val longitude: Double) {
    val label: String
        get() {
            val dir = if (longitude >= 0) "D" else "B"
            val abs = kotlin.math.abs(longitude)
            val text = if (abs % 1.0 == 0.0) abs.toInt().toString() else "%.1f".format(java.util.Locale.US, abs)
            return "$name  ($text°$dir)"
        }
}

object Satellites {
    /**
     * Yaygın uydular. Konumlar zamanla değişebilir; listede olmayan uydu için
     * uygulamadaki "Özel boylam" alanı kullanılabilir.
     */
    val all: List<Satellite> = listOf(
        Satellite("Türksat 3A / 4A / 5B", 42.0),
        Satellite("Türksat 5A", 31.0),
        Satellite("Hotbird (Eutelsat 13B/13C/13E)", 13.0),
        Satellite("Astra 1 (Astra 19.2E)", 19.2),
        Satellite("Astra 3 (Astra 23.5E)", 23.5),
        Satellite("Astra 2 (Astra 28.2E)", 28.2),
        Satellite("Astra 4A / SES-5", 4.8),
        Satellite("Eutelsat 7 West A", -7.3),
        Satellite("Thor / Intelsat 10-02", -0.8),
        Satellite("Eutelsat 9B", 9.0),
        Satellite("Eutelsat 16A", 16.0),
        Satellite("Badr (Arabsat)", 26.0),
        Satellite("Eutelsat 36B", 36.0),
        Satellite("Hellas Sat 3", 39.0),
        Satellite("Azerspace / Africasat-1a", 46.0),
    )
}
