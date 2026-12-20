package app.shutterproof.ui.common

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import app.shutterproof.R
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** Locale-aware times that follow the phone's 12/24-hour setting. */
object TimeFormat {
    private fun format(context: Context, skeleton: String, millis: Long): String {
        val hours = if (DateFormat.is24HourFormat(context)) "Hm" else "hm"
        return android.icu.text.DateFormat
            .getInstanceForSkeleton(skeleton + hours, Locale.getDefault())
            .format(Date(millis))
    }

    /** "08:12" or "8:12 AM". */
    fun time(context: Context, millis: Long): String = format(context, "", millis)

    /** "Today 08:12", "Yesterday 23:40", "Sat 22:10" or "12 Dec 18:40". */
    fun dayTime(context: Context, millis: Long, now: Long): String = when (daysBetween(millis, now)) {
        0L -> context.getString(R.string.day_and_time, context.getString(R.string.day_today), time(context, millis))
        1L -> context.getString(R.string.day_and_time, context.getString(R.string.day_yesterday), time(context, millis))
        in 2L..6L -> format(context, "EEE", millis)
        else -> format(context, "dMMM", millis)
    }

    /**
     * Always names the day ("Sun 08:12"), so a widget that missed an update can't pass
     * yesterday's check off as today's.
     */
    fun widgetTime(context: Context, millis: Long, now: Long): String =
        if (daysBetween(millis, now) in 0L..6L) format(context, "EEE", millis) else format(context, "dMMM", millis)

    /** Just the day for [widgetTime]: "Sun" or "12 Dec". */
    fun widgetDay(context: Context, millis: Long, now: Long): String {
        val skeleton = if (daysBetween(millis, now) in 0L..6L) "EEE" else "dMMM"
        return android.icu.text.DateFormat.getInstanceForSkeleton(skeleton, Locale.getDefault()).format(Date(millis))
    }

    /** "just now", "5 minutes ago", "3 hours ago". */
    fun relative(context: Context, millis: Long, now: Long): String =
        if (abs(now - millis) < DateUtils.MINUTE_IN_MILLIS) {
            context.getString(R.string.just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(millis, now, DateUtils.MINUTE_IN_MILLIS).toString()
        }

    /** An hour of the day as a time, for the "new day starts at" setting. */
    fun hourOfDay(context: Context, hour: Int): String {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        return time(context, calendar.timeInMillis)
    }

    private fun daysBetween(millis: Long, now: Long): Long {
        val zone = ZoneId.systemDefault()
        return ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(millis).atZone(zone).toLocalDate(),
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate(),
        )
    }
}
