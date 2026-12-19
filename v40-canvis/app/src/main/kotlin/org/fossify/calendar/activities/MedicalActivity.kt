package org.fossify.calendar.activities

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.RadioButton
import androidx.appcompat.app.AlertDialog
import org.fossify.calendar.R
import org.fossify.calendar.databinding.ActivityMedicalBinding
import org.fossify.calendar.extensions.calendarsDB
import org.fossify.calendar.extensions.config
import org.fossify.calendar.extensions.eventsDB
import org.fossify.calendar.extensions.eventsHelper
import org.fossify.calendar.extensions.seconds
import org.fossify.calendar.helpers.DayIcons
import org.fossify.calendar.helpers.EVENT_ID
import org.fossify.calendar.helpers.Formatter
import org.fossify.calendar.helpers.Medical
import org.fossify.calendar.helpers.RefreshBus
import org.fossify.calendar.helpers.CALDAV
import org.fossify.calendar.helpers.SOURCE_SIMPLE_CALENDAR
import org.fossify.calendar.helpers.generateImportId
import org.fossify.calendar.models.CalendarEntity
import org.fossify.calendar.models.Event
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getDatePickerDialogTheme
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getTimePickerDialogTheme
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.value
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.getJavaDayOfWeekFromISO
import org.fossify.commons.extensions.viewBinding
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

/**
 * Form of a medical appointment (calendar "Marina"): specialty, type, date and time, place and, once an
 * analysis or test is in the past, the expected date of the results.
 */
class MedicalActivity : SimpleActivity() {
    private val binding by viewBinding(ActivityMedicalBinding::inflate)

