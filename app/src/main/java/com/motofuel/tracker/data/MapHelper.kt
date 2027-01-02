package com.motofuel.tracker.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.motofuel.tracker.model.FuelStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.util.GeoPoint
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class PlaceSuggestion(
    val title: String,
    val subtitle: String,
    val point: GeoPoint,
    val distanceKm: Double? = null
)

data class SavedPlace(
    val label: String,
    val query: String,
    val lat: Double? = null,
    val lng: Double? = null
)

data class RouteInfo(
    val start: GeoPoint,
    val end: GeoPoint,
    val points: List<GeoPoint>,
    val distanceKm: Double,
    val durationMin: Int?,
    val isEstimated: Boolean,
    val destinationLabel: String
)

data class TripFuelEstimate(
    val distanceKm: Double,
    val litersNeeded: Double,
    val costInr: Double,
    val tankOk: Boolean?,
    val shortfallKm: Double
)

object MapHelper {

    private const val PREFS_NAME = "motofuel_places"
    private const val KEY_PLACES = "saved_places_json"
    private const val USER_AGENT = "MotoFuel/2.0 (Android; contact@motomechg.in)"

    fun loadSavedPlaces(context: Context): List<SavedPlace> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PLACES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SavedPlace(
                    label = o.optString("label", "Place"),
                    query = o.optString("query", ""),
                    lat = if (o.has("lat") && !o.isNull("lat")) o.getDouble("lat") else null,
                    lng = if (o.has("lng") && !o.isNull("lng")) o.getDouble("lng") else null
                )
            }
        }.getOrDefault(emptyList())
    }

    fun savePlaces(context: Context, places: List<SavedPlace>) {
        val arr = JSONArray()
        places.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("label", p.label.trim())
                    put("query", p.query.trim())
                    if (p.lat != null) put("lat", p.lat)
                    if (p.lng != null) put("lng", p.lng)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PLACES, arr.toString())
            .apply()
    }

    @SuppressLint("MissingPermission")
    fun getLastKnownLocation(context: Context): GeoPoint? {
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            var best: Location? = null
            for (p in providers) {
                val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull() ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            }
            best?.let { GeoPoint(it.latitude, it.longitude) }
        }.getOrNull()
    }

    fun haversineKm(a: GeoPoint, b: GeoPoint): Double {
        val r = 6371.0
        val dLat = Math.toRadians(b.latitude - a.latitude)
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val s1 = sin(dLat / 2.0)
        val s2 = sin(dLon / 2.0)
        val x = s1 * s1 + cos(Math.toRadians(a.latitude)) * cos(Math.toRadians(b.latitude)) * s2 * s2
        val c = 2.0 * atan2(sqrt(x), sqrt(1.0 - x))
        return r * c
    }

    @SuppressLint("MissingPermission")
    suspend fun requestFreshLocation(context: Context): GeoPoint? {
        val last = getLastKnownLocation(context)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return last
        return runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val provider = when {
                lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) -> LocationManager.FUSED_PROVIDER
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> return last
            }
            val fresh = withTimeoutOrNull(3500L) {
                suspendCancellableCoroutine<Location?> { cont ->
                    val cancelSignal = android.os.CancellationSignal()
                    cont.invokeOnCancellation { cancelSignal.cancel() }
                    runCatching {
                        lm.getCurrentLocation(
                            provider,
                            cancelSignal,
                            ContextCompat.getMainExecutor(context)
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
            fresh?.let { GeoPoint(it.latitude, it.longitude) } ?: last
        }.getOrDefault(last)
    }

    fun formatDistanceShort(distanceKm: Double): String {
        return when {
            distanceKm < 1.0 -> "${(distanceKm * 1000.0).roundToInt().coerceAtLeast(10)} m"
            distanceKm < 10.0 -> "${"%.1f".format(distanceKm)} km"
            else -> "${distanceKm.roundToInt()} km"
        }
    }

    fun rankAndDedupeSuggestions(
        raw: List<PlaceSuggestion>,
        bias: GeoPoint?,
        limit: Int = 6
    ): List<PlaceSuggestion> {
        val withDist = raw.map { s ->
            val d = bias?.let { haversineKm(it, s.point) }
            s.copy(distanceKm = d)
        }
        val sorted = if (bias != null) {
            withDist.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
        } else {
            withDist
        }
        val seen = HashSet<String>()
        val deduped = ArrayList<PlaceSuggestion>(limit)
        for (item in sorted) {
            val latKey = (item.point.latitude * 500.0).roundToInt()
            val lonKey = (item.point.longitude * 500.0).roundToInt()
            val key = "${item.title.trim().lowercase()}|$latKey|$lonKey"
            if (seen.add(key)) {
                deduped.add(item)
                if (deduped.size >= limit) break
            }
        }
        return deduped
    }

    private fun fetchPhoton(encoded: String, bias: GeoPoint?, fallbackName: String): List<PlaceSuggestion> =
        runCatching {
            val biasPart = if (bias != null) {
                "&lat=${bias.latitude}&lon=${bias.longitude}&location_bias_scale=0.5"
            } else {
                ""
            }
            val url = "https://photon.komoot.io/api/?q=$encoded&limit=15&lang=en$biasPart"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val features = JSONObject(body).optJSONArray("features") ?: return@runCatching emptyList()
                val list = mutableListOf<PlaceSuggestion>()
                for (i in 0 until features.length()) {
                    val feat = features.getJSONObject(i)
                    val coords = feat.getJSONObject("geometry").getJSONArray("coordinates")
                    val lon = coords.getDouble(0)
                    val lat = coords.getDouble(1)
                    val props = feat.getJSONObject("properties")
                    val countryCode = props.optString("countrycode")
                    // Prefer Indian results when user is in/near India
                    if (bias != null && countryCode.isNotBlank() && !countryCode.equals("IN", ignoreCase = true)) {
                        val d = haversineKm(bias, GeoPoint(lat, lon))
                        if (d > 500.0) continue
                    }
                    val name = props.optString("name").ifBlank { props.optString("city").ifBlank { fallbackName } }
                    val sub = listOf(
                        props.optString("street"),
                        props.optString("district"),
                        props.optString("city"),
                        props.optString("state")
                    ).filter { it.isNotBlank() && !it.equals(name, ignoreCase = true) }.distinct().take(2).joinToString(", ")
                    list.add(PlaceSuggestion(title = name, subtitle = sub, point = GeoPoint(lat, lon)))
                }
                list
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())

    private fun fetchNominatim(encoded: String, bias: GeoPoint?, boundedLocal: Boolean, fallbackName: String): List<PlaceSuggestion> =
        runCatching {
            val viewboxPart = if (bias != null && boundedLocal) {
                val delta = 0.6 // ~65 km radius around current location
                val left = bias.longitude - delta
                val right = bias.longitude + delta
                val top = bias.latitude + delta
                val bottom = bias.latitude - delta
                "&viewbox=$left,$top,$right,$bottom&bounded=1"
            } else if (bias != null) {
                val delta = 1.2
                val left = bias.longitude - delta
                val right = bias.longitude + delta
                val top = bias.latitude + delta
                val bottom = bias.latitude - delta
                "&viewbox=$left,$top,$right,$bottom"
            } else {
                ""
            }
            val limit = if (boundedLocal) 10 else 8
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=$limit&countrycodes=in&q=$encoded$viewboxPart"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching emptyList()
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val display = o.optString("display_name", fallbackName)
                    val title = o.optString("name").ifBlank { display.substringBefore(",") }
                    val sub = display.substringAfter(",", "").trim().split(",").take(2).joinToString(", ").trim()
                    PlaceSuggestion(
                        title = title,
                        subtitle = sub,
                        point = GeoPoint(o.getDouble("lat"), o.getDouble("lon"))
                    )
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(emptyList())

    suspend fun searchSuggestions(query: String, bias: GeoPoint? = null): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 3 || trimmed.replace(",", ".").toDoubleOrNull() != null) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")

        val combined = mutableListOf<PlaceSuggestion>()

        // 1. Photon with location bias (returns up to 15 candidates)
        combined.addAll(fetchPhoton(encoded, bias, trimmed))

        // 2. If we have GPS bias, also pull strictly nearby matches from Nominatim viewbox
        val nearbyCount = if (bias != null) {
            combined.count { haversineKm(bias, it.point) <= 50.0 }
        } else {
            combined.size
        }
        if (bias != null && nearbyCount < 4) {
            combined.addAll(fetchNominatim(encoded, bias, boundedLocal = true, fallbackName = trimmed))
        }

        // 3. Fallback: broader India-wide Nominatim search if still empty
        if (combined.isEmpty()) {
            combined.addAll(fetchNominatim(encoded, bias, boundedLocal = false, fallbackName = trimmed))
        }

        rankAndDedupeSuggestions(combined, bias, limit = 6)
    }

    suspend fun geocode(query: String, bias: GeoPoint? = null): Pair<GeoPoint, String>? = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext null
        // Prefer nearest matching place when GPS location is available
        if (bias != null) {
            val best = searchSuggestions(trimmed, bias).firstOrNull()
            if (best != null) return@withContext best.point to best.title
        }
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val viewboxPart = if (bias != null) {
                val delta = 1.0
                "&viewbox=${bias.longitude - delta},${bias.latitude + delta},${bias.longitude + delta},${bias.latitude - delta}"
            } else {
                ""
            }
            val url = "https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=in&q=$encoded$viewboxPart"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONArray(body)
                if (arr.length() == 0) return@runCatching null
                val first = arr.getJSONObject(0)
                val lat = first.getDouble("lat")
                val lon = first.getDouble("lon")
                val label = first.optString("name").ifBlank {
                    first.optString("display_name", trimmed).substringBefore(",")
                }
                GeoPoint(lat, lon) to label
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun fetchRoute(start: GeoPoint, end: GeoPoint, destinationLabel: String): RouteInfo = withContext(Dispatchers.IO) {
        val osrm = runCatching {
            val url = "https://router.project-osrm.org/route/v1/driving/" +
                "${start.longitude},${start.latitude};${end.longitude},${end.latitude}" +
                "?overview=full&geometries=geojson"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = JSONObject(body)
                val routes = root.optJSONArray("routes") ?: return@runCatching null
                if (routes.length() == 0) return@runCatching null
                val r = routes.getJSONObject(0)
                val distKm = r.getDouble("distance") / 1000.0
                val durMin = max(1, (r.getDouble("duration") / 60.0).toInt())
                val coords = r.getJSONObject("geometry").getJSONArray("coordinates")
                val pts = ArrayList<GeoPoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val c = coords.getJSONArray(i)
                    pts.add(GeoPoint(c.getDouble(1), c.getDouble(0)))
                }
                RouteInfo(
                    start = start,
                    end = end,
                    points = pts,
                    distanceKm = distKm,
                    durationMin = durMin,
                    isEstimated = false,
                    destinationLabel = destinationLabel
                )
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        if (osrm != null) return@withContext osrm

        // Offline / fallback road-adjusted estimate
        val straight = haversineKm(start, end)
        val estDist = (straight * 1.28).coerceAtLeast(0.1)
        val estMin = max(1, (estDist / 35.0 * 60.0).toInt())
        RouteInfo(
            start = start,
            end = end,
            points = listOf(start, end),
            distanceKm = estDist,
            durationMin = estMin,
            isEstimated = true,
            destinationLabel = destinationLabel
        )
    }

    fun estimateTripFuel(distanceKm: Double, stats: FuelStats): TripFuelEstimate? {
        if (distanceKm <= 0.0) return null
        val mileage = stats.overallAvgMileageKmPerL ?: stats.lastTankMileageKmPerL ?: return null
        if (mileage <= 0.0) return null
        val pricePerL = stats.lastPricePerLiter ?: stats.avgPricePerLiter ?: 105.0
        val liters = distanceKm / mileage
        val cost = liters * pricePerL
        val range = stats.estimatedRangeKm
        val tankOk = range?.let { it >= distanceKm }
        val shortfall = if (range != null && distanceKm > range) distanceKm - range else 0.0
        return TripFuelEstimate(
            distanceKm = distanceKm,
            litersNeeded = liters,
            costInr = cost,
            tankOk = tankOk,
            shortfallKm = shortfall
        )
    }

    fun openGoogleMapsDirections(context: Context, destinationQuery: String, lat: Double? = null, lng: Double? = null) {
        val uri = if (lat != null && lng != null) {
            Uri.parse("google.navigation:q=$lat,$lng")
        } else {
            Uri.parse("google.navigation:q=${Uri.encode(destinationQuery)}")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(mapsIntent); true }.getOrDefault(false)
        if (!opened) {
            val web = if (lat != null && lng != null) {
                "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng"
            } else {
                "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(destinationQuery)}"
            }
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openNearbySearch(context: Context, query: String, near: GeoPoint? = null) {
        val uri = if (near != null) {
            Uri.parse("geo:${near.latitude},${near.longitude}?q=${Uri.encode(query)}")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(query)}")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val opened = runCatching { context.startActivity(mapsIntent); true }.getOrDefault(false)
        if (!opened) {
            val web = "https://www.google.com/maps/search/${Uri.encode(query)}"
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
