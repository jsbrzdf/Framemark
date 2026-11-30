package com.example.framemark.data.repository

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.framemark.domain.model.ExifFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Best-effort reverse geocoder that converts EXIF GPS coordinates into a short
 * city name. Tries Android's system Geocoder first and falls back to a keyless
 * HTTPS lookup when the system geocoder backend is unavailable (common on MIUI).
 */
class LocationResolver(
    context: Context,
) {
    private val appContext = context.applicationContext

    suspend fun resolvePlace(latitude: Double, longitude: Double): String? {
        resolveWithSystemGeocoder(latitude, longitude)?.let { return it }
        return resolveWithHttpFallback(latitude, longitude)
    }

    private suspend fun resolveWithSystemGeocoder(latitude: Double, longitude: Double): String? {
        if (!Geocoder.isPresent()) return null
        val address = withTimeoutOrNull(3_500L) {
            fetchAddress(latitude, longitude)
        } ?: return null
        return ExifFormatter.formatPlace(
            locality = address.locality,
            subLocality = address.subLocality,
            adminArea = address.adminArea,
            countryName = address.countryName,
        )
    }

    private suspend fun fetchAddress(latitude: Double, longitude: Double): Address? {
        val geocoder = Geocoder(appContext, Locale.getDefault())
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            suspendCancellableCoroutine { continuation ->
                try {
                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                if (continuation.isActive) {
                                    continuation.resume(addresses.firstOrNull())
                                }
                            }

                            override fun onError(errorMessage: String?) {
                                if (continuation.isActive) {
                                    continuation.resume(null)
                                }
                            }
                        },
                    )
                } catch (_: Throwable) {
                    if (continuation.isActive) {
                        continuation.resume(null)
                    }
                }
            }
        } else {
            withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching {
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }.getOrNull()
            }
        }
    }

    private suspend fun resolveWithHttpFallback(latitude: Double, longitude: Double): String? {
        return withTimeoutOrNull(3_500L) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val lang = if (Locale.getDefault().language.startsWith("zh")) "zh" else "en"
                    val endpoint = String.format(
                        Locale.US,
                        "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.6f&longitude=%.6f&localityLanguage=%s",
                        latitude,
                        longitude,
                        lang,
                    )
                    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 3_000
                        readTimeout = 3_000
                        requestMethod = "GET"
                        setRequestProperty("Accept", "application/json")
                    }
                    try {
                        if (connection.responseCode !in 200..299) return@runCatching null
                        val body = connection.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        ExifFormatter.formatPlace(
                            locality = json.optString("city").takeIf { it.isNotBlank() },
                            subLocality = json.optString("locality").takeIf { it.isNotBlank() },
                            adminArea = json.optString("principalSubdivision").takeIf { it.isNotBlank() },
                            countryName = json.optString("countryName").takeIf { it.isNotBlank() },
                        )
                    } finally {
                        connection.disconnect()
                    }
                }.getOrNull()
            }
        }
    }
}
