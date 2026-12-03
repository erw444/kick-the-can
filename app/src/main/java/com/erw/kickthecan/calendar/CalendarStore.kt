package com.erw.kickthecan.calendar

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import java.io.IOException
import java.util.TimeZone

/** Reads and writes events through the on-device Calendar Provider. */
class CalendarStore(context: Context) {

    class NoCalendarException : IOException("No writable calendar found on this device")

    /** Times are null when the provider has no explicit end (e.g. recurring events). */
    data class StoredEvent(val startMillis: Long, val endMillis: Long?, val category: String?, val description: String? = null)

    private val appContext = context.applicationContext
    private val resolver = appContext.contentResolver

    /** Returns the new event's provider id. */
    fun insert(title: String, startMillis: Long, endMillis: Long, category: String?): String {
        val calendarId = CalendarAccess.findCalendarId(appContext) ?: throw NoCalendarException()
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, TITLE_TAG + title)
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.DESCRIPTION, withCategory(null, category))
        }
        val uri = resolver.insert(CalendarContract.Events.CONTENT_URI, values)
            ?: throw IOException("Calendar provider rejected the event")
        return ContentUris.parseId(uri).toString()
    }

    /** Returns false if the event no longer exists. */
    fun move(eventId: String, startMillis: Long, endMillis: Long, category: String?): Boolean {
        val uri = eventUri(eventId) ?: return false
        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, endMillis)
        }
        // The provider forbids a selection on item URIs, so check for deletion separately.
        val current = get(eventId) ?: return false
        values.put(CalendarContract.Events.DESCRIPTION, withCategory(current.description, category))
        return resolver.update(uri, values, null, null) > 0
    }

    fun delete(eventId: String) {
        val uri = eventUri(eventId) ?: return
        resolver.delete(uri, null, null)
    }

    /** Returns null if the event was deleted. */
    fun get(eventId: String): StoredEvent? {
        val uri = eventUri(eventId) ?: return null
        val projection = arrayOf(
            CalendarContract.Events.DTSTART, CalendarContract.Events.DTEND, CalendarContract.Events.DESCRIPTION,
        )
        resolver.query(uri, projection, NOT_DELETED, null, null)?.use { c ->
            if (!c.moveToFirst()) return null
            val description = c.getString(2)
            return StoredEvent(
                c.getLong(0), if (c.isNull(1)) null else c.getLong(1),
                parseCategory(description), description,
            )
        }
        return null
    }

    // Ids saved by older versions (Google API ids) aren't numeric; treat those as missing.
    private fun eventUri(eventId: String) =
        eventId.toLongOrNull()?.let { ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, it) }

    private companion object {
        const val CATEGORY_PREFIX = "Category:"

        fun parseCategory(description: String?): String? =
            description?.lineSequence()
                ?.firstOrNull { it.startsWith(CATEGORY_PREFIX) }
                ?.removePrefix(CATEGORY_PREFIX)?.trim()?.ifEmpty { null }

        // Replaces (or removes) our "Category:" line, keeping any other text in the description.
        fun withCategory(description: String?, category: String?): String {
            val others = description.orEmpty().lines().filterNot { it.startsWith(CATEGORY_PREFIX) }
            val lines = if (category.isNullOrBlank()) others else listOf("$CATEGORY_PREFIX $category") + others
            return lines.joinToString("\n").trimEnd()
        }

        const val TITLE_TAG = "[KtC] "
        const val NOT_DELETED = "${CalendarContract.Events.DELETED} = 0"
    }
}
