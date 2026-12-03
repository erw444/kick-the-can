package com.erw.kickthecan

import android.view.LayoutInflater
import android.widget.HorizontalScrollView
import com.erw.kickthecan.data.TrackedEvent
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** Single-select chip row (All + one chip per category) that filters event lists. */
class CategoryFilter(
    private val scroll: HorizontalScrollView,
    private val chips: ChipGroup,
    private val onChanged: () -> Unit,
) {
    // Null means "All".
    var selected: String? = null
        private set

    private var shown: List<String>? = null
    private var updating = false

    init {
        chips.setOnCheckedStateChangeListener { _, ids ->
            if (updating) return@setOnCheckedStateChangeListener
            val chip = ids.firstOrNull()?.let { chips.findViewById<Chip>(it) }
            selected = chip?.tag as String?
            onChanged()
        }
    }

    /** Rebuilds the chips when [categories] changed; hidden when there are none. */
    fun update(categories: List<String>) {
        updating = true
        if (selected != null && selected !in categories) selected = null
        if (categories != shown) {
            shown = categories
            chips.removeAllViews()
            if (categories.isNotEmpty()) {
                addChip(chips.context.getString(R.string.filter_all), null)
                categories.forEach { addChip(it, it) }
            }
        }
        (0 until chips.childCount).map { chips.getChildAt(it) as Chip }
            .forEach { it.isChecked = it.tag == selected }
        updating = false
        scroll.visibility = if (categories.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
    }

    fun apply(events: List<TrackedEvent>): List<TrackedEvent> =
        selected?.let { sel -> events.filter { it.category.equals(sel, ignoreCase = true) } } ?: events

    private fun addChip(label: String, category: String?) {
        val chip = LayoutInflater.from(chips.context).inflate(R.layout.chip_filter, chips, false) as Chip
        chip.id = android.view.View.generateViewId()
        chip.text = label
        chip.tag = category
        chips.addView(chip)
    }
}
