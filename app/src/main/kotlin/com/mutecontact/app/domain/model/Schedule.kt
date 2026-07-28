package com.mutecontact.app.domain.model

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * A schedule attached to a group or an individual contact override.
 * Determines whether that group/contact is allowed to ring at a given moment.
 */
sealed class Schedule {
    data object AlwaysAllow : Schedule()

    data class Recurring(val windows: List<TimeWindow>) : Schedule()

    fun isActiveAt(dateTime: LocalDateTime): Boolean = when (this) {
        is AlwaysAllow -> true
        is Recurring -> windows.any { it.contains(dateTime) }
    }
}

data class TimeWindow(
    val daysOfWeek: Set<DayOfWeek>,
    val startTime: LocalTime,
    val endTime: LocalTime,
) {
    fun contains(dateTime: LocalDateTime): Boolean {
        if (dateTime.dayOfWeek !in daysOfWeek) return false
        val time = dateTime.toLocalTime()
        return if (startTime <= endTime) {
            time >= startTime && time < endTime
        } else {
            // window wraps past midnight, e.g. 22:00-06:00
            time >= startTime || time < endTime
        }
    }
}
