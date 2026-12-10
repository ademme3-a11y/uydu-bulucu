package com.uydubulucu.app

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Telefonun ARKA yüzünün baktığı yön. */
data class Pointing(
    /** Manyetik kuzeye göre azimut (ham sensör), 0..360 */
    val magneticAzimuth: Double,
    /** Ufka göre yükselme: yatay = 0, yukarı = +90 */
    val elevation: Double,
)

/**
 * Rotasyon vektörü sensörüyle telefonun arka yüzünün (kamera tarafı) hangi yöne baktığını verir.
 * Telefonun arkasını çanağın baktığı yöne doğrultarak (veya çanağın arkasına/yanına tutarak)
 * kullanın.
 */
class DeviceOrientation(
    context: Context,
    private val onUpdate: (Pointing) -> Unit,
    private val onAccuracy: (Int) -> Unit,
) : SensorEventListener {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val rotationMatrix = FloatArray(9)

    // Düşük geçiren filtre için son değerler (sin/cos ile, 0/360 geçişi sorunsuz olsun diye)
    private var smoothSin = 0.0
    private var smoothCos = 0.0
    private var smoothElev = 0.0
    private var hasSample = false
    private var lastEmit: Pointing? = null

    val isAvailable: Boolean get() = rotationSensor != null

    fun start() {
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        hasSample = false
        lastEmit = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ROTATION_VECTOR) return
        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)

        // Cihaz -> dünya (x=doğu, y=kuzey, z=yukarı) matrisi.
        // Telefonun arka yüzünün yönü cihaz koordinatlarında (0, 0, -1).
        val east = -rotationMatrix[2].toDouble()
        val north = -rotationMatrix[5].toDouble()
        val up = -rotationMatrix[8].toDouble()

        val azRad = atan2(east, north)
        val elevDeg = Math.toDegrees(atan2(up, hypot(east, north)))

        val alpha = 0.15
        if (!hasSample) {
            smoothSin = Math.sin(azRad)
            smoothCos = Math.cos(azRad)
            smoothElev = elevDeg
            hasSample = true
        } else {
            smoothSin += alpha * (Math.sin(azRad) - smoothSin)
            smoothCos += alpha * (Math.cos(azRad) - smoothCos)
            smoothElev += alpha * (elevDeg - smoothElev)
        }

        val az = SatMath.normalize360(Math.toDegrees(atan2(smoothSin, smoothCos)))
        // Ekranı gereksiz yere yenilememek için çok küçük değişimleri atla
        val last = lastEmit
        if (last == null ||
            abs(SatMath.signedDelta(az, last.magneticAzimuth)) > 0.3 ||
            abs(smoothElev - last.elevation) > 0.3
        ) {
            val p = Pointing(az, smoothElev)
            lastEmit = p
            onUpdate(p)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        onAccuracy(accuracy)
    }

    companion object {
        /** Manyetik sapma (derece, doğu pozitif). Gerçek azimut = manyetik azimut + sapma. */
        fun declination(lat: Double, lon: Double, altitudeM: Double = 0.0): Double {
            val field = GeomagneticField(
                lat.toFloat(), lon.toFloat(), altitudeM.toFloat(), System.currentTimeMillis()
            )
            return field.declination.toDouble()
        }
    }
}
