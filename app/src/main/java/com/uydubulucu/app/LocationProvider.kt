package com.uydubulucu.app

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

data class GeoPoint(val lat: Double, val lon: Double, val altitude: Double = 0.0)

object LocationProvider {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Güncel konumu alır; olmazsa son bilinen konuma düşer. Başarısızsa null döner. */
    @SuppressLint("MissingPermission")
    fun request(context: Context, onResult: (GeoPoint?) -> Unit) {
        if (!hasPermission(context)) {
            onResult(null)
            return
        }
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    onResult(GeoPoint(loc.latitude, loc.longitude, loc.altitude))
                } else {
                    client.lastLocation
                        .addOnSuccessListener { last ->
                            onResult(last?.let { GeoPoint(it.latitude, it.longitude, it.altitude) })
                        }
                        .addOnFailureListener { onResult(null) }
                }
            }
            .addOnFailureListener { onResult(null) }
    }
}
