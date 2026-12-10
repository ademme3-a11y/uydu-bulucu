package com.uydubulucu.app

import android.content.Context

/** Seçimleri ve konumu hatırlar. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("uydu_bulucu", Context.MODE_PRIVATE)

    var satIndex: Int
        get() = sp.getInt("satIndex", 0)
        set(v) = sp.edit().putInt("satIndex", v).apply()

    var customLon: String
        get() = sp.getString("customLon", "") ?: ""
        set(v) = sp.edit().putString("customLon", v).apply()

    var lat: String
        get() = sp.getString("lat", "") ?: ""
        set(v) = sp.edit().putString("lat", v).apply()

    var lon: String
        get() = sp.getString("lon", "") ?: ""
        set(v) = sp.edit().putString("lon", v).apply()

    var sound: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) = sp.edit().putBoolean("sound", v).apply()

    var vibrate: Boolean
        get() = sp.getBoolean("vibrate", true)
        set(v) = sp.edit().putBoolean("vibrate", v).apply()
}
