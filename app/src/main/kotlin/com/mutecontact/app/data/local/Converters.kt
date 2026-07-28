package com.mutecontact.app.data.local

import androidx.room.TypeConverter
import com.mutecontact.app.domain.model.MuteReason
import com.mutecontact.app.domain.model.Schedule
import com.mutecontact.app.domain.model.TimeWindow
import com.mutecontact.app.domain.model.VibrationPattern
import com.mutecontact.app.domain.model.VolumeTier
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

/**
 * Room type converters. Schedule is encoded as a compact custom string rather than
 * pulling in a JSON dependency, since its shape is simple and fixed:
 *   "ALWAYS"
 *   "RECURRING:MON,TUE|09:00|17:00;SAT,SUN|10:00|12:00"
 */
class Converters {

    @TypeConverter
    fun fromVolumeTier(value: VolumeTier): String = value.name

    @TypeConverter
    fun toVolumeTier(value: String): VolumeTier = VolumeTier.valueOf(value)

    @TypeConverter
    fun fromVibrationPattern(value: VibrationPattern): String = value.name

    @TypeConverter
    fun toVibrationPattern(value: String): VibrationPattern = VibrationPattern.valueOf(value)

    @TypeConverter
    fun fromMuteReason(value: MuteReason): String = value.name

    @TypeConverter
    fun toMuteReason(value: String): MuteReason = MuteReason.valueOf(value)

    @TypeConverter
    fun fromInstant(value: Instant): Long = value.toEpochMilli()

    @TypeConverter
    fun toInstant(value: Long): Instant = Instant.ofEpochMilli(value)

    @TypeConverter
    fun fromStringList(value: List<String>): String =
        if (value.isEmpty()) "" else UNIT_SEPARATOR + value.joinToString(UNIT_SEPARATOR) + UNIT_SEPARATOR

    @TypeConverter
    fun toStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.trim(UNIT_SEPARATOR[0]).split(UNIT_SEPARATOR)

    @TypeConverter
    fun fromSchedule(schedule: Schedule): String = when (schedule) {
        is Schedule.AlwaysAllow -> "ALWAYS"
        is Schedule.Recurring -> "RECURRING:" + schedule.windows.joinToString(";") { window ->
            val days = window.daysOfWeek.joinToString(",") { it.name }
            "$days|${window.startTime}|${window.endTime}"
        }
    }

    @TypeConverter
    fun toSchedule(value: String): Schedule {
        if (value == "ALWAYS" || !value.startsWith("RECURRING:")) return Schedule.AlwaysAllow
        val body = value.removePrefix("RECURRING:")
        if (body.isBlank()) return Schedule.Recurring(emptyList())
        val windows = body.split(";").mapNotNull { chunk ->
            val parts = chunk.split("|")
            if (parts.size != 3) return@mapNotNull null
            val days = parts[0].split(",").map { DayOfWeek.valueOf(it) }.toSet()
            TimeWindow(days, LocalTime.parse(parts[1]), LocalTime.parse(parts[2]))
        }
        return Schedule.Recurring(windows)
    }

    companion object {
        private const val UNIT_SEPARATOR = ""
    }
}
