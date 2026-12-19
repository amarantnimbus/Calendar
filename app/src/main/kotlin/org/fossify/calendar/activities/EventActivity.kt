package org.fossify.calendar.activities

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import org.fossify.calendar.helpers.AttachmentStore
import org.fossify.calendar.helpers.DayIcons
import org.fossify.calendar.helpers.CalendarBubbleDrawable
import org.fossify.calendar.helpers.TaskToggleDrawable
import org.fossify.calendar.helpers.showItemsDialog
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Colors
import android.provider.CalendarContract.Events
import android.provider.ContactsContract.CommonDataKinds
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.text.TextUtils
import android.text.method.LinkMovementMethod
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.RelativeLayout
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.MaterialTimePicker.INPUT_MODE_CLOCK
import com.google.android.material.timepicker.TimeFormat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.fossify.calendar.R
import org.fossify.calendar.adapters.AutoCompleteTextViewAdapter
import org.fossify.calendar.databinding.ActivityEventBinding
import org.fossify.calendar.databinding.ItemAttendeeBinding
import org.fossify.calendar.dialogs.DeleteEventDialog
import org.fossify.calendar.dialogs.EditRepeatingEventDialog
import org.fossify.calendar.dialogs.ReminderWarningDialog
import org.fossify.calendar.dialogs.RepeatLimitTypePickerDialog
import org.fossify.calendar.dialogs.RepeatRuleWeeklyDialog
import org.fossify.calendar.dialogs.SelectCalendarDialog
import org.fossify.calendar.dialogs.SelectEventColorDialog
import org.fossify.calendar.extensions.calDAVHelper
import org.fossify.calendar.extensions.calendarsDB
import org.fossify.calendar.extensions.cancelNotification
import org.fossify.calendar.extensions.config
import org.fossify.calendar.extensions.eventsDB
import org.fossify.calendar.extensions.eventsHelper
import org.fossify.calendar.extensions.getNewEventTimestampFromCode
import org.fossify.calendar.extensions.getRepetitionText
import org.fossify.calendar.extensions.getShortDaysFromBitmask
import org.fossify.calendar.extensions.isXMonthlyRepetition
import org.fossify.calendar.extensions.isXWeeklyRepetition
import org.fossify.calendar.extensions.isXYearlyRepetition
import org.fossify.calendar.extensions.notifyEvent
import org.fossify.calendar.extensions.seconds
import org.fossify.calendar.extensions.shareEvents
import org.fossify.calendar.extensions.showEventRepeatIntervalDialog
import org.fossify.calendar.helpers.ATTENDEES
import org.fossify.calendar.helpers.AVAILABILITY
import org.fossify.calendar.helpers.CALDAV
import org.fossify.calendar.helpers.CALENDAR_ID
import org.fossify.calendar.helpers.CLASS
import org.fossify.calendar.helpers.CURRENT_TIME_ZONE
import org.fossify.calendar.helpers.DELETE_ALL_OCCURRENCES
import org.fossify.calendar.helpers.DELETE_FUTURE_OCCURRENCES
import org.fossify.calendar.helpers.DELETE_SELECTED_OCCURRENCE
import org.fossify.calendar.helpers.EDIT_ALL_OCCURRENCES
import org.fossify.calendar.helpers.EDIT_FUTURE_OCCURRENCES
import org.fossify.calendar.helpers.EDIT_SELECTED_OCCURRENCE
import org.fossify.calendar.helpers.END_TS
import org.fossify.calendar.helpers.EVENT
import org.fossify.calendar.helpers.EVENT_CALENDAR_ID
import org.fossify.calendar.helpers.EVENT_COLOR
import org.fossify.calendar.helpers.EVENT_ID
import org.fossify.calendar.helpers.EVENT_OCCURRENCE_TS
import org.fossify.calendar.helpers.FLAG_ALL_DAY
import org.fossify.calendar.helpers.Formatter
import org.fossify.calendar.helpers.IS_DUPLICATE_INTENT
import org.fossify.calendar.helpers.IS_NEW_EVENT
import org.fossify.calendar.helpers.LOCAL_CALENDAR_ID
import org.fossify.calendar.helpers.NEW_EVENT_SET_HOUR_DURATION
import org.fossify.calendar.helpers.FacturaScripts
import org.fossify.calendar.helpers.NEW_EVENT_START_TS
import org.fossify.calendar.helpers.NEW_TASK_MARKED
import org.fossify.calendar.helpers.NEW_PENDING_EVENT
import org.fossify.calendar.helpers.ORIGINAL_ATTENDEES
import org.fossify.calendar.helpers.ORIGINAL_END_TS
import org.fossify.calendar.helpers.ORIGINAL_START_TS
import org.fossify.calendar.helpers.REMINDER_1_MINUTES
import org.fossify.calendar.helpers.REMINDER_1_TYPE
import org.fossify.calendar.helpers.REMINDER_2_MINUTES
import org.fossify.calendar.helpers.REMINDER_2_TYPE
import org.fossify.calendar.helpers.REMINDER_3_MINUTES
import org.fossify.calendar.helpers.REMINDER_3_TYPE
import org.fossify.calendar.helpers.REMINDER_EMAIL
import org.fossify.calendar.helpers.REMINDER_NOTIFICATION
import org.fossify.calendar.helpers.REMINDER_OFF
import org.fossify.calendar.helpers.REPEAT_INTERVAL
import org.fossify.calendar.helpers.REPEAT_LAST_DAY
import org.fossify.calendar.helpers.REPEAT_LIMIT
import org.fossify.calendar.helpers.REPEAT_ORDER_WEEKDAY
import org.fossify.calendar.helpers.REPEAT_ORDER_WEEKDAY_USE_LAST
import org.fossify.calendar.helpers.REPEAT_RULE
import org.fossify.calendar.helpers.REPEAT_SAME_DAY
import org.fossify.calendar.helpers.SOURCE_IMPORTED_ICS
import org.fossify.calendar.helpers.SOURCE_SIMPLE_CALENDAR
import org.fossify.calendar.helpers.START_TS
import org.fossify.calendar.helpers.STATUS
import org.fossify.calendar.helpers.STORED_LOCALLY_ONLY
import org.fossify.calendar.helpers.TIME_ZONE
import org.fossify.calendar.helpers.generateImportId
import org.fossify.calendar.models.Attendee
import org.fossify.calendar.models.CalendarEntity
import org.fossify.calendar.models.Event
import org.fossify.calendar.models.MyTimeZone
import org.fossify.calendar.models.Reminder
import org.fossify.commons.dialogs.ColorPickerDialog
import org.fossify.commons.dialogs.ConfirmationAdvancedDialog
import org.fossify.commons.dialogs.PermissionRequiredDialog
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.extensions.addBitIf
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.checkAppSideloading
import org.fossify.commons.extensions.getColoredDrawableWithColor
import org.fossify.commons.extensions.getDatePickerDialogTheme
import org.fossify.commons.extensions.getFormattedMinutes
import org.fossify.commons.extensions.getIntValue
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getStringValue
import org.fossify.commons.extensions.getTimePickerDialogTheme
import org.fossify.commons.extensions.hasPermission
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.isDynamicTheme
import org.fossify.commons.extensions.isGone
import org.fossify.commons.extensions.isVisible
import org.fossify.commons.extensions.launchActivityIntent
import org.fossify.commons.extensions.onGlobalLayout
import org.fossify.commons.extensions.onTextChangeListener
import org.fossify.commons.extensions.openNotificationSettings
import org.fossify.commons.extensions.queryCursor
import org.fossify.commons.extensions.setFillWithStroke
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.showPickSecondsDialogHelper
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.value
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.EVERY_DAY_BIT
import org.fossify.commons.helpers.FRIDAY_BIT
import org.fossify.commons.helpers.MONDAY_BIT
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.PERMISSION_READ_CONTACTS
import org.fossify.commons.helpers.SATURDAY_BIT
import org.fossify.commons.helpers.SAVE_DISCARD_PROMPT_INTERVAL
import org.fossify.commons.helpers.SUNDAY_BIT
import org.fossify.commons.helpers.SimpleContactsHelper
import org.fossify.commons.helpers.THURSDAY_BIT
import org.fossify.commons.helpers.TUESDAY_BIT
import org.fossify.commons.helpers.WEDNESDAY_BIT
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.getJavaDayOfWeekFromISO
import org.fossify.commons.models.RadioItem
import org.fossify.commons.views.MyAutoCompleteTextView
import org.joda.time.DateTime
import org.joda.time.DateTimeZone
import java.util.TimeZone
import java.util.regex.Pattern

class EventActivity : SimpleActivity() {
    private val LAT_LON_PATTERN =
        "^[-+]?([1-8]?\\d(\\.\\d+)?|90(\\.0+)?)([,;])\\s*[-+]?(180(\\.0+)?|((1[0-7]\\d)|([1-9]?\\d))(\\.\\d+)?)\$"
    private val SELECT_TIME_ZONE_INTENT = 1

    private var mIsAllDayEvent = false
    private var mReminder1Minutes = REMINDER_OFF
    private var mReminder2Minutes = REMINDER_OFF
    private var mReminder3Minutes = REMINDER_OFF
    private var mReminder1Type = REMINDER_NOTIFICATION
    private var mReminder2Type = REMINDER_NOTIFICATION
    private var mReminder3Type = REMINDER_NOTIFICATION
    private var mRepeatInterval = 0
    private var mRepeatLimit = 0L
    private var mRepeatRule = 0
    private var mCalendarId = LOCAL_CALENDAR_ID
    private var mEventOccurrenceTS = 0L
    private var mLastSavePromptTS = 0L
    private var mEventCalendarId = STORED_LOCALLY_ONLY
    private var mWasContactsPermissionChecked = false
    private var mWasCalendarChanged = false
    private var mAttendees = ArrayList<Attendee>()
    private var mOriginalAttendees = ArrayList<Attendee>()
    private var mAttendeeAutoCompleteViews = ArrayList<MyAutoCompleteTextView>()
    private var mAvailableContacts = ArrayList<Attendee>()
    private var mSelectedContacts = ArrayList<Attendee>()
    private var mAvailability = Attendees.AVAILABILITY_BUSY
    private var mAccessLevel = Events.ACCESS_DEFAULT
    private var mStatus = Events.STATUS_CONFIRMED
    private var mStoredCalendars = ArrayList<CalendarEntity>()
    private var mOriginalTimeZone = DateTimeZone.getDefault().id
    private var mOriginalStartTS = 0L
    private var mOriginalEndTS = 0L
    private var mIsNewEvent = true
    private var mEventColor = 0
    private var mConvertedFromOriginalAllDay = false

    private lateinit var mEventStartDateTime: DateTime
    private lateinit var mEventEndDateTime: DateTime
    private lateinit var mEvent: Event

