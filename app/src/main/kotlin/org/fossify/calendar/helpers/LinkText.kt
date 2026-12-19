package org.fossify.calendar.helpers

import android.annotation.SuppressLint
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ClickableSpan
import android.text.util.Linkify
import android.view.MotionEvent
import android.widget.TextView

/**
 * Makes the web addresses, e-mails and phone numbers of a text clickable inside a list row, without
 * taking the taps that are not on a link: those still go to the row.
 */
object LinkText {
    @SuppressLint("ClickableViewAccessibility")
    fun apply(view: TextView) {
        val text = view.text?.toString() ?: ""
        if (text.isEmpty() || !(text.contains("://") || text.contains("www.") || text.contains("@") || text.any { it.isDigit() })) {
            view.setOnTouchListener(null)
            return
        }
        val spannable = SpannableString(text)
        if (!Linkify.addLinks(spannable, Linkify.WEB_URLS or Linkify.EMAIL_ADDRESSES or Linkify.PHONE_NUMBERS)) {
            view.setOnTouchListener(null)
            return
        }
        view.text = spannable
        view.setOnTouchListener { v, event ->
            val tv = v as TextView
            val action = event.actionMasked
            if (action != MotionEvent.ACTION_DOWN && action != MotionEvent.ACTION_UP) {
                return@setOnTouchListener false
            }
            val span = linkAt(tv, event)
            if (span == null) {
                false
            } else {
                if (action == MotionEvent.ACTION_UP) span.onClick(tv)
                true
            }
        }
    }

    private fun linkAt(tv: TextView, event: MotionEvent): ClickableSpan? {
        val layout = tv.layout ?: return null
        val spannable = tv.text as? Spannable ?: return null
        val x = event.x.toInt() - tv.totalPaddingLeft + tv.scrollX
        val y = event.y.toInt() - tv.totalPaddingTop + tv.scrollY
        if (y < 0 || y > layout.height) return null
        val line = layout.getLineForVertical(y)
        if (x < layout.getLineLeft(line) || x > layout.getLineRight(line)) return null
        val offset = layout.getOffsetForHorizontal(line, x.toFloat())
        return spannable.getSpans(offset, offset, ClickableSpan::class.java).firstOrNull()
    }
}
