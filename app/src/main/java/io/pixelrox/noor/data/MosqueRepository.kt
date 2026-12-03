package io.pixelrox.noor.data

import android.location.Location
import io.pixelrox.noor.data.api.OverpassService
import io.pixelrox.noor.data.api.halalFoodQuery
import io.pixelrox.noor.data.api.mosquesQuery
import io.pixelrox.noor.data.model.HalalPlace
import io.pixelrox.noor.data.model.Mosque

/**
 * Nearby mosques + halal food from OpenStreetMap via the Overpass API —
 * the same source the web app uses (it verified 25 real Dhaka mosques).
 * Distances are computed with [Location.distanceBetween]. Empty or slow
 * responses are handled gracefully: an empty list is returned (the UI
 * shows an empty state) and network errors propagate so the UI can offer
 * a retry.
 */
class MosqueRepository(private val overpass: OverpassService) {

    suspend fun nearbyMosques(lat: Double, lon: Double): List<Mosque> {
        val response = overpass.query(mosquesQuery(lat, lon, radiusMeters = 5000))
        return response.elements
            .filter { it.lat != null && it.lon != null }
            .mapNotNull { el ->
                val name = el.tags?.get("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Mosque(
                    name = name,
                    latitude = el.lat!!,
                    longitude = el.lon!!,
                    distanceMeters = distanceBetween(lat, lon, el.lat, el.lon),
                )
            }
            .sortedBy { it.distanceMeters }
    }

    suspend fun nearbyHalalFood(lat: Double, lon: Double): List<HalalPlace> {
        val response = overpass.query(halalFoodQuery(lat, lon, radiusMeters = 5000))
        return response.elements
            .filter { it.lat != null && it.lon != null }
            .mapNotNull { el ->
                val tags = el.tags.orEmpty()
                val name = tags["name"]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val kind = tags["amenity"] ?: tags["shop"] ?: "food"
                HalalPlace(
                    name = name,
                    kind = kind,
                    latitude = el.lat!!,
                    longitude = el.lon!!,
                    distanceMeters = distanceBetween(lat, lon, el.lat, el.lon),
                )
            }
            .sortedBy { it.distanceMeters }
    }

    private fun distanceBetween(
        lat1: Double, lon1: Double, lat2: Double, lon2: Double,
    ): Double {
        val out = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, out)
        return out[0].toDouble()
    }
}
