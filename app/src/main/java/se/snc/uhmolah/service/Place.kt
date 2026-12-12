package se.snc.uhmolah.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import java.util.Locale

/** Plats till avtalet: ort (och stadsdel) från telefonens senast kända position. */
object Place {
    @SuppressLint("MissingPermission")
    fun lookup(context: Context, onFound: (String) -> Unit) {
        if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val lm = context.getSystemService(LocationManager::class.java) ?: return
        val loc = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time } ?: return
        if (!Geocoder.isPresent()) { onFound("%.4f, %.4f".format(Locale.ROOT, loc.latitude, loc.longitude)); return }
        Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1, object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<android.location.Address>) {
                val a = addresses.firstOrNull()
                val text = listOfNotNull(a?.locality ?: a?.subAdminArea, a?.subLocality).distinct().joinToString(", ")
                onFound(text.ifBlank { "%.4f, %.4f".format(Locale.ROOT, loc.latitude, loc.longitude) })
            }
            override fun onError(errorMessage: String?) {
                onFound("%.4f, %.4f".format(Locale.ROOT, loc.latitude, loc.longitude))
            }
        })
    }
}
