package org.fossify.calendar.adapters

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import org.fossify.calendar.R
import org.fossify.calendar.helpers.DayIcons

/**
 * Rows of an event's checklist: drag handle, round check bubble and the text.
 * Items can be indented one level (sub-items); an item that has sub-items is a title
 * (uppercase, with a chevron) whose sub-items can be hidden.
 */
class ChecklistAdapter(
    private val context: Context,
    private val items: MutableList<DayIcons.CheckItem>,
    private val textColor: Int,
    private val onChanged: () -> Unit,
    private val onRemoved: () -> Unit,
    private val startDrag: (RecyclerView.ViewHolder) -> Unit
) : RecyclerView.Adapter<ChecklistAdapter.Holder>() {

    var focusPosition = -1

    /** Indexes (in [items]) of the rows that are shown: the sub-items of a hidden title are left out. */
    private val visible = mutableListOf<Int>()

    // while a title is dragged its sub-items are hidden so the whole block moves as one row
    private var dragTitle: DayIcons.CheckItem? = null

    private val density = context.resources.displayMetrics.density
    private fun dp(v: Int) = (v * density).toInt()

    init {
        rebuildVisible()
    }

    class Holder(
        val row: LinearLayout,
        val handle: ImageView,
        val bubble: ImageView,
        val text: EditText,
        val hidden: TextView,
        val remove: ImageView
    ) : RecyclerView.ViewHolder(row) {
        var watcher: TextWatcher? = null
    }

    private fun rebuildVisible() {
        visible.clear()
        var hiding = false
        items.forEachIndexed { i, item ->
            if (item.level == 0) {
                hiding = DayIcons.isTitle(items, i) && (item.collapsed || item === dragTitle)
                visible.add(i)
            } else if (!hiding) {
                visible.add(i)
            }
        }
    }

    /** Call after changing the list from outside. */
    @SuppressLint("NotifyDataSetChanged")
    fun refresh() {
        rebuildVisible()
        notifyDataSetChanged()
    }

    private fun childCount(index: Int): Int {
        var n = 0
        if (items[index].level != 0) return 0
        var j = index + 1
        while (j < items.size && items[j].level == 1) {
            n++
            j++
        }
        return n
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.TOP
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            minimumHeight = dp(44)
        }
        val handle = ImageView(context).apply {
            setImageResource(R.drawable.ic_drag_handle)
            setColorFilter((textColor and 0x00FFFFFF) or 0x80000000.toInt())
            setPadding(dp(2), dp(10), dp(6), dp(10))
            layoutParams = LinearLayout.LayoutParams(dp(30), dp(44))
        }
        val bubble = ImageView(context).apply {
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { topMargin = dp(5) }
        }
        val text = EditText(context).apply {
            background = null
            setPadding(dp(6), dp(10), dp(4), dp(10))
            minHeight = dp(44)
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(textColor)
            textSize = 16f
            hint = context.getString(R.string.checklist_item_hint)
            setHintTextColor((textColor and 0x00FFFFFF) or 0x66000000)
            // several lines (the whole text is visible) but the keyboard shows "next"; new lines split the item
            setHorizontallyScrolling(false)
            maxLines = Int.MAX_VALUE
            setRawInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            imeOptions = EditorInfo.IME_ACTION_NEXT
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val hidden = TextView(context).apply {
            setTextColor((textColor and 0x00FFFFFF) or 0x99000000.toInt())
            textSize = 13f
            setPadding(dp(4), dp(13), dp(2), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val remove = ImageView(context).apply {
            setImageResource(R.drawable.ic_checklist_x)
            setColorFilter((textColor and 0x00FFFFFF) or 0x99000000.toInt())
            setPadding(dp(11), dp(11), dp(11), dp(11))
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(44))
            contentDescription = context.getString(R.string.checklist_remove_item)
        }
        row.addView(handle)
        row.addView(bubble)
        row.addView(text)
        row.addView(hidden)
        row.addView(remove)
        return Holder(row, handle, bubble, text, hidden, remove)
    }

    private fun indexOf(holder: Holder): Int {
        val pos = holder.adapterPosition
        return if (pos == RecyclerView.NO_POSITION || pos >= visible.size) -1 else visible[pos]
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: Holder, position: Int) {
        val index = visible[position]
        val item = items[index]
        val title = DayIcons.isTitle(items, index)
        holder.row.setPadding(if (item.level == 1) dp(34) else 0, 0, 0, 0)

        holder.watcher?.let { holder.text.removeTextChangedListener(it) }
        holder.text.setText(item.text)
        holder.text.setAllCaps(title)
        holder.text.setTypeface(null, if (title) Typeface.BOLD else Typeface.NORMAL)
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val idx = indexOf(holder)
                if (idx < 0) return
                val value = s?.toString() ?: ""
                if (value.contains('\n')) {
                    // a new line (Enter or a pasted list) splits the text into items
                    holder.text.post { splitInto(holder, value) }
                } else {
                    items[idx].text = value
                    onChanged()
                }
            }
        }
        holder.watcher = watcher
        holder.text.addTextChangedListener(watcher)
        holder.text.setOnEditorActionListener { _, _, _ ->
            val idx = indexOf(holder)
            if (idx >= 0 && items[idx].text.isNotBlank()) {
                addAfter(holder.adapterPosition)
            }
            true
        }

        if (title) {
            val circle = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor((textColor and 0x00FFFFFF) or 0x33000000)
            }
            val chevron = ContextCompat.getDrawable(context, R.drawable.ic_checklist_chevron)!!.mutate()
            chevron.setTint(textColor)
            holder.bubble.setImageDrawable(LayerDrawable(arrayOf(circle, chevron)).apply { setLayerInset(1, dp(2), dp(2), dp(2), dp(2)) })
            holder.bubble.rotation = if (item.collapsed) -90f else 0f
            holder.text.alpha = 1f
            val count = childCount(index)
            holder.hidden.text = if (item.collapsed) context.getString(R.string.checklist_hidden, count) else ""
            holder.hidden.visibility = if (item.collapsed) View.VISIBLE else View.GONE
            holder.bubble.setOnClickListener {
                val idx = indexOf(holder)
                if (idx >= 0) {
                    items[idx].collapsed = !items[idx].collapsed
                    refresh()
                    onChanged()
                }
            }
        } else {
            holder.bubble.rotation = 0f
            holder.hidden.visibility = View.GONE
            applyDone(holder, item.done)
            holder.bubble.setOnClickListener {
                val idx = indexOf(holder)
                if (idx >= 0) {
                    items[idx].done = !items[idx].done
                    applyDone(holder, items[idx].done)
                    onChanged()
                }
            }
        }
        holder.remove.setOnClickListener {
            val pos = holder.adapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                remove(pos)
            }
        }
        holder.handle.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val idx = indexOf(holder)
                if (idx >= 0 && DayIcons.isTitle(items, idx) && !items[idx].collapsed) {
                    // drag the title with its sub-items as one row
                    dragTitle = items[idx]
                    val count = childCount(idx)
                    rebuildVisible()
                    notifyItemRangeRemoved(holder.adapterPosition + 1, count)
                }
                startDrag(holder)
            }
            false
        }

        if (position == focusPosition) {
            focusPosition = -1
            holder.text.post {
                holder.text.requestFocus()
                holder.text.setSelection(holder.text.text.length)
                (context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
                    ?.showSoftInput(holder.text, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }

    private fun applyDone(holder: Holder, done: Boolean) {
        holder.bubble.setImageDrawable(bubbleDrawable(done))
        holder.text.alpha = if (done) 0.55f else 1f
    }

    private fun bubbleDrawable(done: Boolean) = if (done) {
        val circle = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF5F9E63.toInt())
        }
        val check = ContextCompat.getDrawable(context, R.drawable.ic_check_white)!!.mutate()
        LayerDrawable(arrayOf(circle, check)).apply { setLayerInset(1, dp(2), dp(2), dp(2), dp(2)) }
    } else {
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x00000000)
            setStroke(dp(2), (textColor and 0x00FFFFFF) or 0x99000000.toInt())
        }
    }

    override fun getItemCount() = visible.size

    // ---- editing the list ----

    private val dashes = charArrayOf('-', '–', '—', '•')

    /** The text of the row had new lines: the first line stays, every other line becomes an item below. */
    private fun splitInto(holder: Holder, value: String) {
        val idx = indexOf(holder)
        if (idx < 0) return
        val lines = value.split('\n').map { it.trim().trimStart(*dashes).trim() }
        val first = lines.firstOrNull() ?: ""
        val rest = lines.drop(1).filter { it.isNotEmpty() }
        val item = items[idx]
        item.text = first
        if (rest.isEmpty()) {
            // only an Enter at the end: behaves as a new empty item
            val pos = holder.adapterPosition
            rebuildAndNotify()
            if (first.isNotEmpty() && pos != RecyclerView.NO_POSITION) addAfter(pos)
            onChanged()
            return
        }
        // a title keeps its sub-items: new lines go after the whole block
        var at = idx + 1 + (if (item.level == 0) childCount(idx) else 0)
        val level = item.level
        rest.forEach {
            items.add(at, DayIcons.CheckItem(false, it, level))
            at++
        }
        rebuildVisible()
        val lastPos = visible.indexOf(at - 1)
        focusPosition = lastPos
        notifyDataSetChanged()
        onChanged()
        onRemoved()
    }

    private fun rebuildAndNotify() {
        rebuildVisible()
        notifyDataSetChanged()
    }

    /** A new empty item below the row at [position] (after its sub-items when it is a title). */
    fun addAfter(position: Int) {
        if (items.isEmpty() || position !in visible.indices) {
            addAtEnd()
            return
        }
        val idx = visible[position]
        val item = items[idx]
        val openTitle = DayIcons.isTitle(items, idx) && !item.collapsed
        // the new item of an open title goes right below it, as its first sub-item
        val at = if (openTitle) idx + 1 else idx + 1 + (if (item.level == 0) childCount(idx) else 0)
        val newItem = DayIcons.CheckItem(false, "", if (openTitle) 1 else item.level)
        items.add(at, newItem)
        rebuildVisible()
        focusPosition = visible.indexOf(at)
        notifyDataSetChanged()
        onChanged()
        onRemoved()
    }

    fun addAtEnd() {
        val lastShown = visible.lastOrNull()?.let { items[it].level } ?: 0
        items.add(DayIcons.CheckItem(false, "", lastShown))
        rebuildVisible()
        focusPosition = visible.size - 1
        notifyDataSetChanged()
        onChanged()
        onRemoved()
    }

    fun lastPosition() = visible.size - 1

    /** Removes the row; the sub-items of a removed title are kept and become normal items. */
    fun remove(position: Int) {
        val idx = visible[position]
        val removed = items.removeAt(idx)
        if (removed.level == 0) {
            var j = idx
            while (j < items.size && items[j].level == 1) {
                items[j].level = 0
                j++
            }
        }
        rebuildVisible()
        notifyDataSetChanged()
        onChanged()
        onRemoved()
    }

    /** Called while dragging: moves the row (or title block) to where the target row is. */
    fun move(from: Int, to: Int) {
        if (from == to || from !in visible.indices || to !in visible.indices) return
        val fromIdx = visible[from]
        val toIdx = visible[to]
        val item = items[fromIdx]
        val target = items[toIdx]
        val targetBlock = if (target.level == 0 && DayIcons.isTitle(items, toIdx) && target.collapsed) childCount(toIdx) else 0
        items.removeAt(fromIdx)
        val newToIdx = items.indexOfFirst { it === target }
        val insertAt = if (to > from) newToIdx + 1 + targetBlock else newToIdx
        items.add(insertAt, item)
        rebuildVisible()
        notifyItemMoved(from, to)
    }

    /** End of a drag: [dx] is how far the row was pushed sideways (right = indent, left = un-indent). */
    fun dragFinished(holderPosition: Int, dx: Float) {
        val moved = dragTitle
        dragTitle = null
        val threshold = dp(36)
        if (moved != null || dx > threshold || dx < -threshold) {
            val idx = if (holderPosition in visible.indices) visible[holderPosition] else -1
            val target = if (moved != null) items.indexOfFirst { it === moved } else idx
            if (target >= 0) {
                if (dx > threshold && target > 0) {
                    // the sub-items of an indented title already are at that level and follow it
                    items[target].level = 1
                } else if (dx < -threshold) {
                    items[target].level = 0
                }
            }
        }
        rebuildAndNotify()
        onChanged()
        onRemoved()
    }
}
