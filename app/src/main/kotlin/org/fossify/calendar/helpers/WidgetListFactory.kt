package org.fossify.calendar.helpers

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import org.fossify.calendar.R
import org.fossify.calendar.extensions.calendarsDB
import org.fossify.calendar.extensions.config
import org.fossify.calendar.extensions.eventsDB
import org.fossify.calendar.extensions.eventsHelper
import org.fossify.calendar.extensions.getWidgetFontSize
import org.fossify.calendar.extensions.isTaskCompleted
import org.fossify.calendar.extensions.seconds
import org.fossify.calendar.extensions.updateTaskCompletion
import org.fossify.calendar.extensions.updateWidgets
import org.fossify.calendar.extensions.widgetsDB
import org.fossify.calendar.models.Event
import org.fossify.commons.extensions.adjustAlpha
import org.joda.time.DateTime

/** What the scrollable list widget shows, and what its lines do when they are tapped. */
object WidgetListData {
    const val KIND = "wl_kind"
    const val KIND_TOGGLE = "toggle"
    const val KIND_EVENT = "event"
    const val KIND_DAY = "day"

    const val DAYS_BACK = 15
    const val DAYS_FORWARD = 90

    class Card(val event: Event, val code: String)
    class DayHead(val code: String, val title: String, val isPast: Boolean)
    class Result(val items: List<Any>, val startIndex: Int)

    fun codeOf(item: Any) = when (item) {
        is Card -> item.code
        is DayHead -> item.code
        else -> ""
    }

    /** Must run on a background thread. The list starts at today and goes back and forward some days. */
    fun build(context: Context, header: Boolean, period: Int): Result {
        val config = context.config
        val todayCode = Formatter.getTodayCode()
        val now = DateTime()
        val startOfToday = now.withTimeAtStartOfDay()
        val fromTS = if (period == EVENT_PERIOD_TODAY) startOfToday.seconds() else startOfToday.minusDays(DAYS_BACK).seconds()
        val toTS = when (period) {
            0 -> now.plusDays(DAYS_FORWARD).seconds()
            EVENT_PERIOD_TODAY -> now.withTime(23, 59, 59, 999).seconds()
            else -> now.plusSeconds(period).seconds()
        }

        var events = ArrayList<Event>()
        context.eventsHelper.getEventsSync(fromTS, toTS, applyTypeFilter = true) { events = ArrayList(it) }
        val replaceDescription = config.replaceDescription
        val sorted = events.sortedWith(compareBy<Event> { e -> Formatter.getDayCodeFromTS(e.startTS) }.thenBy { e ->
            if (e.isTask() || e.isTaskMarked()) 1 else 0
        }.thenBy { e ->
            if (e.getIsAllDay()) Formatter.getDayStartTS(Formatter.getDayCodeFromTS(e.startTS)) - 1 else e.startTS
        }.thenBy { e ->
            if (e.getIsAllDay()) Formatter.getDayEndTS(Formatter.getDayCodeFromTS(e.endTS)) else e.endTS
        }.thenBy { e -> e.title }.thenBy { e -> if (replaceDescription) e.location else e.description })

        val items = ArrayList<Any>()
        var prevCode = ""
        val nowTs = getNowSeconds()
        sorted.forEach { e ->
            val code = Formatter.getDayCodeFromTS(e.startTS)
            if (code != prevCode) {
                prevCode = code
                // the header already says which day today is; days without events get no heading
                if (!(header && code == todayCode)) {
                    items.add(DayHead(code, Formatter.getDateDayTitle(code), code < todayCode && e.startTS < nowTs))
                }
            }
            items.add(Card(e, code))
        }

        var start = items.indexOfFirst { codeOf(it) >= todayCode }
        if (start < 0) {
            start = maxOf(0, items.size - 1)
        }
        return Result(items, start)
    }

