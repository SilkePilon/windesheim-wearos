package nl.silkepilon.windesheim.data.ns

import kotlinx.serialization.Serializable
import nl.silkepilon.windesheim.domain.travel.Leg
import nl.silkepilon.windesheim.domain.travel.Trip
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Serializable data class TripsResponse(val trips: List<TripDto> = emptyList())
@Serializable data class TripDto(val plannedDurationInMinutes: Int = 0, val transfers: Int = 0, val status: String = "NORMAL", val legs: List<LegDto> = emptyList())
@Serializable data class LegDto(val cancelled: Boolean = false, val direction: String = "", val product: ProductDto = ProductDto(), val origin: StopDto, val destination: StopDto)
@Serializable data class ProductDto(val categoryCode: String = "", val displayName: String = "", val number: String = "")
@Serializable data class StopDto(val name: String = "", val plannedDateTime: String, val actualDateTime: String? = null, val plannedTrack: String? = null, val actualTrack: String? = null)

private val nsFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ")
internal fun nsMillis(s: String): Long = OffsetDateTime.parse(s, nsFmt).toInstant().toEpochMilli()

fun TripDto.toDomain(): Trip = Trip(
    legs = legs.map { l -> Leg(
        category = l.product.categoryCode, direction = l.direction, fromName = l.origin.name, toName = l.destination.name,
        plannedDep = nsMillis(l.origin.plannedDateTime), actualDep = nsMillis(l.origin.actualDateTime ?: l.origin.plannedDateTime),
        plannedArr = nsMillis(l.destination.plannedDateTime), actualArr = nsMillis(l.destination.actualDateTime ?: l.destination.plannedDateTime),
        plannedTrack = l.origin.plannedTrack, actualTrack = l.origin.actualTrack ?: l.origin.plannedTrack) },
    transfers = transfers, durationMin = plannedDurationInMinutes,
    cancelled = status == "CANCELLED" || legs.any { it.cancelled },
)
