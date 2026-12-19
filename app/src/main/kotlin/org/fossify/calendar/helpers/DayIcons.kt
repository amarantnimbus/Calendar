package org.fossify.calendar.helpers

import org.fossify.calendar.R

/**
 * Monochrome icons that can be attached to an event to mark special days (doctor, trip...).
 * The choice travels inside the event description as a hidden marker "[[IC:key]]",
 * so it is synchronized with CalDAV like the rest of the event.
 */
object DayIcons {
    data class Icon(val key: String, val drawable: Int, val labelRes: Int)

    val all = listOf(
        Icon("period", R.drawable.ic_day_period, R.string.icon_period),
        Icon("doctor", R.drawable.ic_day_doctor, R.string.icon_doctor),
        Icon("envelope", R.drawable.ic_day_envelope, R.string.icon_envelope),
        Icon("dentist", R.drawable.ic_day_dentist, R.string.icon_dentist),
        Icon("trip", R.drawable.ic_day_trip, R.string.icon_trip),
        Icon("vacation", R.drawable.ic_day_vacation, R.string.icon_vacation),
        Icon("vet", R.drawable.ic_day_vet, R.string.icon_vet),
        Icon("important", R.drawable.ic_day_important, R.string.icon_important),
        Icon("daisy", R.drawable.ic_day_daisy, R.string.icon_daisy),
        Icon("car", R.drawable.ic_day_car, R.string.icon_car),
        Icon("motorbike", R.drawable.ic_day_motorbike, R.string.icon_motorbike),
        Icon("leaf", R.drawable.ic_day_leaf, R.string.icon_leaf),
        Icon("meeting", R.drawable.ic_day_meeting, R.string.icon_meeting),
        Icon("shopping", R.drawable.ic_day_shopping, R.string.icon_shopping),
        Icon("home", R.drawable.ic_day_home, R.string.icon_home),
        Icon("phone", R.drawable.ic_day_phone, R.string.icon_phone),
        Icon("cake", R.drawable.ic_day_cake, R.string.icon_cake),
        Icon("food", R.drawable.ic_day_food, R.string.icon_food),
        Icon("crane", R.drawable.ic_day_crane, R.string.icon_crane),
        Icon("ticket", R.drawable.ic_day_ticket, R.string.icon_ticket),
        Icon("palm", R.drawable.ic_day_palm, R.string.icon_palm)
    )

    private val regex = Regex("\\n?\\[\\[IC:([a-z]+)\\]\\]")

    fun byKey(key: String?): Icon? = all.firstOrNull { it.key == key }

    fun marker(key: String) = "[[IC:$key]]"

    fun keyOf(description: String): String? = regex.find(description)?.groupValues?.get(1)

    fun iconOf(description: String): Icon? = byKey(keyOf(description))

    // hidden flags that travel in the description too: pending event "[[PD]]" and event color "[[CL:rrggbb]]"
    private val extraRegex = Regex("\\n?\\[\\[(?:PD|TK|TD|CL:[0-9A-Fa-f]{6}|FX:[^\\]]*|(?:CK|CS|CH):[01]:[^\\]\\n]*)\\]\\]")
    private val doneRegex = Regex("\\n?\\[\\[TD\\]\\]")
    const val TASK_MARKER = "[[TK]]"
    const val DONE_MARKER = "[[TD]]"

    /** A task shared through CalDAV is a normal event with the hidden marker "[[TK]]"; "[[TD]]" means done. */
    fun isTask(description: String) = description.contains(TASK_MARKER)

    fun isDone(description: String) = description.contains(DONE_MARKER)

    /** Same description with the done marker set or removed, all other markers untouched. */
    fun withDone(description: String, done: Boolean): String {
        val base = doneRegex.replace(description, "").trimEnd()
        return if (done) "$base\n$DONE_MARKER" else base
    }
    private val colorRegex = Regex("\\[\\[CL:([0-9A-Fa-f]{6})\\]\\]")
    const val PENDING_MARKER = "[[PD]]"

    /** Fixed, valid date of pending events (1 January 2000): servers and calendar providers accept it. */
    const val PENDING_START_TS = 946684800L
    const val PENDING_END_TS = 946688400L

    fun isPending(description: String) = description.contains(PENDING_MARKER)

    fun colorOf(description: String): Int? {
        val hex = colorRegex.find(description)?.groupValues?.get(1) ?: return null
        return (0xFF000000 or hex.toLong(16)).toInt()
    }