    fun toggleTask(context: Context, eventId: Long, occurrenceTS: Long) {
        if (eventId == 0L) return
        val event = context.eventsDB.getEventWithId(eventId) ?: return
        if (event.isTaskMarked()) {
            event.description = DayIcons.withDone(event.description, !DayIcons.isDone(event.description))
            event.lastUpdated = System.currentTimeMillis()
            context.eventsHelper.updateEvent(event, updateAtCalDAV = true, showToasts = false) {}
        } else if (event.isTask()) {
            val task = context.eventsDB.getTaskWithId(eventId) ?: event
            val copy = task.copy(startTS = if (occurrenceTS != 0L) occurrenceTS else task.startTS)
            context.updateTaskCompletion(copy, !context.isTaskCompleted(copy))
        } else return
        context.updateWidgets()
        RefreshBus.changed()
        TailscaleSync.pushChanges(context)
    }
}

class WidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent) = WidgetListFactory(applicationContext, intent)
}

class WidgetListFactory(private val context: Context, private val intent: Intent) : RemoteViewsService.RemoteViewsFactory {
    private var items: List<Any> = emptyList()
    private var names = HashMap<Long, String>()

    override fun onCreate() {}

    override fun onDataSetChanged() {
        val widgetId = intent.getIntExtra(WIDGET_ID_EXTRA, 0)
        val widget = context.widgetsDBSafe(widgetId)
        items = try {
            WidgetListData.build(context, widget?.header == true, widget?.period ?: 0).items
        } catch (e: Exception) {
            emptyList()
        }
        names = HashMap()
        try {
            context.calendarsDB.getCalendars().forEach { cal ->
                val id = cal.id ?: return@forEach
                names[id] = cal.caldavDisplayName.ifEmpty { cal.title }
            }
        } catch (ignored: Exception) {
        }
    }

    override fun onDestroy() {}
    override fun getCount() = items.size
    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount() = 2
    override fun getItemId(position: Int) = position.toLong()
    override fun hasStableIds() = false

    // black or white, whichever reads better on this colour
    private fun readableOn(color: Int): Int {
        val c = color or 0xFF000000.toInt()
        return if (androidx.core.graphics.ColorUtils.calculateContrast(android.graphics.Color.WHITE, c) >=
            androidx.core.graphics.ColorUtils.calculateContrast(android.graphics.Color.BLACK, c)
        ) android.graphics.Color.WHITE else android.graphics.Color.BLACK
    }

    override fun getViewAt(position: Int): RemoteViews {
        val item = items.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_list_day)
        val config = context.config
        val pkg = context.packageName
        val textColor = config.widgetTextColor
        val bgColor = config.widgetBgColor or 0xFF000000.toInt()
        val fs = context.getWidgetFontSize()
        val sp1 = fs * 0.62f
        val spDay = fs * 0.7f
        val opacity = (100 - config.eventTransparency.coerceIn(0, 100)) / 100f
        // every line (day, event, task) has exactly the same height
        val rowHeight = spDay * 1.3f + 8f