    private var mEvent: Event? = null
    private var mMarina: CalendarEntity? = null
    private var mType = "visita"
    private var mStart = DateTime.now().plusDays(1).withTime(9, 0, 0, 0)
    private var mDurationSeconds = 3600L
    private var mForecast: DateTime? = null
    private var mTitleEdited = false
    private var mSettingTitle = false
    private var mReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.medicalScroll))
        setupMaterialScrollListener(binding.medicalScroll, binding.medicalAppbar)

        val eventId = intent.getLongExtra(EVENT_ID, 0L)
        ensureBackgroundThread {
            val marina = Medical.findMarina(this)
            val event = if (eventId != 0L) eventsDB.getEventWithId(eventId) else null
            val specialties = Medical.usedSpecialties(this)
            val locations = eventsDB.getAllLocations()
            runOnUiThread {
                if (isDestroyed || isFinishing) return@runOnUiThread
                if (marina == null && event == null) {
                    toast(R.string.medical_no_calendar)
                    finish()
                    return@runOnUiThread
                }
                mMarina = marina
                mEvent = event
                setup(specialties, locations, savedInstanceState)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.medicalAppbar, NavigationIcon.Arrow)
        binding.medicalToolbar.setNavigationOnClickListener {
            hideKeyboard()
            finish()
        }
    }

    private fun setup(specialties: List<String>, locations: List<String>, savedInstanceState: Bundle?) {
        val event = mEvent
        binding.apply {
            updateTextColors(medicalHolder)
            val textColor = getProperTextColor()
            val primary = getProperPrimaryColor()
            medicalForecastClear.applyColorFilter(textColor)

            medicalSpecialty.setAdapter(ArrayAdapter(this@MedicalActivity, R.layout.item_dropdown, specialties))
            medicalLocation.setAdapter(ArrayAdapter(this@MedicalActivity, R.layout.item_dropdown, locations))

            listOf(medicalTypeVisita, medicalTypeAnalitica, medicalTypeProva, medicalTypeIntervencio).forEach {
                it.setTextColor(textColor)
                it.buttonTintList = ColorStateList.valueOf(primary)
            }

            // yellow square check button, as the event colour
            val square = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 14f * resources.displayMetrics.density
                setColor(Medical.YELLOW)
            }
            medicalSave.background = square
            medicalSave.applyColorFilter(0xFF3A2F00.toInt())
            medicalSave.elevation = 6f * resources.displayMetrics.density
            medicalSave.setOnClickListener { save() }

            if (event != null) {
                val d = event.description
                medicalSpecialty.setText(DayIcons.markerValue(d, "ME") ?: "")
                mType = DayIcons.markerValue(d, "MT")?.takeIf { it in Medical.TYPES } ?: "visita"
                mStart = Formatter.getDateTimeFromTS(event.startTS)
                mDurationSeconds = (event.endTS - event.startTS).coerceAtLeast(0L)
                medicalLocation.setText(event.location)
                mForecast = Medical.forecastOf(d)
                medicalEventTitle.setText(event.title)
                mTitleEdited = true
                medicalToolbar.menu.findItem(R.id.medical_normal_editor).isVisible = true
                medicalToolbar.menu.findItem(R.id.medical_delete).isVisible = true
            } else {
                medicalToolbar.menu.findItem(R.id.medical_normal_editor).isVisible = false
                medicalToolbar.menu.findItem(R.id.medical_delete).isVisible = false
            }

            savedInstanceState?.let {
                mType = it.getString("type") ?: mType
                mStart = DateTime(it.getLong("start", mStart.millis))
                mForecast = if (it.containsKey("forecast")) DateTime(it.getLong("forecast")) else mForecast
                mTitleEdited = it.getBoolean("titleEdited", mTitleEdited)
            }

            medicalToolbar.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.medical_normal_editor -> openNormalEditor()
                    R.id.medical_delete -> confirmDelete()
                    else -> return@setOnMenuItemClickListener false
                }
                true
            }

            when (mType) {
                "analitica" -> medicalTypeAnalitica.isChecked = true
                "prova" -> medicalTypeProva.isChecked = true
                "intervencio" -> medicalTypeIntervencio.isChecked = true
                else -> medicalTypeVisita.isChecked = true
            }
            medicalTypeGroup.setOnCheckedChangeListener { _, checkedId ->
                mType = when (checkedId) {
                    R.id.medical_type_analitica -> "analitica"
                    R.id.medical_type_prova -> "prova"
                    R.id.medical_type_intervencio -> "intervencio"
                    else -> "visita"
                }
                refreshTitle()
                refreshForecastVisibility()
            }

            medicalDate.setOnClickListener { pickDate() }
            medicalTime.setOnClickListener { pickTime() }
            medicalForecastDate.setOnClickListener { pickForecast() }
            medicalForecastClear.setOnClickListener {
                mForecast = null
                refreshTexts()
            }

            // the title follows "Type – Specialty" until it is written by hand
            medicalEventTitle.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    if (!mSettingTitle) mTitleEdited = !s.isNullOrEmpty()
                }
            })
            medicalSpecialty.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    refreshTitle()
                }
            })
        }
        mReady = true
        refreshTexts()
        refreshTitle()
        if (event == null) {
            binding.medicalSpecialty.requestFocus()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("type", mType)
        outState.putLong("start", mStart.millis)
        mForecast?.let { outState.putLong("forecast", it.millis) }
        outState.putBoolean("titleEdited", mTitleEdited)
    }

    private fun specialty() = Medical.clean(binding.medicalSpecialty.value)

    private fun refreshTitle() {
        if (!mReady || mTitleEdited) return
        val spec = specialty()
        mSettingTitle = true
        binding.medicalEventTitle.setText(if (spec.isEmpty()) "" else Medical.defaultTitle(this, mType, spec))
        mSettingTitle = false
        mTitleEdited = false
    }

    private fun refreshTexts() {
        binding.medicalDate.text = Formatter.getDate(this, mStart)
        binding.medicalTime.text = Formatter.getTime(this, mStart)
        binding.medicalForecastDate.text = mForecast?.toString("dd-MM-yyyy") ?: getString(R.string.medical_forecast_none)
        refreshForecastVisibility()
    }

    // the expected results are asked for once an analysis or test is in the past
    private fun refreshForecastVisibility() {
        val show = (mType == "analitica" || mType == "prova") && mStart.isBefore(DateTime.now())
        binding.medicalForecastHolder.visibility = if (show) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun pickDate() {
        hideKeyboard()
        val dialog = DatePickerDialog(
            this, getDatePickerDialogTheme(),
            { _, y, m, d ->
                mStart = mStart.withDate(y, m + 1, d)
                refreshTexts()
            },
            mStart.year, mStart.monthOfYear - 1, mStart.dayOfMonth
        )
        dialog.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        dialog.show()
    }

    private fun pickTime() {
        hideKeyboard()
        TimePickerDialog(
            this, getTimePickerDialogTheme(),
            { _, h, min ->
                mStart = mStart.withTime(h, min, 0, 0)
                refreshTexts()
            },
            mStart.hourOfDay, mStart.minuteOfHour, config.use24HourFormat
        ).show()
    }

    private fun pickForecast() {
        hideKeyboard()
        val base = mForecast ?: DateTime.now().plusDays(7)
        val dialog = DatePickerDialog(
            this, getDatePickerDialogTheme(),
            { _, y, m, d ->
                mForecast = DateTime(y, m + 1, d, 0, 0)
                refreshTexts()
            },
            base.year, base.monthOfYear - 1, base.dayOfMonth
        )
        dialog.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        dialog.show()
    }

    private fun openNormalEditor() {
        val id = mEvent?.id ?: return
        hideKeyboard()
        startActivity(Intent(this, EventActivity::class.java).apply {
            putExtra(EVENT_ID, id)
            putExtra(Medical.FORCE_NORMAL_EDITOR, true)
        })
        finish()
    }

    private fun confirmDelete() {
        val id = mEvent?.id ?: return
        AlertDialog.Builder(this)
            .setMessage(R.string.medical_delete_confirm)
            .setPositiveButton(android.R.string.ok) { _, _ ->
                ensureBackgroundThread {
                    eventsHelper.deleteEvent(id, true)
                    RefreshBus.changed()
                    runOnUiThread { finish() }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun save() {
        val spec = specialty()
        if (spec.isEmpty()) {
            toast(R.string.medical_specialty_required)
            binding.medicalSpecialty.requestFocus()
            return
        }
        val type = mType
        val start = mStart
        val forecast = if (binding.medicalForecastHolder.visibility == android.view.View.VISIBLE) mForecast else null
        val place = Medical.clean(binding.medicalLocation.value)
        val typedTitle = binding.medicalEventTitle.value.trim()
        val title = if (typedTitle.isEmpty() || !mTitleEdited) Medical.defaultTitle(this, type, spec) else typedTitle
        val old = mEvent
        val marina = mMarina
        val duration = mDurationSeconds
        hideKeyboard()
        binding.medicalSave.isEnabled = false

        ensureBackgroundThread {
            try {
                val event = old ?: Event(null)
                val calendar = if (old != null) calendarsDB.getCalendarWithId(old.calendarId) ?: marina else marina
                if (calendar == null) {
                    runOnUiThread { toast(R.string.medical_no_calendar) }
                    return@ensureBackgroundThread
                }

                var description = event.description
                val id = DayIcons.markerValue(description, "MI") ?: Medical.newId(this)
                description = DayIcons.setMarker(description, "IC", "doctor")
                description = DayIcons.setMarker(description, "ME", spec)
                description = DayIcons.setMarker(description, "MT", type)
                description = DayIcons.setMarker(description, "MI", id)
                description = DayIcons.setMarker(description, "RD", forecast?.toString("yyyy-MM-dd"))
                if (DayIcons.colorOf(description) == null && old == null) {
                    description = DayIcons.setMarker(description, "CL", "%06X".format(Medical.YELLOW and 0xFFFFFF))
                    event.color = Medical.YELLOW
                }

                event.apply {
                    startTS = start.seconds()
                    endTS = start.seconds() + (if (old != null) duration else 3600L)
                    this.title = title
                    location = place
                    this.description = description
                    lastUpdated = System.currentTimeMillis()
                    if (old == null) {
                        importId = generateImportId()
                        timeZone = DateTimeZone.getDefault().id
                        flags = 0
                        calendarId = calendar.id!!
                        source = if (calendar.caldavCalendarId == 0) SOURCE_SIMPLE_CALENDAR else "$CALDAV-${calendar.caldavCalendarId}"
                        reminder1Minutes = config.defaultReminder1
                        reminder2Minutes = config.defaultReminder2
                        reminder3Minutes = config.defaultReminder3
                    }
                }

                if (old == null) {
                    eventsHelper.insertEvent(event, addToCalDAV = true, showToasts = false)
                } else {
                    eventsHelper.updateEvent(event, updateAtCalDAV = true, showToasts = false)
                }

                if (forecast != null && (type == "analitica" || type == "prova")) {
                    Medical.saveResultsTask(this, calendar, id, type, forecast)
                }
                RefreshBus.changed()
                runOnUiThread { finish() }
            } catch (e: Exception) {
                runOnUiThread {
                    binding.medicalSave.isEnabled = true
                    toast(R.string.save_failed)
                }
            }
        }
    }
}
