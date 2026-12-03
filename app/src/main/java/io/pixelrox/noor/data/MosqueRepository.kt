package io.pixelrox.noor.data

import android.location.Location
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import io.pixelrox.noor.data.api.OverpassResponse
import io.pixelrox.noor.data.api.OverpassService
import io.pixelrox.noor.data.api.halalFoodQuery
import io.pixelrox.noor.data.api.mosquesQuery
import io.pixelrox.noor.data.model.HalalPlace
import io.pixelrox.noor.data.model.Mosque
import java.io.File

/**
 * Nearby mosques + halal food from OpenStreetMap via the Overpass API —
 * the same source the web app uses (it verified 25 real Dhaka mosques).
 * Distances are computed with [Location.distanceBetween].
 *
 * Why this used to fail on every phone (reported 2026-12-03, both
 * screens showed "could not load"):
 * - overpass-api.de rejects requests without a meaningful User-Agent
 *   with HTTP 406, and the old client sent OkHttp's default UA.
 * - overpass-api.de is often at capacity (HTTP 502), so a failed
 *   primary request is retried on the overpass.private.coffee mirror.
 * - the old query only asked for nodes; most mosques are mapped as
 *   ways (buildings), so they were missed entirely.
 *
 * The last successful list is saved to disk, so when both servers fail
 * the screen still shows the saved list (labelled as such) instead of
 * an error. [lastResultWasCached] tells the UI which one it is.
 */
class MosqueRepository(
    private val overpass: OverpassService,
    private val mirror: OverpassService,
    private val cacheDir: File,
) {
    private val gson = Gson()

    /** True when the most recent call returned the saved list, not a live one. */
    var lastResultWasCached: Boolean = false
        private set

    suspend fun nearbyMosques(lat: Double, lon: Double): List<Mosque> {
        var failure: Throwable? = null
        runCatching { queryLive(mosquesQuery(lat, lon), lat, lon) }
            .onSuccess { lastResultWasCached = false; return it }
            .onFailure { failure = it }
        readMosqueCache(lat, lon)?.let { lastResultWasCached = true; return it }
        throw failure ?: IllegalStateException("Overpass request failed")
    }

    suspend fun nearbyHalalFood(lat: Double, lon: Double): List<HalalPlace> {
        var failure: Throwable? = null
        runCatching { queryLiveHalal(halalFoodQuery(lat, lon), lat, lon) }
            .onSuccess { lastResultWasCached = false; return it }
            .onFailure { failure = it }
        readHalalCache(lat, lon)?.let { lastResultWasCached = true; return it }
        throw failure ?: IllegalStateException("Overpass request failed")
    }

    private suspend fun queryLive(query: String, lat: Double, lon: Double): List<Mosque> {
        val response = queryWithFallback(query)
        val list = response.elements
            .mapNotNull { el ->
                val la = el.lat ?: el.center?.lat ?: return@mapNotNull null
                val lo = el.lon ?: el.center?.lon ?: return@mapNotNull null
                val name = el.tags?.get("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Mosque(
                    name = name,
                    latitude = la,
                    longitude = lo,
                    distanceMeters = distanceBetween(lat, lon, la, lo),
                )
            }
            .sortedBy { it.distanceMeters }
        if (list.isNotEmpty()) writeMosqueCache(lat, lon, list)
        return list
    }

    private suspend fun queryLiveHalal(query: String, lat: Double, lon: Double): List<HalalPlace> {
        val response = queryWithFallback(query)
        val list = response.elements
            .mapNotNull { el ->
                val la = el.lat ?: el.center?.lat ?: return@mapNotNull null
                val lo = el.lon ?: el.center?.lon ?: return@mapNotNull null
                val tags = el.tags.orEmpty()
                val name = tags["name"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val kind = tags["amenity"] ?: tags["shop"] ?: "food"
                HalalPlace(
                    name = name,
                    kind = kind,
                    latitude = la,
                    longitude = lo,
                    distanceMeters = distanceBetween(lat, lon, la, lo),
                )
            }
            .sortedBy { it.distanceMeters }
        if (list.isNotEmpty()) writeHalalCache(lat, lon, list)
        return list
    }

    /** Primary server first, mirror on any failure (406/429/502/timeout). */
    private suspend fun queryWithFallback(query: String): OverpassResponse {
        runCatching { overpass.query(query) }.getOrNull()?.let { return it }
        return mirror.query(query)
    }

    private fun cacheFile(kind: String, lat: Double, lon: Double): File {
        val dir = File(cacheDir, "nearby").apply { mkdirs() }
        return File(dir, "${kind}_${"%.3f".format(lat)}_${"%.3f".format(lon)}.json")
    }

    private fun writeMosqueCache(lat: Double, lon: Double, list: List<Mosque>) {
        runCatching { cacheFile("mosques", lat, lon).writeText(gson.toJson(list)) }
    }

    private fun readMosqueCache(lat: Double, lon: Double): List<Mosque>? = runCatching {
        val file = cacheFile("mosques", lat, lon)
        if (!file.exists()) return null
        val type = object : TypeToken<List<Mosque>>() {}.type
        gson.fromJson<List<Mosque>>(file.readText(), type)?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun writeHalalCache(lat: Double, lon: Double, list: List<HalalPlace>) {
        runCatching { cacheFile("halal", lat, lon).writeText(gson.toJson(list)) }
    }

    private fun readHalalCache(lat: Double, lon: Double): List<HalalPlace>? = runCatching {
        val file = cacheFile("halal", lat, lon)
        if (!file.exists()) return null
        val type = object : TypeToken<List<HalalPlace>>() {}.type
        gson.fromJson<List<HalalPlace>>(file.readText(), type)?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun distanceBetween(
        lat1: Double, lon1: Double, lat2: Double, lon2: Double,
    ): Double {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return out[0].toDouble()
    }
}