    // any other hidden marker "[[AB]]" or "[[AB:value]]" (two capital letters), for instance the ones written by the
    // Metges web app: never shown in the text, and kept untouched when the event is saved
    private val otherRegex = Regex("\\n?\\[\\[(?!FS:)([A-Z]{2})(?::[^\\]\\n]*)?\\]\\]")
    private val ownMarkers = setOf("IC", "PD", "TK", "TD", "CL", "FX", "CK", "CS", "CH")

    fun strip(description: String): String =
        otherRegex.replace(extraRegex.replace(regex.replace(description, ""), ""), "").trimEnd()

    /** The hidden marker lines that this screen does not know (ME, MT, MI, RD, MR, MA...), as they were written. */
    fun extrasOf(description: String): String =
        otherRegex.findAll(description).filter { it.groupValues[1] !in ownMarkers }.joinToString("") { "\n" + it.value.trimStart('\n') }

    /** The description with the unknown marker lines [extras] (from [extrasOf]) added at the end. */
    fun withExtras(description: String, extras: String): String = description + extras

    /** Value of a marker like "[[ME:value]]", or null. */
    fun markerValue(description: String, name: String): String? =
        Regex("\\[\\[" + name + ":([^\\]\\n]*)\\]\\]").find(description)?.groupValues?.get(1)

    /** Same description with the marker [name] set to [value] (or removed when null), written at the end. */
    fun setMarker(description: String, name: String, value: String?): String {
        val base = Regex("\\n?\\[\\[" + name + "(?::[^\\]\\n]*)?\\]\\]").replace(description, "").trimEnd()
        return if (value == null) base else "$base\n[[$name:$value]]"
    }

    /** The description as the person wrote it, without the hidden markers (icon and project). */
    fun visibleText(description: String): String = strip(FacturaScripts.stripMarker(description))

    // checklist items travel as hidden lines in order: "[[CK:0:text]]" (0 = pending, 1 = done);
    // "[[CS:d:text]]" is a sub-item (indented) and "[[CH:d:text]]" a title whose sub-items are hidden
    data class CheckItem(var done: Boolean, var text: String, var level: Int = 0, var collapsed: Boolean = false)

    private val checkRegex = Regex("\\n?\\[\\[(CK|CS|CH):([01]):([^\\]\\n]*)\\]\\]")

    fun checklistOf(description: String): List<CheckItem> =
        checkRegex.findAll(description).map {
            val kind = it.groupValues[1]
            CheckItem(it.groupValues[2] == "1", it.groupValues[3], if (kind == "CS") 1 else 0, kind == "CH")
        }.toList()

    /** True when the item at [index] is a title: not indented and followed by at least one sub-item. */
    fun isTitle(items: List<CheckItem>, index: Int) =
        index in items.indices && items[index].level == 0 && index + 1 < items.size && items[index + 1].level == 1

    /** Items with text, as they will be stored. */
    fun cleanChecklist(items: List<CheckItem>): List<CheckItem> {
        val result = items
            .map { CheckItem(it.done, it.text.replace('\n', ' ').replace(']', ')').trim(), it.level, it.collapsed) }
            .filter { it.text.isNotEmpty() }
        result.forEachIndexed { i, item ->
            if (i == 0) item.level = 0
            if (item.level != 0 || !isTitle(result, i)) item.collapsed = false
        }
        return result
    }

    /** The items that count for progress: everything except the titles. */
    fun countable(items: List<CheckItem>): List<CheckItem> = items.filterIndexed { i, _ -> !isTitle(items, i) }

    /** Done / total of a description's checklist (titles do not count), or null when it has none. */
    fun progressOf(description: String): Pair<Int, Int>? {
        val items = countable(cleanChecklist(checklistOf(description)))
        if (items.isEmpty()) return null
        return Pair(items.count { it.done }, items.size)
    }

    fun withIcon(
        description: String,
        key: String?,
        pending: Boolean = false,
        color: Int = 0,
        task: Boolean = false,
        done: Boolean = false,
        checklist: List<CheckItem>? = null,
        extras: String = ""
    ): String {
        val items = cleanChecklist(checklist ?: checklistOf(description))
        var result = strip(description)
        if (task) {
            result += "\n$TASK_MARKER"
            if (done) {
                result += "\n$DONE_MARKER"
            }
        }
        if (key != null) {
            result += "\n${marker(key)}"
        }
        if (pending) {
            result += "\n$PENDING_MARKER"
        }
        if (color != 0) {
            result += "\n[[CL:%06X]]".format(color and 0xFFFFFF)
        }
        items.forEach {
            val kind = if (it.level == 1) "CS" else if (it.collapsed) "CH" else "CK"
            result += "\n[[$kind:${if (it.done) 1 else 0}:${it.text}]]"
        }
        result += extras
        return result
    }
}
