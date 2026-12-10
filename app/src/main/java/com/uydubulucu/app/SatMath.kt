package com.uydubulucu.app

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.tan

/** Bir uydu için gözlemciye göre bakış açıları. Tüm açılar derece. */
data class LookAngles(
    /** Gerçek (coğrafi) kuzeye göre azimut, 0..360 */
    val azimuth: Double,
    /** Ufuk çizgisinden yükselme açısı. Negatifse uydu ufkun altındadır. */
    val elevation: Double,
    /** LNB eğimi (skew). Güney yarımkürede işaret doğal olarak ters çıkar. */
    val skew: Double,
) {
    val isVisible: Boolean get() = elevation > 0.0
}

object SatMath {
    /** Dünya ekvator yarıçapı (km) */
    private const val EARTH_RADIUS_KM = 6378.137

    /** Coğrafi sabit yörünge yarıçapı (km, Dünya merkezinden) */
    private const val GEO_RADIUS_KM = 42164.17

    private fun rad(d: Double) = d * PI / 180.0
    private fun deg(r: Double) = r * 180.0 / PI

    /** Açıyı 0..360 aralığına getirir. */
    fun normalize360(angle: Double): Double {
        val a = angle % 360.0
        return if (a < 0) a + 360.0 else a
    }

    /** Açı farkını -180..180 aralığına getirir (hedef - mevcut). */
    fun signedDelta(target: Double, current: Double): Double {
        var d = (target - current) % 360.0
        if (d > 180.0) d -= 360.0
        if (d < -180.0) d += 360.0
        return d
    }

    /** Gökyüzündeki iki yön arasındaki açı (derece). Azimut ve elevasyon derece cinsinden. */
    fun angularSeparation(az1: Double, el1: Double, az2: Double, el2: Double): Double {
        val a1 = rad(az1)
        val e1 = rad(el1)
        val a2 = rad(az2)
        val e2 = rad(el2)
        val dot = cos(e1) * cos(e2) * cos(a1 - a2) + sin(e1) * sin(e2)
        return deg(acos(dot.coerceIn(-1.0, 1.0)))
    }

    /**
     * Coğrafi sabit (geostationer) bir uydunun gözlemciye göre azimut, elevasyon ve skew değerini
     * hesaplar.
     *
     * @param latDeg gözlemci enlemi (kuzey +)
     * @param lonDeg gözlemci boylamı (doğu +)
     * @param satLonDeg uydu boylamı (doğu +, ör. Türksat 42°E için 42.0)
     */
    fun lookAngles(latDeg: Double, lonDeg: Double, satLonDeg: Double): LookAngles {
        val lat = rad(latDeg)
        val lon = rad(lonDeg)
        val satLon = rad(satLonDeg)

        // Gözlemci ve uydu dünya merkezli (ECEF) koordinatları
        val ox = EARTH_RADIUS_KM * cos(lat) * cos(lon)
        val oy = EARTH_RADIUS_KM * cos(lat) * sin(lon)
        val oz = EARTH_RADIUS_KM * sin(lat)

        val sx = GEO_RADIUS_KM * cos(satLon)
        val sy = GEO_RADIUS_KM * sin(satLon)
        val sz = 0.0

        val dx = sx - ox
        val dy = sy - oy
        val dz = sz - oz

        // Yerel doğu / kuzey / yukarı (ENU) dönüşümü
        val east = -sin(lon) * dx + cos(lon) * dy
        val north = -sin(lat) * cos(lon) * dx - sin(lat) * sin(lon) * dy + cos(lat) * dz
        val up = cos(lat) * cos(lon) * dx + cos(lat) * sin(lon) * dy + sin(lat) * dz

        val azimuth = normalize360(deg(atan2(east, north)))
        val elevation = deg(atan2(up, hypot(east, north)))

        // LNB eğimi: skew = atan( sin(ΔL) / tan(enlem) )
        val dLon = satLon - lon
        val skew = if (latDeg == 0.0) 0.0 else deg(atan(sin(dLon) / tan(lat)))

        return LookAngles(azimuth, elevation, skew)
    }
}
