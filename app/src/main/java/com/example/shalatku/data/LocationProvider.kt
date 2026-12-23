/**
 * @author      masjohncook
 * @version     1.0.0
 * @copyright   (C) Copyright 2026
 * @license     None
 * @maintainer  masjohncook
 * @status      Exam starter -- see EXAM.md, Task 4 (Location access)
 */
package com.example.shalatku.data

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale

// Seam for testability: ShalatkuViewModel depends on this interface, not the concrete
// Play-Services-backed class, so unit tests can substitute a plain in-memory fake.
/**
 * Abstraction over "get the device's last known location" so callers don't
 * depend on a concrete Play Services implementation.
 */
interface LocationSource {
    /**
     * Returns the device's last known location, if available.
     *
     * @return a (latitude, longitude) pair, or null if unavailable/denied.
     */
    suspend fun getLastLocation(): Pair<Double, Double>?

    /**
     * Reverse-geocodes [lat] and [lon] into a human-readable city/region name
     * (e.g. "Yogyakarta, Indonesia"). Returns a fallback string on failure.
     */
    suspend fun getLocationName(lat: Double, lon: Double): String
}

// Device location for the real prayer schedule / Qibla direction. Requires
// ACCESS_COARSE_LOCATION to already be granted by the caller before use.
/**
 * Play-Services-backed [LocationSource] used to power the real prayer
 * schedule and Qibla direction features.
 *
 * EXAM TASK 4 (Location access): both functions below are stubs that always
 * return the fallback location/name, so the app currently never uses the
 * device's real GPS position. Implement them for real credit. You will need:
 *   - LocationServices.getFusedLocationProviderClient(context)
 *   - client.getCurrentLocation(request, cancellationToken) or client.lastLocation
 *     (both return a Play Services Task -- wrap it in suspendCancellableCoroutine,
 *     or add the kotlinx-coroutines-play-services dependency and use .await())
 *   - android.location.Geocoder for getLocationName()
 * The ACCESS_COARSE_LOCATION permission request is already wired up in
 * MainActivity.kt -- you only need to implement the actual fetch here.
 *
 * @param context application/activity context used to obtain the fused
 * location provider client.
 */
class LocationProvider(private val context: Context) : LocationSource {

    @SuppressLint("MissingPermission")
    override suspend fun getLastLocation(): Pair<Double, Double>? =
        suspendCancellableCoroutine { cont ->
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.lastLocation
                .addOnSuccessListener { loc ->
                    if (cont.isActive) {
                        cont.resumeWith(Result.success(loc?.let { it.latitude to it.longitude }))
                    }
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resumeWith(Result.success(null))
                }
        }

    override suspend fun getLocationName(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(context, Locale.getDefault())
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            val city = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
            listOfNotNull(city, addr?.countryName).joinToString(", ")
        }.getOrDefault(String.format(Locale.US, "%.3f, %.3f", lat, lon))
    }

    companion object {
        // Fallback used when location permission isn't granted or the fetch fails:
        // Ngaglik, Sleman, Yogyakarta, so the schedule/Qibla features still work out of the box.
        val FALLBACK_LOCATION = -7.7314 to 110.3861
    }
}

