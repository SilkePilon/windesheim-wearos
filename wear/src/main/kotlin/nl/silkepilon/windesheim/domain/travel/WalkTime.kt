package nl.silkepilon.windesheim.domain.travel

import kotlin.math.*

object WalkTime {
    private const val EARTH_M = 6_371_000.0
    private const val STREET_FACTOR = 1.3
    private const val METERS_PER_MIN = 80.0   // 4.8 km/h

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1); val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_M * asin(sqrt(a))
    }
    fun minutes(meters: Double): Int = ceil(meters * STREET_FACTOR / METERS_PER_MIN).toInt()
}
