package nl.silkepilon.windesheim.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Lesson(
    val uid: String,
    val start: Long,
    val end: Long,
    val name: String,
    val room: String,
    val teacher: String,
    val classGroup: String,
    val module: String,
    val allDay: Boolean,
) {
    /** "T4.03" -> "T", "4"; "G1 en G2 TC" -> "G", "" */
    val building: String get() = room.firstOrNull { it.isLetter() }?.toString() ?: ""
    val floor: String get() = room.drop(1).takeWhile { it.isDigit() }
}
