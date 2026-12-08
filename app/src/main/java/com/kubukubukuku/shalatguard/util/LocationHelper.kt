package com.kubukubukuku.shalatguard.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedLocation(
    val latitude: Double,
    val longitude: Double,
    val displayName: String,
)

object LocationHelper {

    suspend fun fetchCurrentLocation(context: Context): ResolvedLocation? {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasFine && !hasCoarse) return null

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val bestLastKnown = getBestLastKnownLocation(locationManager)

        // If we have a recent fix (< 30 minutes), return it quickly; otherwise try fresh fix
        val nowMs = System.currentTimeMillis()
        val chosenLocation = if (bestLastKnown != null && nowMs - bestLastKnown.time < 30 * 60_000L) {
            bestLastKnown
        } else {
            val fresh = withTimeoutOrNull(8_000L) {
                requestSingleLocation(context, locationManager)
            }
            fresh ?: bestLastKnown
        } ?: return null

        val label = resolveAddressLabel(
            context = context,
            latitude = chosenLocation.latitude,
            longitude = chosenLocation.longitude,
        )

        return ResolvedLocation(
            latitude = chosenLocation.latitude,
            longitude = chosenLocation.longitude,
            displayName = label,
        )
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(locationManager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        return providers
            .mapNotNull { provider ->
                runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            }
            .maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        context: Context,
        locationManager: LocationManager,
    ): Location? = suspendCancellableCoroutine { continuation ->
        val provider = when {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> {
                if (continuation.isActive) continuation.resume(null)
                return@suspendCancellableCoroutine
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            runCatching {
                locationManager.getCurrentLocation(
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    runCatching { locationManager.removeUpdates(this) }
                    if (continuation.isActive) continuation.resume(location)
                }

                @Deprecated("Deprecated in Java")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
            }
            continuation.invokeOnCancellation {
                runCatching { locationManager.removeUpdates(listener) }
            }
            runCatching {
                @Suppress("DEPRECATION")
                locationManager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    private suspend fun resolveAddressLabel(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): String = withContext(Dispatchers.IO) {
        val fallback = String.format(Locale.US, "%.4f, %.4f", latitude, longitude)
        if (!Geocoder.isPresent()) return@withContext fallback

        runCatching {
            val geocoder = Geocoder(context, Locale("id", "ID"))
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(latitude, longitude, 1)
            val first = addresses?.firstOrNull() ?: return@runCatching fallback
            val parts = listOfNotNull(
                first.subLocality?.takeIf { it.isNotBlank() },
                (first.locality ?: first.subAdminArea)?.takeIf { it.isNotBlank() },
            ).distinct()
            if (parts.isNotEmpty()) parts.joinToString(", ") else fallback
        }.getOrDefault(fallback)
    }
}
