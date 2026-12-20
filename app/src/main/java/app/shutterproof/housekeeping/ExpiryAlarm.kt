package app.shutterproof.housekeeping

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

/**
 * One inexact alarm for the next proof to expire. No exact-alarm permission is needed:
 * screens and widgets never show an expired proof as current, so a few minutes' delay in
 * deleting it is harmless.
 */
object ExpiryAlarm {
    fun schedule(context: Context, atMillis: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ExpiryReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (atMillis == null) {
            alarms.cancel(intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, intent)
        }
    }
}
