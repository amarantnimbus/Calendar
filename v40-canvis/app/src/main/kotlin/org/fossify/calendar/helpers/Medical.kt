package org.fossify.calendar.helpers

import android.content.Context
import org.fossify.calendar.R
import org.fossify.calendar.extensions.calendarsDB
import org.fossify.calendar.extensions.eventsDB
import org.fossify.calendar.extensions.eventsHelper
import org.fossify.calendar.extensions.seconds
import org.fossify.calendar.models.CalendarEntity
import org.fossify.calendar.models.Event
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

/**
 * Medical appointments that the Metges web app reads from the calendar "Marina".
 * Everything travels as hidden lines at the end of the event description:
 * [[IC:doctor]] [[ME:specialty]] [[MT:visita|analitica|prova|intervencio]] [[MI:xxxx]] and, for the expected results,
 * [[RD:YYYY-MM-DD]] on the appointment plus an all-day task in Marina with [[TK]] and [[MR:<MI of the appointment>]].
 */
object Medical {
    const val FORCE_NORMAL_EDITOR = "force_normal_editor"
    const val CALENDAR_NAME = "Marina"
    val YELLOW = 0xFFFFE27A.toInt()

    val TYPES = listOf("visita", "analitica", "prova", "intervencio")

    fun typeLabel(context: Context, type: String) = context.getString(
        when (type) {
            "analitica" -> R.string.medical_type_analitica
            "prova" -> R.string.medical_type_prova
            "intervencio" -> R.string.medical_type_intervencio
            else -> R.string.medical_type_visita
        }
    )

    /** The calendar named Marina, or null. Reads the database: call it from a background thread. */
    fun findMarina(context: Context): CalendarEntity? = context.calendarsDB.getCalendars().firstOrNull {
        it.title.equals(CALENDAR_NAME, true) || it.caldavDisplayName.equals(CALENDAR_NAME, true)
    }

    /** Background thread: should this event be edited in the medical form? */
    fun opensInForm(context: Context, event: Event): Boolean {
        if (event.repeatInterval != 0) return false
        if (DayIcons.keyOf(event.description) != "doctor") return false
        if (DayIcons.isTask(event.description)) return false
        return findMarina(context) != null
    }

    fun clean(text: String) = text.replace('\n', ' ').replace(']', ')').trim()

    private val idChars = "abcdefghijklmnopqrstuvwxyz0123456789"

    fun newId(context: Context): String {
        val used = context.eventsDB.getAllEvents().mapNotNull { DayIcons.markerValue(it.description, "MI") }.toSet()
        while (true) {
            val id = (1..4).map { idChars.random() }.joinToString("")
            if (id !in used) return id
        }
    }

    /** Specialties already used in appointments, for the suggestions. Background thread. */
    fun usedSpecialties(context: Context): List<String> = context.eventsDB.getAllEvents()
        .mapNotNull { DayIcons.markerValue(it.description, "ME")?.trim()?.ifEmpty { null } }
        .distinct()
        .sortedBy { it.lowercase() }

    fun defaultTitle(context: Context, type: String, specialty: String) = "${typeLabel(context, type)} – $specialty"

    /** Day (start of day) of the expected results of an appointment, from its [[RD:...]] marker. */
    fun forecastOf(description: String): DateTime? {
        val value = DayIcons.markerValue(description, "RD") ?: return null
        return try {
            DateTime.parse(value).withTimeAtStartOfDay()
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Creates the all-day task "Results ..." in Marina for an appointment, or moves the one that already exists
     * (found through its [[MR:id]] marker). Background thread.
     */
    fun saveResultsTask(context: Context, marina: CalendarEntity, appointmentId: String, kind: String, day: DateTime) {
        val title = context.getString(if (kind == "analitica") R.string.medical_results_blood else R.string.medical_results_test)
        val start = day.withTimeAtStartOfDay()
        val startTS = start.seconds()
        val endTS = start.withHourOfDay(12).seconds()
        val marker = "[[MR:$appointmentId]]"
        val existing = context.eventsDB.getAllEvents().firstOrNull { it.calendarId == marina.id && it.description.contains(marker) }
        if (existing != null) {
            existing.startTS = startTS
            existing.endTS = endTS
            existing.title = title
            existing.lastUpdated = System.currentTimeMillis()
            context.eventsHelper.updateEvent(existing, updateAtCalDAV = true, showToasts = false)
        } else {
            val task = Event(null).apply {
                this.startTS = startTS
                this.endTS = endTS
                this.title = title
                description = "${DayIcons.TASK_MARKER}\n$marker"
                importId = generateImportId()
                timeZone = DateTimeZone.getDefault().id
                flags = FLAG_ALL_DAY
                calendarId = marina.id!!
                lastUpdated = System.currentTimeMillis()
                source = if (marina.caldavCalendarId == 0) SOURCE_SIMPLE_CALENDAR else "$CALDAV-${marina.caldavCalendarId}"
                type = TYPE_EVENT
            }
            context.eventsHelper.insertEvent(task, addToCalDAV = true, showToasts = false)
        }
    }
}