        return when (item) {
            is WidgetListData.DayHead -> {
                val v = RemoteViews(pkg, R.layout.widget_list_day)
                val col = if (config.dimPastEvents && item.isPast) textColor.adjustAlpha(0.5f) else textColor
                v.setTextViewText(R.id.day_title, item.title)
                v.setTextColor(R.id.day_title, col)
                v.setTextViewTextSize(R.id.day_title, TypedValue.COMPLEX_UNIT_SP, spDay)
                v.setInt(R.id.day_line, "setBackgroundColor", col.adjustAlpha(0.45f))
                setHeight(v, R.id.day_holder, rowHeight)
                v.setOnClickFillInIntent(R.id.day_holder, Intent().apply {
                    putExtra(WidgetListData.KIND, WidgetListData.KIND_DAY)
                    putExtra(DAY_CODE, item.code)
                })
                v
            }
            is WidgetListData.Card -> {
                val e = item.event
                val replaceDescription = config.replaceDescription
                val comment = FormatMarks.plain(DayIcons.visibleText(if (replaceDescription) e.location else e.description))
                    .lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: ""
                val isTask = e.isTask() || e.isTaskMarked()
                val done = e.isTaskCompleted() || e.isTaskMarkedDone()
                val strike = !isTask && (e.isAttendeeInviteDeclined() || e.isEventCanceled())
                val dim = if (isTask) false else config.dimPastEvents && e.isPastEvent
                val base = if (isTask) {
                    TaskColors.card(done)
                } else if (dim) {
                    androidx.core.graphics.ColorUtils.blendARGB(e.color or 0xFF000000.toInt(), bgColor, 0.45f)
                } else e.color or 0xFF000000.toInt()
                val shown = androidx.core.graphics.ColorUtils.blendARGB(bgColor, base, opacity)
                val ink = readableOn(shown)

                val sb = android.text.SpannableStringBuilder()
                val initial = names[e.calendarId]?.takeIf { it.isNotEmpty() }?.substring(0, 1)?.uppercase()
                if (initial != null) {
                    val st = sb.length
                    sb.append(initial).append(' ')
                    sb.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, sb.length, 0)
                }
                if (!e.getIsAllDay()) {
                    sb.append(Formatter.getTimeFromTS(context, e.startTS)).append(' ')
                }
                val titleStart = sb.length
                sb.append(e.title)
                sb.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), titleStart, sb.length, 0)
                if (strike) sb.setSpan(android.text.style.StrikethroughSpan(), titleStart, sb.length, 0)
                DayIcons.progressOf(e.description)?.let { sb.append("  ").append("${it.first}/${it.second}") }
                if (comment.isNotEmpty()) {
                    sb.append("  \u00b7  ").append(comment)
                }

                val v = RemoteViews(pkg, R.layout.widget_list_card)
                if (isTask) {
                    v.setViewVisibility(R.id.card_check, android.view.View.VISIBLE)
                    v.setTextViewText(R.id.card_check, if (done) "\u2611" else "\u2610")
                    v.setTextColor(R.id.card_check, ink)
                    v.setTextViewTextSize(R.id.card_check, TypedValue.COMPLEX_UNIT_SP, sp1 * 1.25f)
                    v.setOnClickFillInIntent(R.id.card_check, Intent().apply {
                        putExtra(WidgetListData.KIND, WidgetListData.KIND_TOGGLE)
                        putExtra(EVENT_ID, e.id ?: 0L)
                        putExtra(EVENT_OCCURRENCE_TS, e.startTS)
                    })
                } else {
                    v.setViewVisibility(R.id.card_check, android.view.View.GONE)
                }
                v.setTextViewText(R.id.card_line1, sb)
                v.setTextColor(R.id.card_line1, ink)
                v.setTextViewTextSize(R.id.card_line1, TypedValue.COMPLEX_UNIT_SP, sp1)
                v.setInt(R.id.card_bg, "setColorFilter", base)
                v.setInt(R.id.card_bg, "setImageAlpha", (opacity * 255).toInt())
                setHeight(v, R.id.card_root, rowHeight)
                v.setOnClickFillInIntent(R.id.card_holder, Intent().apply {
                    putExtra(WidgetListData.KIND, WidgetListData.KIND_EVENT)
                    putExtra(EVENT_ID, e.id ?: 0L)
                    putExtra(EVENT_OCCURRENCE_TS, e.startTS)
                    putExtra(IS_TASK, isTask)
                })
                v
            }
            else -> RemoteViews(pkg, R.layout.widget_list_day)
        }
    }

    private fun setHeight(v: RemoteViews, id: Int, dp: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            v.setViewLayoutHeight(id, dp, TypedValue.COMPLEX_UNIT_DIP)
        }
    }

    companion object {
        const val WIDGET_ID_EXTRA = "wl_widget_id"
    }
}

private fun Context.widgetsDBSafe(widgetId: Int) = try {
    widgetsDB.getWidgetWithWidgetId(widgetId)
} catch (e: Exception) {
    null
}
