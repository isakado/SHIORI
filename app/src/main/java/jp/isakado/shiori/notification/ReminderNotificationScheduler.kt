package jp.isakado.shiori.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import jp.isakado.shiori.data.model.Reminder
import java.util.Calendar

class ReminderNotificationScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    fun sync(reminders: List<Reminder>) {
        val now = System.currentTimeMillis()
        val scheduledReminders = reminders.filter { reminder ->
            !reminder.isCompleted && notificationTriggerTime(reminder.dueAt) > now
        }
        val scheduledIds = scheduledReminders.mapTo(mutableSetOf(), Reminder::id)
        val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        val previouslyScheduledIds = preferences.getStringSet(SCHEDULED_IDS_KEY, null).orEmpty()

        (previouslyScheduledIds - scheduledIds).forEach(::cancel)
        scheduledReminders.forEach { reminder ->
            val pendingIntent = alarmPendingIntent(reminder.id, reminder.title)
            alarmManager.cancel(pendingIntent)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                notificationTriggerTime(reminder.dueAt),
                pendingIntent,
            )
        }
        preferences.edit().putStringSet(SCHEDULED_IDS_KEY, scheduledIds).apply()
    }

    private fun cancel(id: String) {
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            alarmIntent(id, null),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun alarmPendingIntent(id: String, title: String): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            alarmIntent(id, title),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun alarmIntent(id: String, title: String?): Intent =
        Intent(appContext, ReminderAlarmReceiver::class.java)
            .setAction(ACTION_SHOW_REMINDER)
            .setData(Uri.parse("shiori://reminders/$id"))
            .putExtra(EXTRA_REMINDER_ID, id)
            .apply {
                if (title != null) putExtra(EXTRA_REMINDER_TITLE, title)
            }

    companion object {
        const val ACTION_SHOW_REMINDER = "jp.isakado.shiori.action.SHOW_REMINDER"
        const val EXTRA_REMINDER_ID = "jp.isakado.shiori.extra.REMINDER_ID"
        const val EXTRA_REMINDER_TITLE = "jp.isakado.shiori.extra.REMINDER_TITLE"

        private const val REQUEST_CODE = 0
        private const val PREFERENCES_NAME = "reminder_notifications"
        private const val SCHEDULED_IDS_KEY = "scheduled_reminder_ids"

        internal fun notificationTriggerTime(dueAt: Long): Long =
            Calendar.getInstance().apply {
                timeInMillis = dueAt
                set(Calendar.HOUR_OF_DAY, NOTIFICATION_HOUR)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        internal fun removeScheduledId(context: Context, id: String) {
            val preferences = context.applicationContext.getSharedPreferences(
                PREFERENCES_NAME,
                Context.MODE_PRIVATE,
            )
            preferences.edit()
                .putStringSet(SCHEDULED_IDS_KEY, preferences.getStringSet(SCHEDULED_IDS_KEY, null).orEmpty() - id)
                .apply()
        }
    }
}

private const val NOTIFICATION_HOUR = 9