    private val binding by viewBinding(ActivityEventBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupOptionsMenu()
        refreshMenuItems()

        if (checkAppSideloading()) {
            return
        }

        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.eventNestedScrollview))
        setupMaterialScrollListener(binding.eventNestedScrollview, binding.eventAppbar)

        val intent = intent ?: return
        mWasContactsPermissionChecked = hasPermission(PERMISSION_READ_CONTACTS)

        val eventId = intent.getLongExtra(EVENT_ID, 0L)
        ensureBackgroundThread {
            val locations = eventsDB.getAllLocations()

            runOnUiThread {
                val adapter = ArrayAdapter(this, R.layout.item_dropdown, locations)
                binding.eventLocation.setAdapter(adapter)
            }

            val event = eventsDB.getEventWithId(eventId)
            if (eventId != 0L && event == null) {
                hideKeyboard()
                finish()
                return@ensureBackgroundThread
            }

            // a medical appointment is edited in its own form (the normal editor stays reachable from there)
            if (event != null && savedInstanceState == null
                && !intent.getBooleanExtra(org.fossify.calendar.helpers.Medical.FORCE_NORMAL_EDITOR, false)
                && !intent.getBooleanExtra(IS_DUPLICATE_INTENT, false)
                && org.fossify.calendar.helpers.Medical.opensInForm(this, event)
            ) {
                runOnUiThread {
                    startActivity(Intent(this, MedicalActivity::class.java).apply { putExtra(EVENT_ID, event.id) })
                    finish()
                }
                return@ensureBackgroundThread
            }

            mStoredCalendars =
                calendarsDB.getCalendars().toMutableList() as ArrayList<CalendarEntity>
            val localCalendar =
                mStoredCalendars.firstOrNull { it.id == config.lastUsedLocalCalendarId }
            runOnUiThread {
                if (!isDestroyed && !isFinishing) {
                    gotEvent(savedInstanceState, localCalendar, event)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar()
    }

    private fun setupTopAppBar() {
        setupTopAppBar(binding.eventAppbar, NavigationIcon.Arrow)
        binding.eventToolbar.setNavigationOnClickListener {
            maybeShowUnsavedChangesDialog {
                hideKeyboard()
                finish()
            }
        }
    }

    override fun onBackPressedCompat(): Boolean {
        maybeShowUnsavedChangesDialog {
            performDefaultBack()
        }
        return true
    }

    private fun maybeShowUnsavedChangesDialog(discard: () -> Unit) {
        val now = System.currentTimeMillis()
        if (now - mLastSavePromptTS > SAVE_DISCARD_PROMPT_INTERVAL && isEventChanged()) {
            mLastSavePromptTS = now
            ConfirmationAdvancedDialog(
                activity = this,
                message = "",
                messageId = org.fossify.commons.R.string.save_before_closing,
                positive = org.fossify.commons.R.string.save,
                negative = org.fossify.commons.R.string.discard
            ) {
                if (it) {
                    saveCurrentEvent()
                } else {
                    clearChecklistDraft()
                    discard()
                }
            }
        } else {
            clearChecklistDraft()
            discard()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::mEvent.isInitialized) {
            return
        }

        outState.apply {
            putSerializable(EVENT, mEvent.copy(attendees = emptyList()))
            putLong(START_TS, mEventStartDateTime.seconds())
            putLong(END_TS, mEventEndDateTime.seconds())
            putString(TIME_ZONE, mEvent.timeZone)

            putInt(REMINDER_1_MINUTES, mReminder1Minutes)
            putInt(REMINDER_2_MINUTES, mReminder2Minutes)
            putInt(REMINDER_3_MINUTES, mReminder3Minutes)

            putInt(REMINDER_1_TYPE, mReminder1Type)
            putInt(REMINDER_2_TYPE, mReminder2Type)
            putInt(REMINDER_3_TYPE, mReminder3Type)

            putInt(REPEAT_INTERVAL, mRepeatInterval)
            putInt(REPEAT_RULE, mRepeatRule)
            putLong(REPEAT_LIMIT, mRepeatLimit)

            putString(ATTENDEES, Gson().toJson(getAllAttendees(false)))
            putString(ORIGINAL_ATTENDEES, Gson().toJson(mOriginalAttendees))

            putInt(CLASS, mAccessLevel)
            putInt(AVAILABILITY, mAvailability)
            putInt(STATUS, mStatus)
            putInt(EVENT_COLOR, mEventColor)

            putLong(CALENDAR_ID, mCalendarId)
            putInt(EVENT_CALENDAR_ID, mEventCalendarId)
            putBoolean(IS_NEW_EVENT, mIsNewEvent)
            putLong(ORIGINAL_START_TS, mOriginalStartTS)
            putLong(ORIGINAL_END_TS, mOriginalEndTS)

            // the checklist is not part of the event until it is saved: it is kept here too
            putBooleanArray("ck_done", BooleanArray(mChecklist.size) { mChecklist[it].done })
            putStringArray("ck_text", Array(mChecklist.size) { mChecklist[it].text })
            putIntArray("ck_level", IntArray(mChecklist.size) { mChecklist[it].level })
            putBooleanArray("ck_coll", BooleanArray(mChecklist.size) { mChecklist[it].collapsed })
            putBoolean("ck_shown", mChecklistShown)
            putBoolean("ck_saved", true)
        }
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (!savedInstanceState.containsKey(START_TS)) {
            hideKeyboard()
            finish()
            return
        }

        savedInstanceState.apply {
            mEvent = getSerializable(EVENT) as Event
            mEventStartDateTime = Formatter.getDateTimeFromTS(getLong(START_TS))
            mEventEndDateTime = Formatter.getDateTimeFromTS(getLong(END_TS))
            mEvent.timeZone = getString(TIME_ZONE) ?: TimeZone.getDefault().id

            mReminder1Minutes = getInt(REMINDER_1_MINUTES)
            mReminder2Minutes = getInt(REMINDER_2_MINUTES)
            mReminder3Minutes = getInt(REMINDER_3_MINUTES)

            mReminder1Type = getInt(REMINDER_1_TYPE)
            mReminder2Type = getInt(REMINDER_2_TYPE)
            mReminder3Type = getInt(REMINDER_3_TYPE)

            mAccessLevel = getInt(CLASS)
            mAvailability = getInt(AVAILABILITY)
            mStatus = getInt(STATUS)
            mEventColor = getInt(EVENT_COLOR)

            mRepeatInterval = getInt(REPEAT_INTERVAL)
            mRepeatRule = getInt(REPEAT_RULE)
            mRepeatLimit = getLong(REPEAT_LIMIT)

            val token = object : TypeToken<List<Attendee>>() {}.type
            mAttendees =
                Gson().fromJson<ArrayList<Attendee>>(getString(ATTENDEES), token) ?: ArrayList()
            mOriginalAttendees =
                Gson().fromJson<ArrayList<Attendee>>(getString(ORIGINAL_ATTENDEES), token)
                    ?: ArrayList()
            mEvent.attendees = mAttendees

            mCalendarId = getLong(CALENDAR_ID)
            mEventCalendarId = getInt(EVENT_CALENDAR_ID)
            mIsNewEvent = getBoolean(IS_NEW_EVENT)
            mOriginalStartTS = getLong(ORIGINAL_START_TS)
            mOriginalEndTS = getLong(ORIGINAL_END_TS)
        }

        if (savedInstanceState.getBoolean("ck_saved", false)) {
            val done = savedInstanceState.getBooleanArray("ck_done") ?: BooleanArray(0)
            val text = savedInstanceState.getStringArray("ck_text") ?: emptyArray()
            val level = savedInstanceState.getIntArray("ck_level") ?: IntArray(0)
            val coll = savedInstanceState.getBooleanArray("ck_coll") ?: BooleanArray(0)
            mChecklist.clear()
            for (i in text.indices) {
                mChecklist.add(DayIcons.CheckItem(done.getOrElse(i) { false }, text[i], level.getOrElse(i) { 0 }, coll.getOrElse(i) { false }))
            }
            mChecklistShown = savedInstanceState.getBoolean("ck_shown", false) || mChecklist.isNotEmpty()
            mChecklistAdapter?.refresh()
            updateChecklistUi()
        }

        checkRepeatTexts(mRepeatInterval)
        checkRepeatRule()
        updateTexts()
        updateCalendar()
        checkAttendees()
        updateActionBarTitle()
    }

    // ---- draft of the checklist: kept when the screen is left without pressing the check ----
    private var mDraftDisabled = false

    private fun draftPrefs() = getSharedPreferences("checklist_drafts", MODE_PRIVATE)

    private fun draftKey(): String? {
        if (!::mEvent.isInitialized) return null
        val id = mEvent.id ?: return null
        return "e$id"
    }

    private fun saveChecklistDraft() {
        if (mDraftDisabled) return
        val key = draftKey() ?: return
        val original = DayIcons.checklistOf(mEvent.description)
        val current = mChecklist.map { DayIcons.CheckItem(it.done, it.text, it.level, it.collapsed) }
        if (current == original) {
            draftPrefs().edit().remove(key).apply()
            return
        }
        val json = Gson().toJson(mapOf("t" to System.currentTimeMillis(), "items" to current))
        draftPrefs().edit().putString(key, json).apply()
    }

    private fun loadChecklistDraft(): List<DayIcons.CheckItem>? {
        val key = draftKey() ?: return null
        val raw = draftPrefs().getString(key, null) ?: return null
        return try {
            val obj = Gson().fromJson(raw, com.google.gson.JsonObject::class.java)
            val time = obj.get("t").asLong
            if (System.currentTimeMillis() - time > 3L * 24 * 3600 * 1000) {
                draftPrefs().edit().remove(key).apply()
                return null
            }
            obj.getAsJsonArray("items").map {
                val o = it.asJsonObject
                DayIcons.CheckItem(
                    o.get("done").asBoolean,
                    o.get("text").asString,
                    o.get("level")?.asInt ?: 0,
                    o.get("collapsed")?.asBoolean ?: false
                )
            }
        } catch (e: Exception) {
            draftPrefs().edit().remove(key).apply()
            null
        }
    }

    private fun clearChecklistDraft() {
        mDraftDisabled = true
        draftKey()?.let { draftPrefs().edit().remove(it).apply() }
    }

    override fun onPause() {
        saveChecklistDraft()
        super.onPause()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, resultData: Intent?) {
        if (requestCode == ATTACH_REQUEST && resultCode == RESULT_OK) {
            resultData?.data?.let { handleAttachmentPicked(it) }
        }
        if (
            requestCode == SELECT_TIME_ZONE_INTENT
            && resultCode == RESULT_OK && resultData?.hasExtra(TIME_ZONE) == true
        ) {
            val timeZone = resultData.getSerializableExtra(TIME_ZONE) as MyTimeZone
            mEvent.timeZone = timeZone.zoneName
            updateTimeZoneText()
        }
        super.onActivityResult(requestCode, resultCode, resultData)
    }

    private fun gotEvent(
        savedInstanceState: Bundle?,
        localCalendar: CalendarEntity?,
        event: Event?,
    ) = binding.apply {
        if (localCalendar == null || localCalendar.caldavCalendarId != 0) {
            config.lastUsedLocalCalendarId = LOCAL_CALENDAR_ID
        }

        mCalendarId = if (config.defaultCalendarId == -1L) {
            val lastCaldavId = config.lastUsedCaldavCalendarId
            val canUseLastCaldav = config.caldavSync
                && lastCaldavId != STORED_LOCALLY_ONLY
                && config.getSyncedCalendarIdsAsList().contains(lastCaldavId)
            if (canUseLastCaldav) {
                mStoredCalendars.firstOrNull { it.caldavCalendarId == lastCaldavId }?.id
                    ?: config.lastUsedLocalCalendarId
            } else {
                config.lastUsedLocalCalendarId
            }
        } else {
            mStoredCalendars.firstOrNull { it.id == config.defaultCalendarId }?.id
                ?: config.lastUsedLocalCalendarId
        }

        if (event == null) {
            // new events never start in the local calendar nor in "Junts"
            val juntsCal = findJuntsCalendar()
            val unwanted = { id: Long? -> id == LOCAL_CALENDAR_ID || (juntsCal != null && id == juntsCal.id) }
            if (unwanted(mCalendarId)) {
                mCalendarId = mStoredCalendars.firstOrNull { it.id == config.ownCalendarId && !unwanted(it.id) }?.id
                    ?: mStoredCalendars.firstOrNull { it.caldavCalendarId != 0 && !unwanted(it.id) }?.id
                    ?: mCalendarId
            }
        }

        if (event != null) {
            mEvent = event
            mEventOccurrenceTS = intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L)
            if (savedInstanceState == null) {
                setupEditEvent()
            }

            if (intent.getBooleanExtra(IS_DUPLICATE_INTENT, false)) {
                // a copy of a medical appointment is a new one: it must not share the identifier
                mExtraMarkers = mExtraMarkers.lines().filter { l -> !l.startsWith("[[MI:") && !l.startsWith("[[RD:") && !l.startsWith("[[MR:") && !l.startsWith("[[MA:") }
                    .joinToString("") { l -> if (l.isEmpty()) "" else "\n$l" }
                mEvent.id = null
                eventToolbar.title = getString(R.string.new_event)
            } else {
                cancelNotification(mEvent.id!!)
            }
        } else {
            mEvent = Event(null)
            config.apply {
                mReminder1Minutes =
                    if (usePreviousEventReminders && lastEventReminderMinutes1 >= -1) {
                        lastEventReminderMinutes1
                    } else {
                        defaultReminder1
                    }

                mReminder2Minutes =
                    if (usePreviousEventReminders && lastEventReminderMinutes2 >= -1) {
                        lastEventReminderMinutes2
                    } else {
                        defaultReminder2
                    }

                mReminder3Minutes =
                    if (usePreviousEventReminders && lastEventReminderMinutes3 >= -1) {
                        lastEventReminderMinutes3
                    } else {
                        defaultReminder3
                    }
            }

            if (savedInstanceState == null) {
                setupNewEvent()
            }
        }

        if (savedInstanceState == null) {
            updateCalendar()
            updateTexts()
        }

        eventShowOnMap.setOnClickListener { showOnMap() }
        eventStartDate.setOnClickListener { setupStartDate() }
        eventStartTime.setOnClickListener { setupStartTime() }
        eventEndDate.setOnClickListener { setupEndDate() }
        eventEndTime.setOnClickListener { setupEndTime() }
        eventTimeZone.setOnClickListener { setupTimeZone() }

        eventAllDay.setOnCheckedChangeListener { _, isChecked -> toggleAllDay(isChecked) }
        eventRepetition.setOnClickListener { showRepeatIntervalDialog() }
        eventRepetitionRuleHolder.setOnClickListener { showRepetitionRuleDialog() }
        eventRepetitionLimitHolder.setOnClickListener { showRepetitionTypePicker() }

        eventReminder1.setOnClickListener {
            handleNotificationAvailability {
                if (config.wasAlarmWarningShown) {
                    showReminder1Dialog()
                } else {
                    ReminderWarningDialog(this@EventActivity) {
                        config.wasAlarmWarningShown = true
                        showReminder1Dialog()
                    }
                }
            }
        }

        eventReminder2.setOnClickListener { showReminder2Dialog() }
        eventReminder3.setOnClickListener { showReminder3Dialog() }

        eventReminder1Type.setOnClickListener {
            showReminderTypePicker(mReminder1Type) {
                mReminder1Type = it
                updateReminderTypeImage(
                    view = eventReminder1Type,
                    reminder = Reminder(mReminder1Minutes, mReminder1Type)
                )
            }
        }

        eventReminder2Type.setOnClickListener {
            showReminderTypePicker(mReminder2Type) {
                mReminder2Type = it
                updateReminderTypeImage(
                    view = eventReminder2Type,
                    reminder = Reminder(mReminder2Minutes, mReminder2Type)
                )
            }
        }

        eventReminder3Type.setOnClickListener {
            showReminderTypePicker(mReminder3Type) {
                mReminder3Type = it
                updateReminderTypeImage(
                    view = eventReminder3Type,
                    reminder = Reminder(mReminder3Minutes, mReminder3Type)
                )
            }
        }

        eventAccessLevel.setOnClickListener {
            showAccessLevelPicker(mAccessLevel) {
                mAccessLevel = it
                updateAccessLevelText()
            }
        }

        eventAvailability.setOnClickListener {
            showAvailabilityPicker(mAvailability) {
                mAvailability = it
                updateAvailabilityText()
            }
        }

        eventStatus.setOnClickListener {
            showStatusPicker(mStatus) {
                mStatus = it
                updateStatusText()
            }
        }

        eventCalendarHolder.setOnClickListener { showCalendarDialog() }
        eventAllDay.apply {
            isChecked = mEvent.getIsAllDay()
            jumpDrawablesToCurrentState()
        }

        eventAllDayHolder.setOnClickListener {
            eventAllDay.toggle()
        }

        eventColorHolder.setOnClickListener {
            showEventColorDialog()
        }

        setupNewHeader()
        updateTextColors(eventNestedScrollview)
        updateIconColors()
        refreshMenuItems()
        showOrHideTimeZone()
    }

    private fun updateConfirmButton(color: Int) {
        val bg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dp(10).toFloat()
            setColor(color or 0xFF000000.toInt())
        }
        binding.eventConfirmFab.background = bg
        binding.eventConfirmFab.setColorFilter(org.fossify.calendar.helpers.EventCards.readableOn(color))
    }

    // events of the calendars marked as read-only in the settings cannot be edited
    private fun canEditCurrent(): Boolean {
        if (!::mEvent.isInitialized || mEvent.id == null) return true
        return !config.readOnlyCalendarIds.contains(mEvent.calendarId.toString())
    }

    private var mReadOnly = false

    private fun applyReadOnly() = binding.apply {
        mReadOnly = true
        listOf<android.view.View>(
            eventTitle, eventDescription, eventHeaderDate, eventHeaderTime, eventTimeRow,
            eventIconReminder, eventIconAttach, eventIconCalendar, eventIconColor, eventIconDay, eventIconTime,
            eventIconTask, eventConfirmFab, eventIconProject, eventProject, eventProjectType, eventFsDetails
        ).forEach {
            it.isEnabled = false
            it.isClickable = false
            it.isLongClickable = false
            it.alpha = 0.35f
        }
        eventToolbar.menu.apply {
            findItem(R.id.delete)?.isEnabled = false
            findItem(R.id.share)?.isEnabled = false
            findItem(R.id.delete)?.icon?.mutate()?.alpha = 90
            findItem(R.id.share)?.icon?.mutate()?.alpha = 90
        }
    }

    private fun refreshMenuItems() {
        if (::mEvent.isInitialized) {
            binding.eventToolbar.menu.apply {
                findItem(R.id.delete).isVisible = mEvent.id != null
                findItem(R.id.share).isVisible = mEvent.id != null
                findItem(R.id.duplicate).isVisible = false
                findItem(R.id.save).isVisible = false
            }
            updateTaskUi()
            if (!canEditCurrent()) applyReadOnly()
        }
    }

    private var mTaskUiReady = false
    private var mTaskDone = false

    // ---- checklist inside the event/task (items travel as hidden lines in the description) ----
    private val mChecklist = mutableListOf<DayIcons.CheckItem>()
    private var mChecklistAdapter: org.fossify.calendar.adapters.ChecklistAdapter? = null
    private var mChecklistTouch: androidx.recyclerview.widget.ItemTouchHelper? = null
    private var mChecklistShown = false

    private fun setupChecklist() {
        val rv = binding.eventChecklistList
        if (mChecklistAdapter == null) {
            rv.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
            rv.isNestedScrollingEnabled = false
            val adapter = org.fossify.calendar.adapters.ChecklistAdapter(
                context = this,
                items = mChecklist,
                textColor = getProperTextColor(),
                onChanged = { onChecklistChanged() },
                onRemoved = { updateChecklistUi() },
                startDrag = { holder -> mChecklistTouch?.startDrag(holder) }
            )
            mChecklistAdapter = adapter
            rv.adapter = adapter
            mChecklistTouch = androidx.recyclerview.widget.ItemTouchHelper(object : androidx.recyclerview.widget.ItemTouchHelper.SimpleCallback(
                androidx.recyclerview.widget.ItemTouchHelper.UP or androidx.recyclerview.widget.ItemTouchHelper.DOWN or
                    androidx.recyclerview.widget.ItemTouchHelper.START or androidx.recyclerview.widget.ItemTouchHelper.END,
                0
            ) {
                private var dragDx = 0f

                override fun isLongPressDragEnabled() = false

                override fun onChildDraw(
                    c: android.graphics.Canvas,
                    recyclerView: androidx.recyclerview.widget.RecyclerView,
                    viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                    dX: Float,
                    dY: Float,
                    actionState: Int,
                    isCurrentlyActive: Boolean
                ) {
                    if (actionState == androidx.recyclerview.widget.ItemTouchHelper.ACTION_STATE_DRAG && isCurrentlyActive) {
                        dragDx = dX
                    }
                    super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
                }

                override fun clearView(
                    recyclerView: androidx.recyclerview.widget.RecyclerView,
                    viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder
                ) {
                    super.clearView(recyclerView, viewHolder)
                    val dx = dragDx
                    dragDx = 0f
                    val pos = viewHolder.adapterPosition
                    recyclerView.post { adapter.dragFinished(pos, dx) }
                }

                override fun onMove(
                    recyclerView: androidx.recyclerview.widget.RecyclerView,
                    viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder,
                    target: androidx.recyclerview.widget.RecyclerView.ViewHolder
                ): Boolean {
                    adapter.move(viewHolder.adapterPosition, target.adapterPosition)
                    return true
                }

                override fun onSwiped(viewHolder: androidx.recyclerview.widget.RecyclerView.ViewHolder, direction: Int) {
                    adapter.remove(viewHolder.adapterPosition)
                }
            })
            mChecklistTouch?.attachToRecyclerView(rv)

            val accent = getProperPrimaryColor()
            binding.eventChecklistAdd.setTextColor(accent)
            val textColor = getProperTextColor()
            binding.eventChecklistAddItem.setColorFilter(accent)
            binding.eventChecklistRemove.setColorFilter(textColor)
            binding.eventChecklistTitle.setTextColor(textColor)
            binding.eventChecklistCount.setTextColor(textColor)
            binding.eventChecklistAdd.setOnClickListener {
                mChecklistShown = true
                if (mChecklist.isEmpty()) {
                    addChecklistItem()
                } else {
                    updateChecklistUi()
                }
            }
            binding.eventChecklistAddItem.setOnClickListener { addChecklistItem() }
            binding.eventChecklistRemove.setOnClickListener {
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setMessage(R.string.checklist_remove_confirm)
                    .setPositiveButton(android.R.string.ok) { _, _ ->
                        mChecklist.clear()
                        mChecklistShown = false
                        mChecklistAdapter?.refresh()
                        updateChecklistUi()
                        onChecklistChanged()
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
        mChecklistShown = mChecklist.isNotEmpty()
        mChecklistAdapter?.refresh()
        updateChecklistUi()
    }

    private fun addChecklistItem() {
        mChecklistShown = true
        mChecklistAdapter?.addAtEnd()
        updateChecklistUi()
        mChecklistAdapter?.let { binding.eventChecklistList.scrollToPosition(it.lastPosition()) }
    }

    private fun updateChecklistUi() {
        val active = mChecklistShown || mChecklist.isNotEmpty()
        binding.apply {
            eventChecklistAdd.beGoneIf(active)
            eventChecklistHeader.beVisibleIf(active)
            eventChecklistList.beVisibleIf(active)
        }
        updateChecklistCount()
    }

    private fun updateChecklistCount() {
        val items = DayIcons.countable(DayIcons.cleanChecklist(mChecklist))
        binding.eventChecklistCount.text = if (items.isEmpty()) "" else "${items.count { it.done }}/${items.size}"
    }

    private fun onChecklistChanged() {
        updateChecklistCount()
        if (!mIsTaskMarked) return
        val items = DayIcons.countable(DayIcons.cleanChecklist(mChecklist))
        if (items.isEmpty()) return
        val allDone = items.all { it.done }
        if (allDone != mTaskDone) {
            mTaskDone = allDone
            updateTaskUi()
        }
    }

    // the "Task" switch of the editor: a task is an event with the hidden marker [[TK]]
    private fun updateTaskUi() {
        binding.apply {
            eventTaskSwitch.setOnCheckedChangeListener(null)
            eventTaskSwitch.isChecked = mIsTaskMarked
            eventTaskSwitch.setOnCheckedChangeListener { _, checked ->
                mIsTaskMarked = checked
                updateTaskUi()
            }
            eventIconAttach.beVisibleIf(!mIsTaskMarked)
            // grey = plain event, white = task, white and inverted = task done
            val taskState = if (!mIsTaskMarked) 0 else if (mTaskDone) 2 else 1
            eventIconTask.setImageDrawable(TaskToggleDrawable(taskState, getProperTextColor(), getProperBackgroundColor()))
            eventIconTask.setOnClickListener {
                if (!mIsTaskMarked) {
                    mIsTaskMarked = true
                    mTaskDone = false
                } else {
                    mTaskDone = !mTaskDone
                }
                updateTaskUi()
            }
            eventIconTask.setOnLongClickListener {
                mIsTaskMarked = false
                mTaskDone = false
                updateTaskUi()
                true
            }
            eventTitle.hint = getString(if (mIsTaskMarked) R.string.task_name_hint else R.string.event_name_hint)
            eventDescription.hint = getString(if (mIsTaskMarked) R.string.task_comment_hint else R.string.comment_hint)
            updateActionBarTitle()
            eventDoneButton.beGone()
            eventDoneButton.text = getString(
                if (DayIcons.isDone(mEvent.description)) R.string.mark_task_pending else R.string.mark_task_done
            )
            eventDoneButton.setOnClickListener { toggleTaskDone() }
            if (!mTaskUiReady) {
                mTaskUiReady = true
                eventDescription.setOnTouchListener { v, ev ->
                    if (eventDescription.canScrollVertically(1) || eventDescription.canScrollVertically(-1)) {
                        v.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    if (ev.action == android.view.MotionEvent.ACTION_UP) {
                        v.parent.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
                // the long text fills all the screen space left and then scrolls inside
                eventNestedScrollview.addOnLayoutChangeListener { _, _, top, _, bottom, _, _, _, _ ->
                    val view = eventDescription
                    var offset = view.top
                    var parent = view.parent as? android.view.View
                    while (parent != null && parent !== eventNestedScrollview) {
                        if (parent === eventNestedScrollview.getChildAt(0)) break
                        offset += parent.top
                        parent = parent.parent as? android.view.View
                    }
                    val reserved = if (eventDoneButton.visibility == android.view.View.VISIBLE) {
                        eventDoneButton.height + dp(32)
                    } else 0
                    val avail = (bottom - top) - offset - reserved - dp(16)
                    val max = avail.coerceAtLeast(dp(200))
                    if (view.maxHeight != max) {
                        view.maxHeight = max
                    }
                }
            }
        }
    }

    private fun setupOptionsMenu() {
        binding.eventToolbar.setOnMenuItemClickListener { menuItem ->
            if (!::mEvent.isInitialized) {
                return@setOnMenuItemClickListener true
            }

            if (mReadOnly) return@setOnMenuItemClickListener true
            when (menuItem.itemId) {
                R.id.save -> saveCurrentEvent()
                R.id.delete -> deleteEvent()
                R.id.duplicate -> duplicateEvent()
                R.id.share -> shareEvent()
                                else -> return@setOnMenuItemClickListener false
            }
            return@setOnMenuItemClickListener true
        }
    }

    // a task shared through CalDAV is an event with a hidden marker: done / pending is a marker too
    private fun toggleTaskDone() {
        val id = mEvent.id ?: return
        ensureBackgroundThread {
            val event = eventsDB.getEventWithId(id) ?: return@ensureBackgroundThread
            event.description = DayIcons.withDone(event.description, !DayIcons.isDone(event.description))
            event.lastUpdated = System.currentTimeMillis()
            eventsHelper.updateEvent(event, updateAtCalDAV = true, showToasts = false) {
                runOnUiThread {
                    hideKeyboard()
                    finish()
                }
            }
        }
    }

    private fun getStartEndTimes(): Pair<Long, Long> {
        if (mIsAllDayEvent) {
            val newStartTS = mEventStartDateTime.withTimeAtStartOfDay().seconds()
            val newEndTS = mEventEndDateTime.withTimeAtStartOfDay().withHourOfDay(12).seconds()
            return Pair(newStartTS, newEndTS)
        } else {
            val offset = if (
                !config.allowChangingTimeZones
                || mEvent.getTimeZoneString().equals(mOriginalTimeZone, true)
            ) {
                0
            } else {
                val original = mOriginalTimeZone.ifEmpty { DateTimeZone.getDefault().id }
                val millis = System.currentTimeMillis()
                val newOffset = DateTimeZone.forID(mEvent.getTimeZoneString()).getOffset(millis)
                val oldOffset = DateTimeZone.forID(original).getOffset(millis)
                (newOffset - oldOffset) / 1000L
            }

            val newStartTS = mEventStartDateTime.seconds() - offset
            val newEndTS = mEventEndDateTime.seconds() - offset
            return Pair(newStartTS, newEndTS)
        }
    }

    private fun getReminders(): ArrayList<Reminder> {
        return arrayListOf(
            Reminder(mReminder1Minutes, mReminder1Type),
            Reminder(mReminder2Minutes, mReminder2Type),
            Reminder(mReminder3Minutes, mReminder3Type)
        ).filter { it.minutes != REMINDER_OFF }
            .sortedBy { it.minutes }
            .toMutableList() as ArrayList<Reminder>
    }

    private fun isEventChanged(): Boolean {
        if (!::mEvent.isInitialized) {
            return false
        }

        var newStartTS: Long
        var newEndTS: Long
        getStartEndTimes().apply {
            newStartTS = first
            newEndTS = second
        }

        val hasTimeChanged = if (mIsUnscheduled) {
            false
        } else if (mOriginalStartTS == 0L) {
            mEvent.startTS != newStartTS || mEvent.endTS != newEndTS
        } else {
            mOriginalStartTS != newStartTS || mOriginalEndTS != newEndTS
        }

        val reminders = getReminders()
        return binding.eventTitle.text.toString() != mEvent.title ||
                binding.eventLocation.text.toString() != mEvent.location ||
                FacturaScripts.withMarker(DayIcons.withIcon(binding.eventDescription.text.toString(), mDayIconKey, mIsUnscheduled, mEventColor, mIsTaskMarked, mTaskDone, mChecklist, mExtraMarkers), mProject, mProjectType, mFsExtras) != mEvent.description ||
                binding.eventTimeZone.text != mEvent.getTimeZoneString() ||
                reminders != mEvent.getReminders() ||
                mRepeatInterval != mEvent.repeatInterval ||
                mRepeatRule != mEvent.repeatRule ||
                mRepeatLimit != mEvent.repeatLimit ||
                attendeesChanged() ||
                mAvailability != mEvent.availability ||
                mAccessLevel != mEvent.accessLevel ||
                mStatus != mEvent.status ||
                mCalendarId != mEvent.calendarId ||
                mWasCalendarChanged ||
                mIsAllDayEvent != mEvent.getIsAllDay() ||
                mEventColor != mEvent.color ||
                hasTimeChanged
    }

    private fun attendeesChanged(): Boolean {
        val currentAttendees = getAllAttendees(false).sortedBy { it.email }
        val originalAttendees = mOriginalAttendees.sortedBy { it.email }
        if (currentAttendees.size != originalAttendees.size) {
            return true
        }

        return currentAttendees.zip(originalAttendees).any { (first, second) ->
            first.email != second.email ||
                    first.status != second.status ||
                    first.relationship != second.relationship
        }
    }

    private fun updateTexts() {
        updateRepetitionText()
        checkReminderTexts()
        updateStartTexts()
        updateEndTexts()
        updateTimeZoneText()
        updateCalDAVVisibility()
        updateAvailabilityText()
        updateStatusText()
        updateAccessLevelText()
    }

    private fun setupEditEvent() {
        mIsNewEvent = false
        val realStart = if (mEventOccurrenceTS == 0L) mEvent.startTS else mEventOccurrenceTS
        val duration = mEvent.endTS - mEvent.startTS
        mOriginalStartTS = realStart
        mOriginalEndTS = realStart + duration

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        binding.eventToolbar.title = getString(R.string.edit_event)
        mOriginalTimeZone = mEvent.timeZone
        if ((mEvent.startTS == 0L && mEvent.endTS == 0L) || DayIcons.isPending(mEvent.description)) {
            // event waiting to be scheduled: show today while it has no date
            mIsUnscheduled = true
            mEventStartDateTime = DateTime.now().withTimeAtStartOfDay()
            mEventEndDateTime = mEventStartDateTime
        } else if (config.allowChangingTimeZones) {
            try {
                mEventStartDateTime = Formatter.getDateTimeFromTS(realStart)
                    .withZone(DateTimeZone.forID(mOriginalTimeZone))
                mEventEndDateTime = Formatter.getDateTimeFromTS(realStart + duration)
                    .withZone(DateTimeZone.forID(mOriginalTimeZone))
            } catch (e: Exception) {
                showErrorToast(e)
                mEventStartDateTime = Formatter.getDateTimeFromTS(realStart)
                mEventEndDateTime = Formatter.getDateTimeFromTS(realStart + duration)
            }
        } else {
            mEventStartDateTime = Formatter.getDateTimeFromTS(realStart)
            mEventEndDateTime = Formatter.getDateTimeFromTS(realStart + duration)
        }

        binding.eventTitle.setText(mEvent.title)
        binding.eventLocation.setText(mEvent.location)
        binding.eventDescription.setText(DayIcons.strip(FacturaScripts.stripMarker(mEvent.description)))
        mProject = FacturaScripts.markerProject(mEvent.description)
        mProjectType = FacturaScripts.markerType(mEvent.description)
        mFsExtras = FacturaScripts.markerExtras(mEvent.description)
        mDayIconKey = DayIcons.keyOf(mEvent.description)
        mExtraMarkers = DayIcons.extrasOf(mEvent.description)
        mIsTaskMarked = DayIcons.isTask(mEvent.description)
        mTaskDone = mIsTaskMarked && DayIcons.isDone(mEvent.description)
        mChecklist.clear()
        mChecklist.addAll(DayIcons.checklistOf(mEvent.description))
        // an unsaved checklist left from before (the screen was closed without the check) comes back
        loadChecklistDraft()?.let {
            mChecklist.clear()
            mChecklist.addAll(it)
        }
        setupChecklist()
        updateProjectRow()
        updateDayIcon()
        updateAttachIcon()
        updateTaskUi()

        mReminder1Minutes = mEvent.reminder1Minutes
        mReminder2Minutes = mEvent.reminder2Minutes
        mReminder3Minutes = mEvent.reminder3Minutes
        mReminder1Type = mEvent.reminder1Type
        mReminder2Type = mEvent.reminder2Type
        mReminder3Type = mEvent.reminder3Type
        mRepeatInterval = mEvent.repeatInterval
        mRepeatLimit = mEvent.repeatLimit
        mRepeatRule = mEvent.repeatRule
        mCalendarId = mEvent.calendarId
        mEventCalendarId = mEvent.getCalDAVCalendarId()
        mAvailability = mEvent.availability
        mAccessLevel = mEvent.accessLevel
        mStatus = mEvent.status
        mEventColor = DayIcons.colorOf(mEvent.description) ?: mEvent.color

        mAttendees = mEvent.attendees.toMutableList() as ArrayList<Attendee>
        mOriginalAttendees = mAttendees.map { it.copy() }.toMutableList() as ArrayList<Attendee>

        checkRepeatTexts(mRepeatInterval)
        checkAttendees()
    }

    private fun setupNewEvent() {
        if (mChecklistAdapter == null) {
            setupChecklist()
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        binding.eventTitle.requestFocus()
        binding.eventToolbar.title = getString(R.string.new_event)

        val selectedCalendar = mStoredCalendars.firstOrNull { it.id == mCalendarId }
        val selectedCaldavId = selectedCalendar?.caldavCalendarId ?: 0
        val isSelectedCaldavOk =
            selectedCaldavId != 0 && config.caldavSync && config.getSyncedCalendarIdsAsList()
                .contains(selectedCaldavId)

        if (isSelectedCaldavOk) {
            mEventCalendarId = selectedCaldavId
        } else {
            mEventCalendarId = STORED_LOCALLY_ONLY
            if (selectedCalendar == null || selectedCalendar.caldavCalendarId != 0) {
                mCalendarId = config.lastUsedLocalCalendarId
            }
        }

        if (intent.action == Intent.ACTION_EDIT || intent.action == Intent.ACTION_INSERT) {
            val startTS = intent.getLongExtra("beginTime", System.currentTimeMillis()) / 1000L
            mEventStartDateTime = Formatter.getDateTimeFromTS(startTS)

            val endTS = intent.getLongExtra("endTime", System.currentTimeMillis()) / 1000L
            mEventEndDateTime = Formatter.getDateTimeFromTS(endTS)

            if (intent.getBooleanExtra("allDay", false)) {
                mEvent.flags = mEvent.flags or FLAG_ALL_DAY
                binding.eventAllDay.isChecked = true
                toggleAllDay(true)
            }

            binding.eventTitle.setText(intent.getStringExtra("title"))
            binding.eventLocation.setText(intent.getStringExtra("eventLocation"))
            binding.eventDescription.setText(intent.getStringExtra("description"))
            if (binding.eventDescription.value.isNotEmpty()) {
                binding.eventDescription.movementMethod = LinkMovementMethod.getInstance()
            }
        } else {
            val startTS = intent.getLongExtra(NEW_EVENT_START_TS, 0L)
            val dateTime = Formatter.getDateTimeFromTS(startTS)
            mEventStartDateTime = dateTime

            val addMinutes = if (intent.getBooleanExtra(NEW_EVENT_SET_HOUR_DURATION, false)) {
                // if an event is created at 23:00 on the weekly view, make it end
                // on 23:59 by default to avoid spanning across multiple days
                if (mEventStartDateTime.hourOfDay == 23) 59 else 60
            } else {
                config.defaultDuration
            }
            mEventEndDateTime = mEventStartDateTime.plusMinutes(addMinutes)
        }
        mIsTaskMarked = intent.getBooleanExtra(NEW_TASK_MARKED, false)
        if (intent.getBooleanExtra(NEW_PENDING_EVENT, false) && config.workFeatures) {
            mIsUnscheduled = true
        }

        if (!mIsAllDayEvent) {
            // new events are all-day unless the time is changed by hand
            mEvent.flags = mEvent.flags or FLAG_ALL_DAY
            mIsAllDayEvent = true
            mEventEndDateTime = mEventStartDateTime
        }
        addDefValuesToNewEvent()
        checkAttendees()
        updateTaskUi()
    }

    private fun addDefValuesToNewEvent() {
        var newStartTS: Long
        var newEndTS: Long
        getStartEndTimes().apply {
            newStartTS = first
            newEndTS = second
        }

        mEvent.apply {
            startTS = newStartTS
            endTS = newEndTS
            reminder1Minutes = mReminder1Minutes
            reminder1Type = mReminder1Type
            reminder2Minutes = mReminder2Minutes
            reminder2Type = mReminder2Type
            reminder3Minutes = mReminder3Minutes
            reminder3Type = mReminder3Type
            status = mStatus
            calendarId = mCalendarId
        }
    }

    private fun checkAttendees() {
        ensureBackgroundThread {
            fillAvailableContacts()
            updateAttendees()
        }
    }

    private fun showReminder1Dialog() {
        showPickSecondsDialogHelper(mReminder1Minutes, showDuringDayOption = mIsAllDayEvent) {
            mReminder1Minutes = if (it == -1 || it == 0) it else it / 60
            checkReminderTexts()
        }
    }

    private fun showReminder2Dialog() {
        showPickSecondsDialogHelper(mReminder2Minutes, showDuringDayOption = mIsAllDayEvent) {
            mReminder2Minutes = if (it == -1 || it == 0) it else it / 60
            checkReminderTexts()
        }
    }

    private fun showReminder3Dialog() {
        showPickSecondsDialogHelper(mReminder3Minutes, showDuringDayOption = mIsAllDayEvent) {
            mReminder3Minutes = if (it == -1 || it == 0) it else it / 60
            checkReminderTexts()
        }
    }

    private fun showRepeatIntervalDialog() {
        showEventRepeatIntervalDialog(mRepeatInterval) {
            setRepeatInterval(it)
        }
    }

    private fun setRepeatInterval(interval: Int) {
        mRepeatInterval = interval
        updateRepetitionText()
        checkRepeatTexts(interval)

        when {
            mRepeatInterval.isXWeeklyRepetition() -> setRepeatRule(1 shl (mEventStartDateTime.dayOfWeek - 1))
            mRepeatInterval.isXMonthlyRepetition() -> setRepeatRule(REPEAT_SAME_DAY)
            mRepeatInterval.isXYearlyRepetition() -> setRepeatRule(REPEAT_SAME_DAY)
        }
    }

    private fun checkRepeatTexts(limit: Int) {
        binding.eventRepetitionLimitHolder.beGoneIf(limit == 0)
        checkRepetitionLimitText()

        binding.eventRepetitionRuleHolder.beVisibleIf(
            beVisible = mRepeatInterval.isXWeeklyRepetition()
                    || mRepeatInterval.isXMonthlyRepetition()
                    || mRepeatInterval.isXYearlyRepetition()
        )
        checkRepetitionRuleText()
    }

    private fun showRepetitionTypePicker() {
        hideKeyboard()
        RepeatLimitTypePickerDialog(this, mRepeatLimit, mEventStartDateTime.seconds()) {
            setRepeatLimit(it)
        }
    }

    private fun setRepeatLimit(limit: Long) {
        mRepeatLimit = limit
        checkRepetitionLimitText()
    }

    private fun checkRepetitionLimitText() {
        binding.eventRepetitionLimit.text = when {
            mRepeatLimit == 0L -> {
                binding.eventRepetitionLimitLabel.text = getString(R.string.repeat)
                resources.getString(R.string.forever)
            }

            mRepeatLimit > 0 -> {
                binding.eventRepetitionLimitLabel.text = getString(R.string.repeat_till)
                val repeatLimitDateTime = Formatter.getDateTimeFromTS(mRepeatLimit)
                Formatter.getFullDate(this, repeatLimitDateTime)
            }

            else -> {
                binding.eventRepetitionLimitLabel.text = getString(R.string.repeat)
                "${-mRepeatLimit} ${getString(R.string.times)}"
            }
        }
    }

    private fun showRepetitionRuleDialog() {
        hideKeyboard()
        when {
            mRepeatInterval.isXWeeklyRepetition() -> RepeatRuleWeeklyDialog(this, mRepeatRule) {
                setRepeatRule(it)
            }

            mRepeatInterval.isXMonthlyRepetition() -> {
                val items = getAvailableMonthlyRepetitionRules()
                RadioGroupDialog(this, items, mRepeatRule) {
                    setRepeatRule(it as Int)
                }
            }

            mRepeatInterval.isXYearlyRepetition() -> {
                val items = getAvailableYearlyRepetitionRules()
                RadioGroupDialog(this, items, mRepeatRule) {
                    setRepeatRule(it as Int)
                }
            }
        }
    }

    private fun getAvailableMonthlyRepetitionRules(): ArrayList<RadioItem> {
        val items = arrayListOf(
            RadioItem(
                id = REPEAT_SAME_DAY,
                title = getString(R.string.repeat_on_the_same_day_monthly)
            )
        )

        items.add(
            RadioItem(
                id = REPEAT_ORDER_WEEKDAY,
                title = getRepeatXthDayString(true, REPEAT_ORDER_WEEKDAY)
            )
        )
        if (isLastWeekDayOfMonth()) {
            items.add(
                RadioItem(
                    id = REPEAT_ORDER_WEEKDAY_USE_LAST,
                    title = getRepeatXthDayString(true, REPEAT_ORDER_WEEKDAY_USE_LAST)
                )
            )
        }

        if (isLastDayOfTheMonth()) {
            items.add(
                RadioItem(
                    id = REPEAT_LAST_DAY,
                    title = getString(R.string.repeat_on_the_last_day_monthly)
                )
            )
        }
        return items
    }

    private fun getAvailableYearlyRepetitionRules(): ArrayList<RadioItem> {
        val items = arrayListOf(
            RadioItem(
                id = REPEAT_SAME_DAY,
                title = getString(R.string.repeat_on_the_same_day_yearly)
            )
        )

        items.add(
            RadioItem(
                id = REPEAT_ORDER_WEEKDAY,
                title = getRepeatXthDayInMonthString(true, REPEAT_ORDER_WEEKDAY)
            )
        )
        if (isLastWeekDayOfMonth()) {
            items.add(
                RadioItem(
                    id = REPEAT_ORDER_WEEKDAY_USE_LAST,
                    title = getRepeatXthDayInMonthString(true, REPEAT_ORDER_WEEKDAY_USE_LAST)
                )
            )
        }

        return items
    }

    private fun isLastDayOfTheMonth() =
        mEventStartDateTime.dayOfMonth == mEventStartDateTime.dayOfMonth()
            .withMaximumValue().dayOfMonth

    private fun isLastWeekDayOfMonth() =
        mEventStartDateTime.monthOfYear != mEventStartDateTime.plusDays(7).monthOfYear

    private fun getRepeatXthDayString(includeBase: Boolean, repeatRule: Int): String {
        val dayOfWeek = mEventStartDateTime.dayOfWeek
        val base = getBaseString(dayOfWeek)
        val order = getOrderString(repeatRule)
        val dayString = getDayString(dayOfWeek)
        return if (includeBase) {
            "$base $order $dayString"
        } else {
            val everyString = getString(
                if (isMaleGender(mEventStartDateTime.dayOfWeek)) {
                    R.string.every_m
                } else {
                    R.string.every_f
                }
            )
            "$everyString $order $dayString"
        }
    }

    private fun getBaseString(day: Int): String {
        return getString(
            if (isMaleGender(day)) {
                R.string.repeat_every_m
            } else {
                R.string.repeat_every_f
            }
        )
    }

    private fun isMaleGender(day: Int) = day == 1 || day == 2 || day == 4 || day == 5

    private fun getOrderString(repeatRule: Int): String {
        val dayOfMonth = mEventStartDateTime.dayOfMonth
        var order = (dayOfMonth - 1) / 7 + 1
        if (isLastWeekDayOfMonth() && repeatRule == REPEAT_ORDER_WEEKDAY_USE_LAST) {
            order = -1
        }

        val isMale = isMaleGender(mEventStartDateTime.dayOfWeek)
        return getString(
            when (order) {
                1 -> if (isMale) R.string.first_m else R.string.first_f
                2 -> if (isMale) R.string.second_m else R.string.second_f
                3 -> if (isMale) R.string.third_m else R.string.third_f
                4 -> if (isMale) R.string.fourth_m else R.string.fourth_f
                5 -> if (isMale) R.string.fifth_m else R.string.fifth_f
                else -> if (isMale) R.string.last_m else R.string.last_f
            }
        )
    }

    private fun getDayString(day: Int): String {
        return getString(
            when (day) {
                1 -> R.string.monday_alt
                2 -> R.string.tuesday_alt
                3 -> R.string.wednesday_alt
                4 -> R.string.thursday_alt
                5 -> R.string.friday_alt
                6 -> R.string.saturday_alt
                else -> R.string.sunday_alt
            }
        )
    }

    private fun getRepeatXthDayInMonthString(includeBase: Boolean, repeatRule: Int): String {
        val weekDayString = getRepeatXthDayString(includeBase, repeatRule)
        val monthString = resources.getStringArray(
            org.fossify.commons.R.array.in_months
        )[mEventStartDateTime.monthOfYear - 1]
        return "$weekDayString $monthString"
    }

    private fun setRepeatRule(rule: Int) {
        mRepeatRule = rule
        checkRepetitionRuleText()
        if (rule == 0) {
            setRepeatInterval(0)
        }
    }

    private fun checkRepetitionRuleText() {
        when {
            mRepeatInterval.isXWeeklyRepetition() -> {
                binding.eventRepetitionRule.text = if (mRepeatRule == EVERY_DAY_BIT) {
                    getString(org.fossify.commons.R.string.every_day)
                } else {
                    getShortDaysFromBitmask(mRepeatRule)
                }
            }

            mRepeatInterval.isXMonthlyRepetition() -> {
                val repeatString = if (
                    mRepeatRule == REPEAT_ORDER_WEEKDAY_USE_LAST
                    || mRepeatRule == REPEAT_ORDER_WEEKDAY
                ) {
                    R.string.repeat
                } else {
                    R.string.repeat_on
                }

                binding.eventRepetitionRuleLabel.text = getString(repeatString)
                binding.eventRepetitionRule.text = getMonthlyRepetitionRuleText()
            }

            mRepeatInterval.isXYearlyRepetition() -> {
                val repeatString = if (
                    mRepeatRule == REPEAT_ORDER_WEEKDAY_USE_LAST
                    || mRepeatRule == REPEAT_ORDER_WEEKDAY
                ) {
                    R.string.repeat
                } else {
                    R.string.repeat_on
                }

                binding.eventRepetitionRuleLabel.text = getString(repeatString)
                binding.eventRepetitionRule.text = getYearlyRepetitionRuleText()
            }
        }
    }

    private fun getMonthlyRepetitionRuleText() = when (mRepeatRule) {
        REPEAT_SAME_DAY -> getString(R.string.the_same_day)
        REPEAT_LAST_DAY -> getString(R.string.the_last_day)
        else -> getRepeatXthDayString(false, mRepeatRule)
    }

    private fun getYearlyRepetitionRuleText() = when (mRepeatRule) {
        REPEAT_SAME_DAY -> getString(R.string.the_same_day)
        else -> getRepeatXthDayInMonthString(false, mRepeatRule)
    }

    private fun showCalendarDialog() {
        hideKeyboard()

        SelectCalendarDialog(
            activity = this,
            currCalendar = mCalendarId,
            showCalDAVCalendars = config.caldavSync,
            showNewCalendarOption = false,
            addLastUsedOneAsFirstOption = false,
            showOnlyWritable = true,
            showManageCalendars = true
        ) { calendar ->
            applyCalendarSelection(calendar)
        }
    }

    private fun applyCalendarSelection(calendar: CalendarEntity) {
        mWasCalendarChanged = true
        mCalendarId = calendar.id!!

        if (calendar.caldavCalendarId == 0) {
            mEventCalendarId = STORED_LOCALLY_ONLY
            config.lastUsedLocalCalendarId = mCalendarId
            config.lastUsedCaldavCalendarId = STORED_LOCALLY_ONLY
        } else {
            mEventCalendarId = calendar.caldavCalendarId
            config.lastUsedCaldavCalendarId = calendar.caldavCalendarId
        }

        updateCalendarInfo(calendar)
        updateReminderTypeImages()
        updateCalDAVVisibility()
        updateAvailabilityText()
        updateStatusText()
        updateAccessLevelText()
    }

    private fun showEventColorDialog() {
        hideKeyboard()
        ensureBackgroundThread {
            showCustomEventColorDialog()
        }
    }

    private fun showCustomEventColorDialog() {
        val calendar = calendarsDB.getCalendarWithId(mCalendarId)!!
        val currentColor = if (mEventColor == 0) {
            calendar.color
        } else {
            mEventColor
        }

        runOnUiThread {
            org.fossify.calendar.helpers.EventPalette.showPicker(this, mEventColor) { newColor ->
                gotNewEventColor(newColor, currentColor, calendar.color)
            }
        }
    }

    private fun gotNewEventColor(newColor: Int, currentColor: Int, defaultColor: Int) {
        if (newColor != currentColor) {
            mEventColor = newColor
            updateEventColorInfo(defaultColor = defaultColor)
        }
    }

    private fun checkReminderTexts() {
        updateReminder1Text()
        updateReminder2Text()
        updateReminder3Text()
        updateReminderTypeImages()
    }

    private fun updateReminder1Text() {
        binding.eventReminder1.text = getFormattedMinutes(mReminder1Minutes)
    }

    private fun updateReminder2Text() {
        binding.eventReminder2.apply {
            beGoneIf(isGone() && mReminder1Minutes == REMINDER_OFF)
            if (mReminder2Minutes == REMINDER_OFF) {
                text = resources.getString(R.string.add_another_reminder)
                alpha = 0.4f
            } else {
                text = getFormattedMinutes(mReminder2Minutes)
                alpha = 1f
            }
        }
    }

    private fun updateReminder3Text() {
        binding.eventReminder3.apply {
            beGoneIf(
                isGone() && (mReminder2Minutes == REMINDER_OFF || mReminder1Minutes == REMINDER_OFF)
            )
            if (mReminder3Minutes == REMINDER_OFF) {
                text = resources.getString(R.string.add_another_reminder)
                alpha = 0.4f
            } else {
                text = getFormattedMinutes(mReminder3Minutes)
                alpha = 1f
            }
        }
    }

    private fun showReminderTypePicker(currentValue: Int, callback: (Int) -> Unit) {
        val items = arrayListOf(
            RadioItem(REMINDER_NOTIFICATION, getString(org.fossify.commons.R.string.notification)),
            RadioItem(REMINDER_EMAIL, getString(org.fossify.commons.R.string.email))
        )
        RadioGroupDialog(this, items, currentValue) {
            callback(it as Int)
        }
    }

    private fun showAccessLevelPicker(currentValue: Int, callback: (Int) -> Unit) {
        val items = arrayListOf(
            RadioItem(Events.ACCESS_PUBLIC, getString(R.string.access_level_public)),
            RadioItem(Events.ACCESS_CONFIDENTIAL, getString(R.string.access_level_confidential)),
            RadioItem(Events.ACCESS_PRIVATE, getString(R.string.access_level_private))
        )

        val mappedCurrentValue = if (currentValue == Events.ACCESS_DEFAULT) {
            Events.ACCESS_PUBLIC
        } else {
            currentValue
        }

        RadioGroupDialog(this, items, mappedCurrentValue) {
            callback(it as Int)
        }
    }

    private fun showAvailabilityPicker(currentValue: Int, callback: (Int) -> Unit) {
        val items = arrayListOf(
            RadioItem(Attendees.AVAILABILITY_BUSY, getString(R.string.status_busy)),
            RadioItem(Attendees.AVAILABILITY_FREE, getString(R.string.status_free))
        )
        RadioGroupDialog(this, items, currentValue) {
            callback(it as Int)
        }
    }

    private fun showStatusPicker(currentValue: Int, callback: (Int) -> Unit) {
        val items = arrayListOf(
            RadioItem(Events.STATUS_TENTATIVE, getString(R.string.status_tentative)),
            RadioItem(Events.STATUS_CONFIRMED, getString(R.string.status_confirmed)),
            RadioItem(Events.STATUS_CANCELED, getString(R.string.status_canceled)),
        )
        RadioGroupDialog(this, items, currentValue) {
            callback(it as Int)
        }
    }

    private fun updateReminderTypeImages() {
        updateReminderTypeImage(
            view = binding.eventReminder1Type,
            reminder = Reminder(mReminder1Minutes, mReminder1Type)
        )
        updateReminderTypeImage(
            view = binding.eventReminder2Type,
            reminder = Reminder(mReminder2Minutes, mReminder2Type)
        )
        updateReminderTypeImage(
            view = binding.eventReminder3Type,
            reminder = Reminder(mReminder3Minutes, mReminder3Type)
        )
    }

    private fun updateCalDAVVisibility() {
        val isSyncedEvent = mEventCalendarId != STORED_LOCALLY_ONLY
        binding.eventAttendeesImage.beVisibleIf(isSyncedEvent)
        binding.eventAttendeesHolder.beVisibleIf(isSyncedEvent)
        binding.eventAttendeesDivider.beVisibleIf(isSyncedEvent)
        binding.eventAvailabilityDivider.beVisibleIf(isSyncedEvent)
        binding.eventAvailabilityImage.beVisibleIf(isSyncedEvent)
        binding.eventAvailability.beVisibleIf(isSyncedEvent)
        binding.eventAccessLevelImage.beVisibleIf(isSyncedEvent)
        binding.eventAccessLevelDivider.beVisibleIf(isSyncedEvent)
        binding.eventAccessLevel.beVisibleIf(isSyncedEvent)
    }

    private fun updateReminderTypeImage(view: ImageView, reminder: Reminder) {
        view.beVisibleIf(reminder.minutes != REMINDER_OFF && mEventCalendarId != STORED_LOCALLY_ONLY)
        val drawable = if (reminder.type == REMINDER_NOTIFICATION) {
            R.drawable.ic_bell_outline_vector
        } else {
            R.drawable.ic_mail_outline_vector
        }

        val icon = resources.getColoredDrawableWithColor(drawable, getProperTextColor())
        view.setImageDrawable(icon)
    }

    private fun updateAvailabilityText() {
        binding.eventAvailability.text = if (mAvailability == Attendees.AVAILABILITY_FREE) {
            getString(R.string.status_free)
        } else {
            getString(R.string.status_busy)
        }
    }

    private fun updateStatusText() {
        when (mStatus) {
            Events.STATUS_CONFIRMED -> binding.eventStatus.text =
                getString(R.string.status_confirmed)

            Events.STATUS_TENTATIVE -> binding.eventStatus.text =
                getString(R.string.status_tentative)

            Events.STATUS_CANCELED -> binding.eventStatus.text = getString(R.string.status_canceled)
        }
    }

    private fun updateAccessLevelText() {
        when (mAccessLevel) {
            Events.ACCESS_PRIVATE -> binding.eventAccessLevel.text =
                getString(R.string.access_level_private)

            Events.ACCESS_CONFIDENTIAL -> binding.eventAccessLevel.text =
                getString(R.string.access_level_confidential)

            else -> binding.eventAccessLevel.text = getString(R.string.access_level_public)
        }
    }

    private fun updateRepetitionText() {
        binding.eventRepetition.text = getRepetitionText(mRepeatInterval)
    }

    private fun updateCalendar() {
        ensureBackgroundThread {
            val calendar =
                calendarsDB.getCalendarWithId(mCalendarId) ?: return@ensureBackgroundThread
            runOnUiThread {
                updateCalendarInfo(calendar)
                updateReminderTypeImages()
                updateCalDAVVisibility()
            }
        }
    }

    private fun updateCalendarInfo(calendar: CalendarEntity) = binding.apply {
        val isCaldav = calendar.caldavCalendarId != 0
        mEventCalendarId = if (isCaldav) calendar.caldavCalendarId else STORED_LOCALLY_ONLY

        eventCalendarTitle.text = if (isCaldav) {
            calendar.caldavDisplayName.ifEmpty { calendar.title }
        } else {
            calendar.title
        }

        eventCalendarSubtitle.beVisibleIf(!isCaldav || calendar.caldavEmail.isNotEmpty())
        if (isCaldav) {
            eventCalendarSubtitle.text = calendar.caldavEmail
        } else {
            eventCalendarSubtitle.text = getString(R.string.offline_never_synced)
        }

        val canCustomizeColors = true

        eventIconColor.beVisibleIf(canCustomizeColors)
        updateJuntsCheckbox(calendar)
        eventColorImage.beVisibleIf(canCustomizeColors)
        eventColorHolder.beVisibleIf(canCustomizeColors)
        eventColorDivider.beVisibleIf(canCustomizeColors)
        if (canCustomizeColors) {
            updateEventColorInfo(defaultColor = calendar.color)
        }
    }

    private fun updateEventColorInfo(defaultColor: Int) {
        val eventColor = if (mEventColor == 0) defaultColor else mEventColor
        updateConfirmButton(eventColor)
        binding.eventColor.setFillWithStroke(eventColor, getProperBackgroundColor())
    }

    private fun getEventColors(calendar: CalendarEntity): IntArray {
        return calDAVHelper.getAvailableCalDAVCalendarColors(
            calendar = calendar,
            colorType = Colors.TYPE_EVENT
        ).keys.toIntArray()
    }

    private fun resetTime() {
        if (mEventEndDateTime.isBefore(mEventStartDateTime) &&
            mEventStartDateTime.dayOfMonth() == mEventEndDateTime.dayOfMonth() &&
            mEventStartDateTime.monthOfYear() == mEventEndDateTime.monthOfYear()
        ) {
            mEventEndDateTime =
                mEventEndDateTime.withTime(
                    mEventStartDateTime.hourOfDay,
                    mEventStartDateTime.minuteOfHour,
                    mEventStartDateTime.secondOfMinute,
                    0
                )
            updateEndTimeText()
            checkStartEndValidity()
        }
    }

    private fun toggleAllDay(isAllDay: Boolean) {
        hideKeyboard()

        // when converting from all-day to timed for the first time,
        // set default start time and duration to avoid spanning into next day
        if (!isAllDay && mEvent.getIsAllDay() && !mConvertedFromOriginalAllDay) {
            val defaultStartTS =
                getNewEventTimestampFromCode(Formatter.getDayCodeFromDateTime(mEventStartDateTime))
            val defaultStartTime = Formatter.getDateTimeFromTS(defaultStartTS)
            val defaultDurationMinutes = config.defaultDuration
            val endTime = defaultStartTime.plusMinutes(defaultDurationMinutes)

            mEventStartDateTime = mEventStartDateTime.withTime(
                defaultStartTime.hourOfDay,
                defaultStartTime.minuteOfHour,
                0,
                0
            )
            mEventEndDateTime = mEventEndDateTime.withTime(
                endTime.hourOfDay,
                endTime.minuteOfHour,
                0,
                0
            )

            mConvertedFromOriginalAllDay = true
            updateStartTexts()
            updateEndTexts()
        }

        mIsAllDayEvent = isAllDay
        updateHeader()
        binding.eventStartTime.beGoneIf(isAllDay)
        binding.eventEndTime.beGoneIf(isAllDay)
        updateTimeZoneText()
        showOrHideTimeZone()
        resetTime()
    }

    private fun showOrHideTimeZone() {
        val allowChangingTimeZones = config.allowChangingTimeZones && !mIsAllDayEvent
        binding.eventTimeZoneDivider.beVisibleIf(allowChangingTimeZones)
        binding.eventTimeZoneImage.beVisibleIf(allowChangingTimeZones)
        binding.eventTimeZone.beVisibleIf(allowChangingTimeZones)
    }

    private fun shareEvent() {
        shareEvents(arrayListOf(mEvent.id!!))
    }

    private fun deleteEvent() {
        if (mEvent.id == null) {
            return
        }

        DeleteEventDialog(this, arrayListOf(mEvent.id!!), mEvent.repeatInterval > 0) {
            ensureBackgroundThread {
                when (it) {
                    DELETE_SELECTED_OCCURRENCE -> eventsHelper.deleteRepeatingEventOccurrence(
                        parentEventId = mEvent.id!!,
                        occurrenceTS = mEventOccurrenceTS,
                        addToCalDAV = true
                    )

                    DELETE_FUTURE_OCCURRENCES -> eventsHelper.addEventRepeatLimit(
                        eventId = mEvent.id!!,
                        occurrenceTS = mEventOccurrenceTS
                    )

                    DELETE_ALL_OCCURRENCES -> eventsHelper.deleteEvent(
                        id = mEvent.id!!,
                        deleteFromCalDAV = true
                    )
                }

                runOnUiThread {
                    hideKeyboard()
                    pushAndFinish()
                }
            }
        }
    }

    /** Closes the screen and, in the background, sends the change to the server (Tailscale on and off by itself). */
    private fun pushAndFinish() {
        val app = applicationContext
        org.fossify.calendar.helpers.RefreshBus.changed()
        ensureBackgroundThread { org.fossify.calendar.helpers.TailscaleSync.pushChanges(app) }
        runOnUiThread { finish() }
    }

    /** The screen closes at once; the writing goes on in the background. */
    private fun closeNow() {
        mDraftDisabled = true
        clearChecklistDraft()
        hideKeyboard()
        runOnUiThread { finish() }
    }

    private fun reportSaveError(e: Exception) {
        toast(R.string.save_failed)
        org.fossify.calendar.helpers.RefreshBus.changed()
    }

    private fun duplicateEvent() {
        // the activity has the singleTask launchMode to avoid some glitches,
        // so finish it before relaunching
        hideKeyboard()
        finish()
        Intent(this, EventActivity::class.java).apply {
            putExtra(EVENT_ID, mEvent.id)
            putExtra(EVENT_OCCURRENCE_TS, mEventOccurrenceTS)
            putExtra(IS_DUPLICATE_INTENT, true)
            startActivity(this)
        }
    }

    private fun saveCurrentEvent() {
        if (config.workFeatures && mProject != null && mProjectType == null) {
            toast(R.string.fs_type_required)
            showTypeDialog()
            return
        }

        if (config.wasAlarmWarningShown || (mReminder1Minutes == REMINDER_OFF && mReminder2Minutes == REMINDER_OFF && mReminder3Minutes == REMINDER_OFF)) {
            ensureBackgroundThread {
                saveEvent()
            }
        } else {
            ReminderWarningDialog(this) {
                config.wasAlarmWarningShown = true
                ensureBackgroundThread {
                    saveEvent()
                }
            }
        }
    }

    private fun saveEvent() {
        val newTitle = binding.eventTitle.value
        if (newTitle.isEmpty()) {
            toast(R.string.title_empty)
            runOnUiThread {
                binding.eventTitle.requestFocus()
            }
            return
        }

        var newStartTS: Long
        var newEndTS: Long
        getStartEndTimes().apply {
            newStartTS = first
            newEndTS = second
        }

        if (mIsUnscheduled) {
            // waiting to be scheduled: date 0 (1 January 1970) means "no date". It is saved in the chosen
            // calendar like any other event, so it is synced and survives reinstalling the app.
            newStartTS = DayIcons.PENDING_START_TS
            newEndTS = DayIcons.PENDING_END_TS
            mRepeatInterval = 0
        }

        if (newStartTS > newEndTS) {
            toast(R.string.end_before_start)
            return
        }

        val wasRepeatable = mEvent.repeatInterval > 0
        val oldSource = mEvent.source
        val newImportId = if (mEvent.id != null) {
            mEvent.importId
        } else {
            mPreImportId ?: generateImportId()
        }

        val selectedCalendar = calendarsDB.getCalendarWithId(mCalendarId) ?: run {
            runOnUiThread { toast(org.fossify.commons.R.string.unknown_error_occurred) }
            return
        }

        val selectedCaldavId = selectedCalendar.caldavCalendarId
        if (selectedCaldavId != 0) {
            val caldavCalendar =
                calDAVHelper.getCalDAVCalendars("", true).firstOrNull { it.id == selectedCaldavId }
            if (caldavCalendar == null || !caldavCalendar.canWrite()) {
                runOnUiThread { toast(R.string.insufficient_permissions) }
                return
            }
            config.lastUsedCaldavCalendarId = selectedCaldavId
        } else {
            config.lastUsedLocalCalendarId = mCalendarId
            config.lastUsedCaldavCalendarId = STORED_LOCALLY_ONLY
        }

        val newCalendarId = mCalendarId
        val newSource = if (selectedCaldavId == 0) {
            SOURCE_SIMPLE_CALENDAR
        } else {
            "$CALDAV-$selectedCaldavId"
        }
        mEventCalendarId = if (selectedCaldavId == 0) STORED_LOCALLY_ONLY else selectedCaldavId

        val reminders = getReminders()
        if (!binding.eventAllDay.isChecked) {
            if ((reminders.getOrNull(2)?.minutes ?: 0) < -1) reminders.removeAt(2)
            if ((reminders.getOrNull(1)?.minutes ?: 0) < -1) reminders.removeAt(1)
            if ((reminders.getOrNull(0)?.minutes ?: 0) < -1) reminders.removeAt(0)
        }

        if (mIsUnscheduled) {
            reminders.clear()
        }

        val reminder1 = reminders.getOrNull(0) ?: Reminder(REMINDER_OFF, REMINDER_NOTIFICATION)
        val reminder2 = reminders.getOrNull(1) ?: Reminder(REMINDER_OFF, REMINDER_NOTIFICATION)
        val reminder3 = reminders.getOrNull(2) ?: Reminder(REMINDER_OFF, REMINDER_NOTIFICATION)

        mReminder1Type =
            if (mEventCalendarId == STORED_LOCALLY_ONLY) REMINDER_NOTIFICATION else reminder1.type
        mReminder2Type =
            if (mEventCalendarId == STORED_LOCALLY_ONLY) REMINDER_NOTIFICATION else reminder2.type
        mReminder3Type =
            if (mEventCalendarId == STORED_LOCALLY_ONLY) REMINDER_NOTIFICATION else reminder3.type

        config.apply {
            if (usePreviousEventReminders) {
                lastEventReminderMinutes1 = reminder1.minutes
                lastEventReminderMinutes2 = reminder2.minutes
                lastEventReminderMinutes3 = reminder3.minutes
            }
        }

        mEvent.apply {
            startTS = newStartTS
            endTS = newEndTS
            title = newTitle
            description = FacturaScripts.withMarker(DayIcons.withIcon(binding.eventDescription.value, mDayIconKey, mIsUnscheduled, mEventColor, mIsTaskMarked, mTaskDone, mChecklist, mExtraMarkers), mProject, mProjectType, mFsExtras)
            reminder1Minutes = reminder1.minutes
            reminder2Minutes = reminder2.minutes
            reminder3Minutes = reminder3.minutes
            reminder1Type = mReminder1Type
            reminder2Type = mReminder2Type
            reminder3Type = mReminder3Type
            repeatInterval = mRepeatInterval
            importId = newImportId
            timeZone =
                if (mIsAllDayEvent || timeZone.isEmpty()) DateTimeZone.getDefault().id else timeZone
            flags = if (mIsUnscheduled) {
                mEvent.flags and FLAG_ALL_DAY.inv()
            } else {
                mEvent.flags.addBitIf(binding.eventAllDay.isChecked, FLAG_ALL_DAY)
            }
            repeatLimit = if (repeatInterval == 0) 0 else mRepeatLimit
            repeatRule = mRepeatRule
            attendees =
                if (mEventCalendarId == STORED_LOCALLY_ONLY) emptyList() else getAllAttendees(true)
            calendarId = newCalendarId
            lastUpdated = System.currentTimeMillis()
            source = newSource
            location = binding.eventLocation.value
            accessLevel = mAccessLevel
            availability = mAvailability
            status = mStatus
            color = mEventColor
        }

        val diaryProject = mProject
        if (diaryProject != null && !mIsUnscheduled && config.workFeatures) {
            val extras = mFsExtras
            // the date of the fact follows the registration date until it is changed by hand
            val entryDate = extras?.fecha?.ifEmpty { extras.freg }?.ifEmpty { null }
                ?: mEventStartDateTime.toString("yyyy-MM-dd")
            val entry = FacturaScripts.Entry(
                uid = mEvent.importId,
                projectId = diaryProject.id,
                date = entryDate,
                title = newTitle,
                text = DayIcons.strip(FacturaScripts.stripMarker(mEvent.description)),
                type = mProjectType ?: "altres",
                extras = extras
            )
            ensureBackgroundThread { FacturaScripts.push(this, entry) }
        }

        // recreate the event if it was moved in a different CalDAV calendar
        if (mEvent.id != null && oldSource != newSource && oldSource != SOURCE_IMPORTED_ICS) {
            // the database work stays off the main thread: the app must not freeze after pressing the check
            ensureBackgroundThread {
                try {
                    if (mRepeatInterval > 0 && wasRepeatable) {
                        eventsHelper.applyOriginalStartEndTimes(mEvent, mOriginalStartTS, mOriginalEndTS)
                    }
                    eventsHelper.deleteEvent(mEvent.id!!, true)
                    mEvent.id = null
                    runOnUiThread { storeOrAskPermission(wasRepeatable) }
                } catch (e: Exception) {
                    reportSaveError(e)
                }
            }
            return
        }

        storeOrAskPermission(wasRepeatable)
    }

    private fun storeOrAskPermission(wasRepeatable: Boolean) {
        if (mEvent.getReminders().isNotEmpty()) {
            handleNotificationPermission { granted ->
                if (granted) {
                    ensureBackgroundThread {
                        storeEvent(wasRepeatable)
                    }
                } else {
                    PermissionRequiredDialog(
                        activity = this,
                        textId = org.fossify.commons.R.string.allow_notifications_reminders,
                        positiveActionCallback = { openNotificationSettings() }
                    )
                }
            }
        } else {
            ensureBackgroundThread { storeEvent(wasRepeatable) }
        }
    }

    private fun storeEvent(wasRepeatable: Boolean) {
        if (mEvent.id == null) {
            closeNow()
            try {
                eventsHelper.insertEvent(mEvent, addToCalDAV = true, showToasts = true) {
                    if (DateTime.now().isAfter(mEventStartDateTime.millis)) {
                        if (
                            mEvent.repeatInterval == 0 && mEvent.getReminders()
                                .any { it.type == REMINDER_NOTIFICATION }
                        ) {
                            notifyEvent(mEvent)
                        }
                    }

                    pushAndFinish()
                }
            } catch (e: Exception) {
                reportSaveError(e)
            }
        } else {
            if (mRepeatInterval > 0 && wasRepeatable) {
                runOnUiThread {
                    showEditRepeatingEventDialog()
                }
            } else {
                closeNow()
                try {
                    eventsHelper.updateEvent(mEvent, updateAtCalDAV = true, showToasts = true) {
                        pushAndFinish()
                    }
                } catch (e: Exception) {
                    reportSaveError(e)
                }
            }
        }
    }

    private fun showEditRepeatingEventDialog() {
        EditRepeatingEventDialog(this) {
            hideKeyboard()
            if (it == null) {
                return@EditRepeatingEventDialog
            }
            when (it) {
                EDIT_SELECTED_OCCURRENCE -> {
                    ensureBackgroundThread {
                        eventsHelper.editSelectedOccurrence(
                        event = mEvent,
                        eventOccurrenceTS = mEventOccurrenceTS,
                        showToasts = true
                    ) {
                        pushAndFinish()
                    }
                    }
                }

                EDIT_FUTURE_OCCURRENCES -> {
                    ensureBackgroundThread {
                        eventsHelper.editFutureOccurrences(
                        event = mEvent,
                        eventOccurrenceTS = mEventOccurrenceTS,
                        showToasts = true
                    ) {
                        pushAndFinish()
                    }
                    }
                }

                EDIT_ALL_OCCURRENCES -> {
                    ensureBackgroundThread {
                        eventsHelper.editAllOccurrences(
                        event = mEvent,
                        originalStartTS = mOriginalStartTS,
                        originalEndTS = mOriginalEndTS,
                        showToasts = true
                    ) {
                        pushAndFinish()
                    }
                    }
                }
            }
        }
    }

    private fun updateStartTexts() {
        updateStartDateText()
        updateStartTimeText()
    }

    private fun updateStartDateText() {
        binding.eventStartDate.text = Formatter.getDate(this, mEventStartDateTime)
        checkStartEndValidity()
        updateHeader()
    }

    private fun updateStartTimeText() {
        binding.eventStartTime.text = Formatter.getTime(this, mEventStartDateTime)
        checkStartEndValidity()
        updateHeader()
    }

    private fun updateEndTexts() {
        updateEndDateText()
        updateEndTimeText()
    }

    private fun updateEndDateText() {
        binding.eventEndDate.text = Formatter.getDate(this, mEventEndDateTime)
        checkStartEndValidity()
        updateHeader()
    }

    private fun updateEndTimeText() {
        binding.eventEndTime.text = Formatter.getTime(this, mEventEndDateTime)
        checkStartEndValidity()
        updateHeader()
    }

    private fun updateTimeZoneText() {
        binding.eventTimeZone.text = mEvent.getTimeZoneString()
    }

    private fun checkStartEndValidity() {
        val textColor = if (mEventStartDateTime.isAfter(mEventEndDateTime)) {
            resources.getColor(R.color.red_text)
        } else {
            getProperTextColor()
        }

        binding.eventEndDate.setTextColor(textColor)
        binding.eventEndTime.setTextColor(textColor)
    }

    private fun showOnMap() {
        if (binding.eventLocation.value.isEmpty()) {
            toast(R.string.please_fill_location)
            return
        }

        val pattern = Pattern.compile(LAT_LON_PATTERN)
        val locationValue = binding.eventLocation.value
        val uri = if (pattern.matcher(locationValue).find()) {
            val delimiter = if (locationValue.contains(';')) ";" else ","
            val parts = locationValue.split(delimiter)
            val latitude = parts.first()
            val longitude = parts.last()
            "geo:$latitude,$longitude".toUri()
        } else {
            val location = Uri.encode(locationValue)
            "geo:0,0?q=$location".toUri()
        }

        val intent = Intent(Intent.ACTION_VIEW, uri)
        launchActivityIntent(intent)
    }

    private fun setupStartDate() {
        hideKeyboard()
        val datePicker = DatePickerDialog(
            this,
            getDatePickerDialogTheme(),
            startDateSetListener,
            mEventStartDateTime.year,
            mEventStartDateTime.monthOfYear - 1,
            mEventStartDateTime.dayOfMonth
        )

        datePicker.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        datePicker.show()
    }

    private fun setupStartTime() {
        hideKeyboard()
        if (isDynamicTheme()) {
            val timeFormat = if (config.use24HourFormat) {
                TimeFormat.CLOCK_24H
            } else {
                TimeFormat.CLOCK_12H
            }

            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(timeFormat)
                .setHour(mEventStartDateTime.hourOfDay)
                .setMinute(mEventStartDateTime.minuteOfHour)
                .setInputMode(INPUT_MODE_CLOCK)
                .build()

            timePicker.addOnPositiveButtonClickListener {
                timeSet(timePicker.hour, timePicker.minute, true)
            }

            timePicker.show(supportFragmentManager, "")
        } else {
            TimePickerDialog(
                this,
                getTimePickerDialogTheme(),
                startTimeSetListener,
                mEventStartDateTime.hourOfDay,
                mEventStartDateTime.minuteOfHour,
                config.use24HourFormat
            ).show()
        }
    }

    private fun setupEndDate() {
        hideKeyboard()
        val datePicker = DatePickerDialog(
            this,
            getDatePickerDialogTheme(),
            endDateSetListener,
            mEventEndDateTime.year,
            mEventEndDateTime.monthOfYear - 1,
            mEventEndDateTime.dayOfMonth
        )

        datePicker.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        datePicker.show()
    }

    private fun setupEndTime() {
        hideKeyboard()
        if (isDynamicTheme()) {
            val timeFormat = if (config.use24HourFormat) {
                TimeFormat.CLOCK_24H
            } else {
                TimeFormat.CLOCK_12H
            }

            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(timeFormat)
                .setHour(mEventEndDateTime.hourOfDay)
                .setMinute(mEventEndDateTime.minuteOfHour)
                .setInputMode(INPUT_MODE_CLOCK)
                .build()

            timePicker.addOnPositiveButtonClickListener {
                timeSet(timePicker.hour, timePicker.minute, false)
            }

            timePicker.show(supportFragmentManager, "")
        } else {
            TimePickerDialog(
                this,
                getTimePickerDialogTheme(),
                endTimeSetListener,
                mEventEndDateTime.hourOfDay,
                mEventEndDateTime.minuteOfHour,
                config.use24HourFormat
            ).show()
        }
    }

    private val startDateSetListener =
        DatePickerDialog.OnDateSetListener { _, year, monthOfYear, dayOfMonth ->
            dateSet(year, monthOfYear, dayOfMonth, true)
        }

    private val startTimeSetListener =
        TimePickerDialog.OnTimeSetListener { _, hourOfDay, minute ->
            timeSet(hourOfDay, minute, true)
        }

    private val endDateSetListener =
        DatePickerDialog.OnDateSetListener { _, year, monthOfYear, dayOfMonth ->
            dateSet(year, monthOfYear, dayOfMonth, false)
        }

    private val endTimeSetListener = TimePickerDialog.OnTimeSetListener { _, hourOfDay, minute ->
        timeSet(hourOfDay, minute, false)
    }

    private fun dateSet(year: Int, month: Int, day: Int, isStart: Boolean) {
        if (isStart) {
            val diff = mEventEndDateTime.seconds() - mEventStartDateTime.seconds()

            mEventStartDateTime = mEventStartDateTime.withDate(year, month + 1, day)
            updateStartDateText()
            checkRepeatRule()

            mEventEndDateTime = mEventStartDateTime.plusSeconds(diff.toInt())
            updateEndTexts()
        } else {
            mEventEndDateTime = mEventEndDateTime.withDate(year, month + 1, day)
            updateEndDateText()
        }
    }

    private fun timeSet(hours: Int, minutes: Int, isStart: Boolean) {
        try {
            if (isStart) {
                mEventStartDateTime =
                    mEventStartDateTime.withHourOfDay(hours).withMinuteOfHour(minutes)
                updateStartTimeText()

                // the end follows the start: the next hour, same minutes (it can be changed by hand afterwards)
                mEventEndDateTime = mEventStartDateTime.plusHours(1)
                updateEndTexts()
            } else {
                mEventEndDateTime = mEventEndDateTime.withHourOfDay(hours).withMinuteOfHour(minutes)
                updateEndTimeText()
            }
        } catch (e: Exception) {
            timeSet(hours + 1, minutes, isStart)
            return
        }
    }

    private fun setupTimeZone() {
        hideKeyboard()
        Intent(this, SelectTimeZoneActivity::class.java).apply {
            putExtra(CURRENT_TIME_ZONE, mEvent.getTimeZoneString())
            startActivityForResult(this, SELECT_TIME_ZONE_INTENT)
        }
    }

    private fun checkRepeatRule() {
        if (mRepeatInterval.isXWeeklyRepetition()) {
            val day = mRepeatRule
            if (
                day == MONDAY_BIT
                || day == TUESDAY_BIT
                || day == WEDNESDAY_BIT
                || day == THURSDAY_BIT
                || day == FRIDAY_BIT
                || day == SATURDAY_BIT
                || day == SUNDAY_BIT
            ) {
                setRepeatRule(1 shl (mEventStartDateTime.dayOfWeek - 1))
            }
        } else if (mRepeatInterval.isXMonthlyRepetition() || mRepeatInterval.isXYearlyRepetition()) {
            if (mRepeatRule == REPEAT_LAST_DAY && !isLastDayOfTheMonth()) {
                mRepeatRule = REPEAT_SAME_DAY
            }
            checkRepetitionRuleText()
        }
    }

    private fun fillAvailableContacts() {
        mAvailableContacts = getEmails()

        val names = getNames()
        mAvailableContacts.forEach {
            val contactId = it.contactId
            val contact = names.firstOrNull { it.contactId == contactId }
            val name = contact?.name
            if (name != null) {
                it.name = name
            }

            val photoUri = contact?.photoUri
            if (photoUri != null) {
                it.photoUri = photoUri
            }
        }
    }

    private fun updateAttendees() {
        val currentCalendar =
            calDAVHelper.getCalDAVCalendars("", true).firstOrNull { it.id == mEventCalendarId }
        mAttendees.forEach {
            it.isMe = it.email != "" && it.email == currentCalendar?.ownerName
        }

        mAttendees.sortWith(
            comparator = compareBy<Attendee> { it.isMe }
                .thenBy { it.status == Attendees.ATTENDEE_STATUS_ACCEPTED }
                .thenBy { it.status == Attendees.ATTENDEE_STATUS_DECLINED }
                .thenBy { it.status == Attendees.ATTENDEE_STATUS_TENTATIVE }
                .thenBy { it.status }
        )
        mAttendees.reverse()

        runOnUiThread {
            mAttendees.forEach {
                val attendee = it
                val deviceContact = mAvailableContacts.firstOrNull {
                    it.email.isNotEmpty() && it.email == attendee.email && it.photoUri.isNotEmpty()
                }
                if (deviceContact != null) {
                    attendee.photoUri = deviceContact.photoUri
                }
                addAttendee(attendee)
            }
            addAttendee()

            binding.apply {
                val imageHeight = eventRepetitionImage.height
                if (imageHeight > 0) {
                    eventAttendeesImage.layoutParams.height = imageHeight
                } else {
                    eventRepetitionImage.onGlobalLayout {
                        eventAttendeesImage.layoutParams.height = eventRepetitionImage.height
                    }
                }
            }
        }
    }

    private fun addAttendee(attendee: Attendee? = null) {
        val attendeeHolder =
            ItemAttendeeBinding.inflate(layoutInflater, binding.eventAttendeesHolder, false)
        val autoCompleteView = attendeeHolder.eventAttendee
        val selectedAttendeeDismiss = attendeeHolder.eventContactDismiss

        mAttendeeAutoCompleteViews.add(autoCompleteView)
        autoCompleteView.onTextChangeListener {
            if (mWasContactsPermissionChecked) {
                checkNewAttendeeField()
            } else {
                handlePermission(PERMISSION_READ_CONTACTS) {
                    checkNewAttendeeField()
                    mWasContactsPermissionChecked = true
                }
            }
        }

        binding.eventAttendeesHolder.addView(attendeeHolder.root)

        val textColor = getProperTextColor()
        val backgroundColor = getProperBackgroundColor()
        val primaryColor = getProperPrimaryColor()
        autoCompleteView.setColors(textColor, primaryColor, backgroundColor)
        attendeeHolder.eventContactName.setColors(textColor, primaryColor, backgroundColor)
        attendeeHolder.eventContactMeStatus.setColors(textColor, primaryColor, backgroundColor)
        selectedAttendeeDismiss.applyColorFilter(textColor)

        selectedAttendeeDismiss.setOnClickListener {
            attendeeHolder.root.beGone()
            mSelectedContacts =
                mSelectedContacts.filter { it.toString() != selectedAttendeeDismiss.tag }
                    .toMutableList() as ArrayList<Attendee>
        }

        val adapter = AutoCompleteTextViewAdapter(this, mAvailableContacts)
        autoCompleteView.setAdapter(adapter)
        autoCompleteView.imeOptions = EditorInfo.IME_ACTION_NEXT
        autoCompleteView.setOnItemClickListener { _, _, position, _ ->
            val currAttendees = (autoCompleteView.adapter as AutoCompleteTextViewAdapter).resultList
            val selectedAttendee = currAttendees[position]
            addSelectedAttendee(selectedAttendee, autoCompleteView, attendeeHolder)
        }

        if (attendee != null) {
            addSelectedAttendee(attendee, autoCompleteView, attendeeHolder)
        }
    }

    private fun addSelectedAttendee(
        attendee: Attendee,
        autoCompleteView: MyAutoCompleteTextView,
        attendeeHolder: ItemAttendeeBinding,
    ) {
        mSelectedContacts.add(attendee)

        autoCompleteView.beGone()
        autoCompleteView.focusSearch(View.FOCUS_DOWN)?.requestFocus()

        attendeeHolder.apply {
            eventContactAttendee.beVisible()

            val attendeeStatusBackground =
                resources.getDrawable(R.drawable.attendee_status_circular_background)
            (attendeeStatusBackground as LayerDrawable).findDrawableByLayerId(
                R.id.attendee_status_circular_background
            ).applyColorFilter(getProperBackgroundColor())
            eventContactStatusImage.apply {
                background = attendeeStatusBackground
                setImageDrawable(getAttendeeStatusImage(attendee))
                beVisibleIf(attendee.showStatusImage())
            }

            eventContactName.text =
                if (attendee.isMe) getString(R.string.my_status) else attendee.getPublicName()
            if (attendee.isMe) {
                (eventContactName.layoutParams as RelativeLayout.LayoutParams).addRule(
                    RelativeLayout.START_OF,
                    eventContactMeStatus.id
                )
            }

            val placeholder = SimpleContactsHelper(this@EventActivity)
                .getContactLetterIcon(eventContactName.value)
                .toDrawable(resources)
            eventContactImage.apply {
                attendee.updateImage(this@EventActivity, this, placeholder)
                beVisible()
            }

            eventContactDismiss.apply {
                tag = attendee.toString()
                beGoneIf(attendee.isMe)
            }

            if (attendee.isMe) {
                updateAttendeeMe(this, attendee)
            }

            eventContactMeStatus.beVisibleIf(attendee.isMe)

            if (attendee.isMe) {
                eventContactAttendee.setOnClickListener {
                    val items = arrayListOf(
                        RadioItem(Attendees.ATTENDEE_STATUS_ACCEPTED, getString(R.string.going)),
                        RadioItem(
                            id = Attendees.ATTENDEE_STATUS_DECLINED,
                            title = getString(R.string.not_going)
                        ),
                        RadioItem(
                            id = Attendees.ATTENDEE_STATUS_TENTATIVE,
                            title = getString(R.string.maybe_going)
                        )
                    )

                    RadioGroupDialog(this@EventActivity, items, attendee.status) {
                        attendee.status = it as Int
                        updateAttendeeMe(this, attendee)
                    }
                }
            }
        }
    }

    private fun getAttendeeStatusImage(attendee: Attendee): Drawable {
        return resources.getDrawable(
            when (attendee.status) {
                Attendees.ATTENDEE_STATUS_ACCEPTED -> R.drawable.ic_check_green
                Attendees.ATTENDEE_STATUS_DECLINED -> R.drawable.ic_cross_red
                else -> R.drawable.ic_question_yellow
            }
        )
    }

    private fun updateAttendeeMe(holder: ItemAttendeeBinding, attendee: Attendee) {
        holder.apply {
            eventContactMeStatus.text = getString(
                when (attendee.status) {
                    Attendees.ATTENDEE_STATUS_ACCEPTED -> R.string.going
                    Attendees.ATTENDEE_STATUS_DECLINED -> R.string.not_going
                    Attendees.ATTENDEE_STATUS_TENTATIVE -> R.string.maybe_going
                    else -> R.string.invited
                }
            )

            eventContactStatusImage.apply {
                beVisibleIf(attendee.showStatusImage())
                setImageDrawable(getAttendeeStatusImage(attendee))
            }

            mAttendees.firstOrNull { it.isMe }?.status = attendee.status
        }
    }

    private fun checkNewAttendeeField() {
        if (mAttendeeAutoCompleteViews.none { it.isVisible() && it.value.isEmpty() }) {
            addAttendee()
        }
    }

    private fun getAllAttendees(isSavingEvent: Boolean): ArrayList<Attendee> {
        var attendees = ArrayList<Attendee>()
        mSelectedContacts.forEach {
            attendees.add(it)
        }

        val customEmails = mAttendeeAutoCompleteViews
            .filter { it.isVisible() }
            .map { it.value }
            .filter { it.isNotEmpty() }
            .toMutableList() as ArrayList<String>
        customEmails.mapTo(attendees) {
            Attendee(
                contactId = 0,
                name = "",
                email = it,
                status = Attendees.ATTENDEE_STATUS_INVITED,
                photoUri = "",
                isMe = false,
                relationship = Attendees.RELATIONSHIP_NONE
            )
        }
        attendees = attendees.distinctBy { it.email }.toMutableList() as ArrayList<Attendee>

        if (mEvent.id == null && isSavingEvent && attendees.isNotEmpty()) {
            val currentCalendar =
                calDAVHelper.getCalDAVCalendars("", true).firstOrNull { it.id == mEventCalendarId }
            val organizerEmail = currentCalendar?.ownerName
            val organizer = mAvailableContacts.firstOrNull { it.email.equals(organizerEmail, true) }
            attendees = attendees
                .filter { !it.email.equals(organizerEmail, true) }
                .toMutableList() as ArrayList<Attendee>
            if (organizer != null) {
                organizer.status = Attendees.ATTENDEE_STATUS_ACCEPTED
                organizer.relationship = Attendees.RELATIONSHIP_ORGANIZER
                attendees.add(organizer)
            } else if (!organizerEmail.isNullOrBlank()) {
                attendees.add(
                    Attendee(
                        contactId = 0,
                        name = "",
                        email = organizerEmail,
                        status = Attendees.ATTENDEE_STATUS_ACCEPTED,
                        photoUri = "",
                        isMe = true,
                        relationship = Attendees.RELATIONSHIP_ORGANIZER
                    )
                )
            }
        }

        return attendees
    }

    private fun getNames(): List<Attendee> {
        val contacts = ArrayList<Attendee>()
        val uri = Data.CONTENT_URI
        val projection = arrayOf(
            Data.CONTACT_ID,
            StructuredName.PREFIX,
            StructuredName.GIVEN_NAME,
            StructuredName.MIDDLE_NAME,
            StructuredName.FAMILY_NAME,
            StructuredName.SUFFIX,
            StructuredName.PHOTO_THUMBNAIL_URI
        )

        val selection = "${Data.MIMETYPE} = ?"
        val selectionArgs = arrayOf(StructuredName.CONTENT_ITEM_TYPE)

        queryCursor(uri, projection, selection, selectionArgs) { cursor ->
            val id = cursor.getIntValue(Data.CONTACT_ID)
            val prefix = cursor.getStringValue(StructuredName.PREFIX) ?: ""
            val firstName = cursor.getStringValue(StructuredName.GIVEN_NAME) ?: ""
            val middleName = cursor.getStringValue(StructuredName.MIDDLE_NAME) ?: ""
            val surname = cursor.getStringValue(StructuredName.FAMILY_NAME) ?: ""
            val suffix = cursor.getStringValue(StructuredName.SUFFIX) ?: ""
            val photoUri = cursor.getStringValue(StructuredName.PHOTO_THUMBNAIL_URI) ?: ""

            val names = arrayListOf(prefix, firstName, middleName, surname, suffix).filter {
                it.trim().isNotEmpty()
            }
            val fullName = TextUtils.join(" ", names).trim()
            if (fullName.isNotEmpty() || photoUri.isNotEmpty()) {
                contacts.add(
                    Attendee(
                        contactId = id,
                        name = fullName,
                        email = "",
                        status = Attendees.ATTENDEE_STATUS_NONE,
                        photoUri = photoUri,
                        isMe = false,
                        relationship = Attendees.RELATIONSHIP_NONE
                    )
                )
            }
        }
        return contacts
    }

    private fun getEmails(): ArrayList<Attendee> {
        val contacts = ArrayList<Attendee>()
        val uri = CommonDataKinds.Email.CONTENT_URI
        val projection = arrayOf(
            Data.CONTACT_ID,
            CommonDataKinds.Email.DATA
        )

        queryCursor(uri, projection) { cursor ->
            val id = cursor.getIntValue(Data.CONTACT_ID)
            val email = cursor.getStringValue(CommonDataKinds.Email.DATA) ?: return@queryCursor
            contacts.add(
                Attendee(
                    contactId = id,
                    name = "",
                    email = email,
                    status = Attendees.ATTENDEE_STATUS_NONE,
                    photoUri = "",
                    isMe = false,
                    relationship = Attendees.RELATIONSHIP_NONE
                )
            )
        }

        return contacts
    }

    private fun updateIconColors() = binding.apply {
        eventShowOnMap.applyColorFilter(getProperPrimaryColor())
        val textColor = getProperTextColor()
        arrayOf(
            eventTimeImage,
            eventTimeZoneImage,
            eventRepetitionImage,
            eventReminderImage,
            eventCalendarImage,
            eventReminder1Type,
            eventReminder2Type,
            eventReminder3Type,
            eventAttendeesImage,
            eventStatusImage,
            eventAccessLevelImage,
            eventAvailabilityImage,
            eventColorImage,
            eventIconTime,
            eventIconReminder,
            eventIconColor
        ).forEach {
            it.applyColorFilter(textColor)
        }
    }

    // ---- simplified event screen: header, icon row, "Junts" checkbox and date/time popup ----

    private var mIsUnscheduled = false
    private var mIsTaskMarked = false
    private var mFsExtras: FacturaScripts.Extras? = null
    private var mProject: FacturaScripts.Project? = null
    private var mProjectType: String? = null
    private var mDayIconKey: String? = null

    // hidden marker lines of other tools (Metges...): not shown in the text, kept when the event is saved
    private var mExtraMarkers = ""
    private var mPreImportId: String? = null
    private val ATTACH_REQUEST = 7311
    private var mDateTimeRefresh: (() -> Unit)? = null
    private var mCalendarBeforeJunts: CalendarEntity? = null

    private fun setupNewHeader() = binding.apply {
        eventIconTime.setOnClickListener { showDateTimeDialog() }
        eventHeaderTime.setOnClickListener { showDateTimeDialog() }
        eventHeaderDate.setOnClickListener { showDateTimeDialog() }
        eventTimeRow.setOnClickListener { showDateTimeDialog() }
        eventIconReminder.setOnClickListener { eventReminder1.performClick() }
        eventIconCalendar.setOnClickListener { showCalendarDialog() }
        eventIconColor.setOnClickListener { showEventColorDialog() }
        eventIconProject.setOnClickListener { showProjectDialog() }
        eventProject.setOnClickListener { showProjectDialog() }
        eventProjectType.setOnClickListener { showTypeDialog() }
        eventFsDetails.setOnClickListener { showEntryDetailsDialog() }
        eventIconAttach.setOnClickListener { showAttachmentsDialog() }
        eventIconDay.setOnClickListener { showDayIconDialog() }
        eventConfirmFab.setOnClickListener { saveCurrentEvent() }
        val textColor = getProperTextColor()
        eventHeaderDate.setTextColor(textColor)
        eventHeaderTime.setTextColor(textColor)
        eventIconDivider.setBackgroundColor(textColor)
        updateHeader()
        updateProjectRow()
        updateDayIcon()
        updateAttachIcon()
    }

    private fun updateHeader() {
        if (!::mEventStartDateTime.isInitialized || !::mEventEndDateTime.isInitialized) {
            return
        }

        if (mIsUnscheduled) {
            binding.eventHeaderDate.text = getString(R.string.no_date)
            binding.eventHeaderTime.text = ""
            mDateTimeRefresh?.invoke()
            return
        }

        val pattern = org.joda.time.format.DateTimeFormat.forPattern("EEEE, d MMMM")
            .withLocale(java.util.Locale.getDefault())
        binding.eventHeaderDate.text = pattern.print(mEventStartDateTime)
            .replaceFirstChar { it.uppercase() }
        binding.eventHeaderTime.text = if (binding.eventAllDay.isChecked) {
            getString(R.string.all_day)
        } else {
            "${Formatter.getTime(this, mEventStartDateTime)} – ${Formatter.getTime(this, mEventEndDateTime)}"
        }
        mDateTimeRefresh?.invoke()
    }

    private fun showDateTimeDialog() {
        hideKeyboard()
        val view = layoutInflater.inflate(R.layout.dialog_event_datetime, null)
        val allDay = view.findViewById<org.fossify.commons.views.MyMaterialSwitch>(R.id.dt_all_day)
        val startDate = view.findViewById<android.widget.TextView>(R.id.dt_start_date)
        val startTime = view.findViewById<android.widget.TextView>(R.id.dt_start_time)
        val endDate = view.findViewById<android.widget.TextView>(R.id.dt_end_date)
        val endTime = view.findViewById<android.widget.TextView>(R.id.dt_end_time)
        val timeZone = view.findViewById<android.widget.TextView>(R.id.dt_time_zone)
        val unscheduled = view.findViewById<org.fossify.commons.views.MyMaterialSwitch>(R.id.dt_unscheduled)
        val untilAdd = view.findViewById<android.widget.TextView>(R.id.dt_until_add)
        val untilRemove = view.findViewById<android.widget.TextView>(R.id.dt_until_remove)
        val startRow = view.findViewById<android.view.View>(R.id.dt_start_row)
        val endRow = view.findViewById<android.view.View>(R.id.dt_end_row)
        // all-day events: one date; a second date ("Fins al…") only when the person asks for it
        var untilShown = mEventStartDateTime.toLocalDate() != mEventEndDateTime.toLocalDate()
        val dialogTextColor = getProperTextColor()
        listOf<android.widget.TextView>(
            allDay, unscheduled, startDate, startTime, endDate, endTime, timeZone, untilAdd, untilRemove,
            view.findViewById(R.id.dt_start_label), view.findViewById(R.id.dt_end_label)
        ).forEach { it.setTextColor(dialogTextColor) }
        view.findViewById<android.widget.ImageView>(R.id.dt_clock).applyColorFilter(dialogTextColor)
        val rowsToHide = listOf<android.view.View>(allDay)

        val savedUnscheduled = mIsUnscheduled
        val savedStart = mEventStartDateTime
        val savedEnd = mEventEndDateTime
        val savedAllDay = binding.eventAllDay.isChecked

        val allDayListener = android.widget.CompoundButton.OnCheckedChangeListener { _, isChecked ->
            binding.eventAllDay.isChecked = isChecked
        }

        val refresh: () -> Unit = {
            startDate.text = Formatter.getDate(this, mEventStartDateTime)
            startTime.text = Formatter.getTime(this, mEventStartDateTime)
            endDate.text = Formatter.getDate(this, mEventEndDateTime)
            endTime.text = Formatter.getTime(this, mEventEndDateTime)
            val isAllDay = binding.eventAllDay.isChecked
            // all-day: only the date(s), no times
            startTime.beGoneIf(isAllDay)
            endTime.beGoneIf(isAllDay)
            startRow.beGoneIf(mIsUnscheduled)
            endRow.beGoneIf(mIsUnscheduled || (isAllDay && !untilShown))
            untilAdd.beVisibleIf(isAllDay && !untilShown && !mIsUnscheduled)
            untilRemove.beVisibleIf(isAllDay && untilShown && !mIsUnscheduled)
            timeZone.text = mEvent.getTimeZoneString()
            timeZone.beVisibleIf(config.allowChangingTimeZones && !isAllDay && !mIsUnscheduled)
            rowsToHide.forEach { it.beGoneIf(mIsUnscheduled) }
            if (allDay.isChecked != isAllDay) {
                allDay.setOnCheckedChangeListener(null)
                allDay.isChecked = isAllDay
                allDay.setOnCheckedChangeListener(allDayListener)
            }
        }

        unscheduled.beVisibleIf(config.workFeatures && mIsNewOrUnscheduledEditable())
        unscheduled.isChecked = mIsUnscheduled
        unscheduled.setOnCheckedChangeListener { _, isChecked ->
            mIsUnscheduled = isChecked
            updateHeader()
        }

        allDay.isChecked = savedAllDay
        allDay.setOnCheckedChangeListener(allDayListener)
        startDate.setOnClickListener { setupStartDate() }
        startTime.setOnClickListener { setupStartTime() }
        endDate.setOnClickListener { setupEndDate() }
        endTime.setOnClickListener { setupEndTime() }
        untilAdd.setOnClickListener {
            untilShown = true
            if (!mEventEndDateTime.toLocalDate().isAfter(mEventStartDateTime.toLocalDate())) {
                mEventEndDateTime = mEventStartDateTime.plusDays(1)
                updateEndTexts()
                updateHeader()
            }
            refresh()
            setupEndDate()
        }
        untilRemove.setOnClickListener {
            untilShown = false
            mEventEndDateTime = mEventEndDateTime.withDate(
                mEventStartDateTime.year, mEventStartDateTime.monthOfYear, mEventStartDateTime.dayOfMonth
            )
            updateEndTexts()
            updateHeader()
            refresh()
        }
        timeZone.setOnClickListener { setupTimeZone() }

        mDateTimeRefresh = refresh
        refresh()

        getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .setOnDismissListener { mDateTimeRefresh = null }
            .apply {
                setupDialogStuff(
                    view = view,
                    dialog = this
                ) { alertDialog ->
                    alertDialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                        mDateTimeRefresh = null
                        mIsUnscheduled = savedUnscheduled
                        if (binding.eventAllDay.isChecked != savedAllDay) {
                            binding.eventAllDay.isChecked = savedAllDay
                        }
                        mEventStartDateTime = savedStart
                        mEventEndDateTime = savedEnd
                        updateStartTexts()
                        updateEndTexts()
                        updateHeader()
                        alertDialog.dismiss()
                    }
                }
            }
    }

    // the "no date" switch is for events that are new or already without a date
    private fun mIsNewOrUnscheduledEditable() = mIsNewEvent || mIsUnscheduled || mEvent.startTS == 0L || DayIcons.isPending(mEvent.description)

    private fun updateProjectRow() {
        val primary = getProperPrimaryColor()
        val textColor = getProperTextColor()
        binding.eventProjectRow.beVisibleIf(config.workFeatures)
        binding.eventIconProject.applyColorFilter(if (mProject != null) primary else textColor)
        val name = mProject?.label()
        binding.eventFsDetails.beVisibleIf(config.workFeatures && name != null)
        binding.eventFsDetails.text = fsDetailsSummary()
        binding.eventFsDetails.setTextColor(if (mFsExtras != null) primary else textColor.adjustAlpha(0.55f))
        binding.eventProject.text = name ?: getString(R.string.fs_no_project)
        binding.eventProject.setTextColor(if (name != null) textColor else textColor.adjustAlpha(0.55f))

        val typeLabel = FacturaScripts.typeLabelRes(mProjectType)?.let { getString(it) }
        binding.eventProjectType.beVisibleIf(config.workFeatures && name != null)
        binding.eventProjectType.text = typeLabel ?: getString(R.string.fs_type)
        binding.eventProjectType.setTextColor(if (typeLabel != null) primary else textColor.adjustAlpha(0.55f))
    }

    private fun showTypeDialog() {
        hideKeyboard()
        val names = FacturaScripts.TYPES.map { getString(it.second) as CharSequence }
        showItemsDialog(titleId = R.string.fs_type, items = names) { which ->
            mProjectType = FacturaScripts.TYPES[which].first
            updateProjectRow()
        }
    }

    private fun updateDayIcon() {
        val icon = DayIcons.byKey(mDayIconKey)
        binding.eventIconDay.setImageResource(icon?.drawable ?: R.drawable.ic_icon_pick)
        binding.eventIconDay.applyColorFilter(if (icon != null) getProperPrimaryColor() else getProperTextColor())
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun showDayIconDialog() {
        hideKeyboard()
        val textColor = getProperTextColor()
        val primary = getProperPrimaryColor()
        val grid = android.widget.GridLayout(this).apply {
            columnCount = 4
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }

        var dialog: androidx.appcompat.app.AlertDialog? = null
        val add = { drawable: Int, key: String?, label: Int ->
            val view = android.widget.ImageView(this).apply {
                setImageResource(drawable)
                applyColorFilter(if (key == mDayIconKey) primary else textColor)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                contentDescription = getString(label)
                background = obtainStyledAttributes(intArrayOf(android.R.attr.selectableItemBackgroundBorderless)).let {
                    val d = it.getDrawable(0)
                    it.recycle()
                    d
                }
                layoutParams = android.widget.GridLayout.LayoutParams().apply {
                    width = dp(64)
                    height = dp(64)
                }
                setOnClickListener {
                    mDayIconKey = key
                    updateDayIcon()
                    dialog?.dismiss()
                }
            }
            grid.addView(view)
        }

        DayIcons.all.forEach { add(it.drawable, it.key, it.labelRes) }
        add(R.drawable.ic_icon_clear, null, R.string.no_icon)

        getAlertDialogBuilder().apply {
            setupDialogStuff(view = grid, dialog = this, titleId = R.string.day_icon) { alertDialog ->
                dialog = alertDialog
            }
        }
    }

    // ---- attachments: references to files chosen with the system file picker (local only) ----

    private fun attachmentKey(): String {
        if (mEvent.id != null && mEvent.importId.isNotEmpty()) {
            return mEvent.importId
        }

        if (mPreImportId == null) {
            mPreImportId = mEvent.importId.ifEmpty { generateImportId() }
        }

        return mPreImportId!!
    }

    private fun updateAttachIcon() {
        if (!::mEvent.isInitialized) {
            return
        }

        val key = if (mEvent.id != null && mEvent.importId.isNotEmpty()) mEvent.importId else mPreImportId
        val has = key != null && AttachmentStore.list(config, key).isNotEmpty()
        binding.eventIconAttach.applyColorFilter(if (has) getProperPrimaryColor() else getProperTextColor())
    }

    private fun showAttachmentsDialog() {
        hideKeyboard()
        val key = attachmentKey()
        val textColor = getProperTextColor()
        val holder = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        var dialog: androidx.appcompat.app.AlertDialog? = null
        lateinit var refresh: () -> Unit
        refresh = {
            holder.removeAllViews()
            val addButton = android.widget.TextView(this).apply {
                text = getString(R.string.attach_file)
                setTextColor(getProperPrimaryColor())
                textSize = 18f
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                    }
                    try {
                        startActivityForResult(intent, ATTACH_REQUEST)
                        dialog?.dismiss()
                    } catch (e: Exception) {
                        toast(org.fossify.commons.R.string.unknown_error_occurred)
                    }
                }
            }
            holder.addView(addButton)

            val items = AttachmentStore.list(config, key)
            if (items.isEmpty()) {
                holder.addView(android.widget.TextView(this).apply {
                    text = getString(R.string.no_attachments)
                    setTextColor(textColor)
                    alpha = 0.6f
                    setPadding(0, dp(8), 0, dp(8))
                })
            }

            items.forEach { item ->
                val row = android.widget.LinearLayout(this).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                }
                row.addView(android.widget.TextView(this).apply {
                    text = item.name
                    setTextColor(textColor)
                    textSize = 16f
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(10), dp(8), dp(10))
                    layoutParams = android.widget.LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setOnClickListener { openAttachment(item) }
                })
                row.addView(android.widget.ImageView(this).apply {
                    setImageResource(R.drawable.ic_icon_clear)
                    applyColorFilter(textColor)
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    contentDescription = getString(R.string.remove_attachment)
                    layoutParams = android.widget.LinearLayout.LayoutParams(dp(44), dp(44))
                    setOnClickListener {
                        AttachmentStore.remove(config, key, item.uri)
                        refresh()
                        updateAttachIcon()
                    }
                })
                holder.addView(row)
            }
        }
        refresh()

        getAlertDialogBuilder().apply {
            setupDialogStuff(view = holder, dialog = this, titleId = R.string.attachments) { alertDialog ->
                dialog = alertDialog
            }
        }
    }

    private fun openAttachment(item: AttachmentStore.Attachment) {
        try {
            val uri = android.net.Uri.parse(item.uri)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            toast(R.string.attachment_unavailable)
        }
    }

    private fun handleAttachmentPicked(uri: android.net.Uri) {
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (ignored: Exception) {
        }

        var name = uri.lastPathSegment ?: uri.toString()
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(index) ?: name
                }
            }
        } catch (ignored: Exception) {
        }

        val key = attachmentKey()
        val add = {
            AttachmentStore.add(config, key, AttachmentStore.Attachment(uri.toString(), name))
            updateAttachIcon()
            showAttachmentsDialog()
        }

        val authority = uri.authority.orEmpty()
        if (authority.contains("synology", true)) {
            add()
        } else {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setMessage(R.string.attachment_not_synology)
                .setPositiveButton(org.fossify.commons.R.string.yes) { _, _ -> add() }
                .setNegativeButton(org.fossify.commons.R.string.no, null)
                .show()
        }
    }

    // search box: nothing is listed until something is typed, at most 8 results
    private fun showProjectDialog() {
        hideKeyboard()
        ensureBackgroundThread {
            var projects = FacturaScripts.cachedProjects(this)
            if (projects.isEmpty() && FacturaScripts.isConfigured(this)) {
                projects = FacturaScripts.fetchProjects(this) ?: emptyList()
            }

            runOnUiThread {
                if (projects.isEmpty()) {
                    toast(R.string.fs_no_projects)
                    return@runOnUiThread
                }
                openProjectSearch(projects)
            }

            // keep the list fresh for next time
            if (FacturaScripts.isConfigured(this)) {
                FacturaScripts.fetchProjects(this)
            }
        }
    }

    private fun openProjectSearch(projects: List<FacturaScripts.Project>) {
        val textColor = getProperTextColor()
        val holder = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        val input = android.widget.EditText(this).apply {
            hint = getString(R.string.fs_search_hint)
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setTextColor(textColor)
            setHintTextColor(textColor.adjustAlpha(0.5f))
        }
        val results = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        val scroll = android.widget.ScrollView(this).apply { addView(results) }
        holder.addView(input)
        holder.addView(scroll)

        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.fs_project)
            .setView(holder)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                if (mProject != null) {
                    setNeutralButton(R.string.fs_no_project) { _, _ ->
                        mProject = null
                        mProjectType = null
                        mFsExtras = null
                        updateProjectRow()
                    }
                }
            }
            .create()

        fun refresh(query: String) {
            results.removeAllViews()
            if (query.isBlank()) return
            val found = FacturaScripts.search(projects, query, 8)
            if (found.isEmpty()) {
                results.addView(android.widget.TextView(this).apply {
                    text = getString(R.string.fs_search_empty)
                    setTextColor(textColor.adjustAlpha(0.6f))
                    setPadding(0, dp(12), 0, dp(12))
                })
                return
            }
            found.forEach { project ->
                results.addView(android.widget.TextView(this).apply {
                    text = project.resultLine()
                    setTextColor(textColor)
                    textSize = 15f
                    setPadding(0, dp(12), 0, dp(12))
                    setOnClickListener {
                        mProject = project
                        updateProjectRow()
                        dialog.dismiss()
                        if (mProjectType == null) {
                            // the type is needed to save, so ask for it right away
                            showTypeDialog()
                        }
                    }
                })
            }
        }

        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                refresh(s?.toString() ?: "")
            }
        })

        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
        input.requestFocus()
    }

    private fun fsDetailsSummary(): String {
        val e = mFsExtras ?: return getString(R.string.fs_details)
        val parts = ArrayList<String>()
        FacturaScripts.INTERLOCUTOR_TYPES.firstOrNull { it.first == e.tipoint }?.let { parts.add(getString(it.second)) }
        if (e.interl.isNotBlank()) parts.add(e.interl)
        when (e.sentido) {
            "enviat" -> parts.add(getString(R.string.fs_sent))
            "rebut" -> parts.add(getString(R.string.fs_received))
        }
        if (e.fresp.isNotBlank()) parts.add(getString(R.string.fs_reply_date) + " " + e.fresp)
        else if (e.dias.isNotBlank()) parts.add(e.dias + " " + getString(R.string.fs_business_days).lowercase())
        if (e.urgente) parts.add(getString(R.string.fs_urgent))
        if (e.completar) parts.add(getString(R.string.fs_to_complete))
        return if (parts.isEmpty()) getString(R.string.fs_details) else parts.joinToString(" · ")
    }

    private fun pickFsDate(current: String, onPicked: (String) -> Unit) {
        val base = try {
            if (current.isNotEmpty()) org.joda.time.LocalDate.parse(current) else org.joda.time.LocalDate.now()
        } catch (e: Exception) {
            org.joda.time.LocalDate.now()
        }
        DatePickerDialog(this, { _, y, m, d ->
            onPicked(org.joda.time.LocalDate(y, m + 1, d).toString("yyyy-MM-dd"))
        }, base.year, base.monthOfYear - 1, base.dayOfMonth).show()
    }

    private fun showEntryDetailsDialog() {
        hideKeyboard()
        val textColor = getProperTextColor()
        val start = mFsExtras ?: FacturaScripts.Extras(freg = org.joda.time.LocalDate.now().toString("yyyy-MM-dd"))
        var freg = start.freg.ifEmpty { org.joda.time.LocalDate.now().toString("yyyy-MM-dd") }
        // empty means "same as the registration date"
        var fecha = start.fecha
        var fresp = start.fresp

        val content = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }

        fun label(textId: Int) = android.widget.TextView(this).apply {
            text = getString(textId)
            setTextColor(textColor.adjustAlpha(0.65f))
            textSize = 13f
            setPadding(0, dp(12), 0, 0)
        }

        fun spinner(items: List<String>, selected: Int) = android.widget.Spinner(this).apply {
            adapter = android.widget.ArrayAdapter(this@EventActivity, android.R.layout.simple_spinner_dropdown_item, items)
            setSelection(selected)
        }

        fun dateButton(value: () -> String) = android.widget.Button(this).apply {
            isAllCaps = false
            text = value().ifEmpty { getString(R.string.fs_none) }
        }

        // interlocutor type and name
        val none = getString(R.string.fs_none)
        val typeKeys = listOf("") + FacturaScripts.INTERLOCUTOR_TYPES.map { it.first }
        val typeSpinner = spinner(listOf(none) + FacturaScripts.INTERLOCUTOR_TYPES.map { getString(it.second) }, typeKeys.indexOf(start.tipoint).coerceAtLeast(0))
        val nameInput = android.widget.EditText(this).apply {
            setText(start.interl)
            filters = arrayOf(android.text.InputFilter.LengthFilter(100))
            setSingleLine(true)
            setTextColor(textColor)
        }
        content.addView(label(R.string.fs_int_type)); content.addView(typeSpinner)
        content.addView(label(R.string.fs_int_name)); content.addView(nameInput)

        // direction
        val dirKeys = listOf("", "enviat", "rebut")
        val dirSpinner = spinner(listOf(none, getString(R.string.fs_sent), getString(R.string.fs_received)), dirKeys.indexOf(start.sentido).coerceAtLeast(0))
        content.addView(label(R.string.fs_direction)); content.addView(dirSpinner)

        // reply: a date or a number of business days
        val replyButton = dateButton { fresp }
        replyButton.setOnClickListener {
            pickFsDate(fresp) { fresp = it; replyButton.text = it }
        }
        replyButton.setOnLongClickListener {
            fresp = ""; replyButton.text = none; true
        }
        val daysInput = android.widget.EditText(this).apply {
            setText(start.dias)
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setTextColor(textColor)
        }
        content.addView(label(R.string.fs_reply_date)); content.addView(replyButton)
        content.addView(label(R.string.fs_business_days)); content.addView(daysInput)

        // state: only sent if changed here
        val stateKeys = listOf("", "pendent", "resolt")
        val stateSpinner = spinner(
            listOf(getString(R.string.fs_state_keep), getString(R.string.fs_state_pending), getString(R.string.fs_state_resolved)),
            stateKeys.indexOf(start.estado).coerceAtLeast(0)
        )
        content.addView(label(R.string.fs_state)); content.addView(stateSpinner)

        val completarBox = android.widget.CheckBox(this).apply {
            text = getString(R.string.fs_to_complete)
            isChecked = start.completar
            setTextColor(textColor)
        }
        val urgentSwitch = android.widget.Switch(this).apply {
            text = getString(R.string.fs_urgent)
            isChecked = start.urgente
            setTextColor(textColor)
            setPadding(0, dp(8), 0, dp(8))
        }
        content.addView(completarBox); content.addView(urgentSwitch)

        // task: only when the entry is created
        val taskSwitch = android.widget.Switch(this).apply {
            text = getString(R.string.fs_create_task)
            setTextColor(textColor)
            setPadding(0, dp(8), 0, dp(8))
        }
        val taskTitle = android.widget.EditText(this).apply {
            hint = getString(R.string.fs_task_title)
            setText(start.tareaTitulo)
            filters = arrayOf(android.text.InputFilter.LengthFilter(100))
            setSingleLine(true)
            setTextColor(textColor)
        }
        val taskDesc = android.widget.EditText(this).apply {
            hint = getString(R.string.fs_task_desc)
            setText(start.tareaDesc)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setTextColor(textColor)
        }
        val taskHolder = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            addView(taskTitle); addView(taskDesc)
            visibility = android.view.View.GONE
        }
        if (!start.tk) {
            taskSwitch.isChecked = start.tareaTitulo.isNotBlank()
            taskHolder.visibility = if (taskSwitch.isChecked) android.view.View.VISIBLE else android.view.View.GONE
            taskSwitch.setOnCheckedChangeListener { _, checked ->
                taskHolder.visibility = if (checked) android.view.View.VISIBLE else android.view.View.GONE
            }
            content.addView(taskSwitch); content.addView(taskHolder)
        }

        // registration date and date of the fact
        val factButton = dateButton { fecha.ifEmpty { freg } }
        val regButton = dateButton { freg }
        regButton.setOnClickListener {
            pickFsDate(freg) {
                freg = it
                regButton.text = it
                if (fecha.isEmpty()) factButton.text = it
            }
        }
        factButton.setOnClickListener {
            pickFsDate(fecha.ifEmpty { freg }) { fecha = it; factButton.text = it }
        }
        content.addView(label(R.string.fs_reg_date)); content.addView(regButton)
        content.addView(label(R.string.fs_fact_date)); content.addView(factButton)

        val scroll = android.widget.ScrollView(this).apply { addView(content) }
        val dialog = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle(R.string.fs_details)
            .setView(scroll)
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .create()
        dialog.show()
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val wantsTask = !start.tk && taskSwitch.isChecked
            if (wantsTask && taskTitle.text.toString().isBlank()) {
                toast(R.string.fs_task_title_required)
                return@setOnClickListener
            }
            mFsExtras = FacturaScripts.Extras(
                tipoint = typeKeys[typeSpinner.selectedItemPosition],
                interl = nameInput.text.toString().trim(),
                sentido = dirKeys[dirSpinner.selectedItemPosition],
                fresp = fresp,
                dias = if (fresp.isEmpty()) daysInput.text.toString().trim() else "",
                estado = stateKeys[stateSpinner.selectedItemPosition],
                completar = completarBox.isChecked,
                urgente = urgentSwitch.isChecked,
                freg = freg,
                fecha = if (fecha == freg) "" else fecha,
                tk = start.tk,
                tareaTitulo = if (wantsTask) taskTitle.text.toString().trim() else "",
                tareaDesc = if (wantsTask) taskDesc.text.toString() else ""
            )
            updateProjectRow()
            dialog.dismiss()
        }
    }

    private fun findJuntsCalendar(): CalendarEntity? {
        return mStoredCalendars.firstOrNull {
            it.title.equals("Junts", true) || it.caldavDisplayName.equals("Junts", true)
        }
    }

    // the calendar icon is a bubble with the color and the initial of the chosen calendar
    private fun updateJuntsCheckbox(current: CalendarEntity) {
        val name = current.caldavDisplayName.ifEmpty { current.title }
        val initial = if (name.isNotEmpty()) name.substring(0, 1).uppercase() else "?"
        binding.eventIconCalendar.setImageDrawable(CalendarBubbleDrawable(current.color, initial))
        binding.eventIconCalendar.contentDescription = name
    }

    private fun updateActionBarTitle() {
        binding.eventToolbar.title = getString(
            when {
                mIsTaskMarked && mIsNewEvent -> R.string.new_task
                mIsTaskMarked -> R.string.edit_task
                mIsNewEvent -> R.string.new_event
                else -> R.string.edit_event
            }
        )
    }
}
