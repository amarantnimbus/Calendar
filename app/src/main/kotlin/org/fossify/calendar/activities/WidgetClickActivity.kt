package org.fossify.calendar.activities

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import org.fossify.calendar.extensions.config
import org.fossify.calendar.helpers.*
import org.fossify.commons.extensions.getLaunchIntent
import org.fossify.commons.helpers.ensureBackgroundThread

/** Invisible: receives the taps on the lines of the list widget and does what each one asks. */
class WidgetClickActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            handle(intent)
        } catch (ignored: Exception) {
        }
        finish()
    }

    private fun handle(intent: Intent) {
        when (intent.getStringExtra(WidgetListData.KIND)) {
            WidgetListData.KIND_TOGGLE -> {
                val id = intent.getLongExtra(EVENT_ID, 0L)
                val ts = intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L)
                val app = applicationContext
                ensureBackgroundThread {
                    try {
                        WidgetListData.toggleTask(app, id, ts)
                    } catch (ignored: Exception) {
                    }
                }
            }

            WidgetListData.KIND_EVENT -> {
                (getLaunchIntent() ?: Intent(this, SplashActivity::class.java)).apply {
                    putExtra(EVENT_ID, intent.getLongExtra(EVENT_ID, 0L))
                    putExtra(EVENT_OCCURRENCE_TS, intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L))
                    putExtra(IS_TASK, intent.getBooleanExtra(IS_TASK, false))
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(this)
                }
            }

            WidgetListData.KIND_DAY -> {
                (getLaunchIntent() ?: Intent(this, SplashActivity::class.java)).apply {
                    putExtra(DAY_CODE, intent.getStringExtra(DAY_CODE))
                    putExtra(VIEW_TO_OPEN, config.listWidgetViewToOpen)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(this)
                }
            }
        }
    }
}
