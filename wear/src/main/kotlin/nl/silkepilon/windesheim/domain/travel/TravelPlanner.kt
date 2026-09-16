package nl.silkepilon.windesheim.domain.travel

data class Leg(
    val category: String, val direction: String, val fromName: String, val toName: String,
    val plannedDep: Long, val actualDep: Long, val plannedArr: Long, val actualArr: Long,
    val plannedTrack: String?, val actualTrack: String?,
) { val delayMin: Int get() = ((actualDep - plannedDep) / 60_000L).toInt() }

data class Trip(val legs: List<Leg>, val transfers: Int, val durationMin: Int, val cancelled: Boolean) {
    val dep: Long get() = legs.first().actualDep
    val arr: Long get() = legs.last().actualArr
}

enum class Direction { ToSchool, ToHome }

data class TravelAdvice(val direction: Direction, val walkMinutes: Int, val leaveAt: Long, val trips: List<Trip>, val chosen: Trip?)

object TravelPlanner {
    private const val MIN = 60_000L

    fun toHome(lastLessonEnd: Long, campusWalkMinutes: Int, trips: List<Trip>, now: Long): TravelAdvice {
        val earliest = maxOf(lastLessonEnd, now) + campusWalkMinutes * MIN
        val ok = trips.filter { !it.cancelled && it.dep >= earliest }.sortedBy { it.dep }
        val chosen = ok.firstOrNull()
        return TravelAdvice(Direction.ToHome, campusWalkMinutes, (chosen?.dep ?: earliest) - campusWalkMinutes * MIN, ok, chosen)
    }

    fun toSchool(firstLessonStart: Long, campusWalkMinutes: Int, homeWalkMinutes: Int, trips: List<Trip>, now: Long, marginMinutes: Int = 5): TravelAdvice {
        val latestArrival = firstLessonStart - (campusWalkMinutes + marginMinutes) * MIN
        val ok = trips.filter { !it.cancelled && it.arr <= latestArrival && it.dep >= now }.sortedByDescending { it.arr }
        val chosen = ok.firstOrNull()
        return TravelAdvice(Direction.ToSchool, homeWalkMinutes, (chosen?.dep ?: latestArrival) - homeWalkMinutes * MIN, ok, chosen)
    }
}
