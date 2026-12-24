package app.reelvocab.reminders

import android.content.Context
import android.content.SharedPreferences
import android.text.format.DateFormat
import app.reelvocab.core.data.reminders.ReminderSettings
import app.reelvocab.core.data.reminders.ReminderTimeFormat as CoreReminderTimeFormat
import app.reelvocab.core.data.reminders.validated
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.Locale

enum class ReminderTimeFormat { TwelveHour, TwentyFourHour }

object ReminderPrefs {

    private const val PREFS = "reminders"
    private const val KEY_MORNING_ENABLED = "morning_enabled"
    private const val KEY_MORNING_HOUR = "morning_hour"
    private const val KEY_MORNING_MINUTE = "morning_minute"
    private const val KEY_FULL_SCREEN = "morning_full_screen"
    private const val KEY_TIME_FORMAT = "reminder_time_format"
    private const val KEY_SETTINGS_V2 = "reminder_settings_v2"
    private const val KEY_SETTINGS_MIGRATED = "reminder_settings_migrated"
    private const val KEY_TIME_EXPLICIT = "reminder_time_explicit"
    private const val KEY_ARMED_SETTINGS = "reminder_armed_settings"
    private const val KEY_ARMED_ZONE = "reminder_armed_zone"
    private const val KEY_LATE_TIP_DISMISSED = "reminder_late_tip_dismissed"

    const val DEFAULT_HOUR = 9
    const val DEFAULT_MINUTE = 0

    fun settings(context: Context): ReminderSettings {
        val prefs = prefs(context)
        migrateIfNeeded(prefs)
        return prefs.getString(KEY_SETTINGS_V2, null)?.let(::decode) ?: ReminderSettings()
    }

    fun saveSettings(context: Context, settings: ReminderSettings) {
        prefs(context)
            .edit()
            .putString(KEY_SETTINGS_V2, encode(settings.validated()))
            .putBoolean(KEY_SETTINGS_MIGRATED, true)
            .apply()
    }

    fun isEnabled(context: Context): Boolean = settings(context).enabled

    fun setEnabled(context: Context, enabled: Boolean) {
        saveSettings(context, settings(context).copy(enabled = enabled))
    }

    fun hour(context: Context): Int =
        settings(context).times.firstOrNull()?.hour ?: DEFAULT_HOUR

    fun minute(context: Context): Int =
        settings(context).times.firstOrNull()?.minute ?: DEFAULT_MINUTE

    fun setTime(context: Context, hour: Int, minute: Int) {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        saveSettings(context, settings(context).copy(times = listOf(time)))
        prefs(context).edit().putBoolean(KEY_TIME_EXPLICIT, true).apply()
    }

    fun hasExplicitTime(context: Context): Boolean {
        settings(context)
        return prefs(context).getBoolean(KEY_TIME_EXPLICIT, false)
    }

    fun timeFormat(context: Context): ReminderTimeFormat =
        when (settings(context).timeFormat) {
            CoreReminderTimeFormat.H24 -> ReminderTimeFormat.TwentyFourHour
            CoreReminderTimeFormat.H12 -> ReminderTimeFormat.TwelveHour
            CoreReminderTimeFormat.System -> if (isSystem24Hour(context)) {
                ReminderTimeFormat.TwentyFourHour
            } else {
                ReminderTimeFormat.TwelveHour
            }
        }

    fun is24Hour(context: Context): Boolean =
        when (settings(context).timeFormat) {
            CoreReminderTimeFormat.H24 -> true
            CoreReminderTimeFormat.H12 -> false
            CoreReminderTimeFormat.System -> isSystem24Hour(context)
        }

    fun setTimeFormat(context: Context, format: ReminderTimeFormat) {
        val mapped = when (format) {
            ReminderTimeFormat.TwelveHour -> CoreReminderTimeFormat.H12
            ReminderTimeFormat.TwentyFourHour -> CoreReminderTimeFormat.H24
        }
        saveSettings(context, settings(context).copy(timeFormat = mapped))
    }

    fun fullScreen(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FULL_SCREEN, true)

    fun setFullScreen(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FULL_SCREEN, enabled).apply()
    }

    fun timeLabel(context: Context): String =
        formatTime(hour(context), minute(context), is24Hour(context))

    fun formatTime(hour: Int, minute: Int, is24Hour: Boolean): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        if (is24Hour) {
            return String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)
        }
        val suffix = if (safeHour < 12) "AM" else "PM"
        val displayHour = when (val twelve = safeHour % 12) {
            0 -> 12
            else -> twelve
        }
        return String.format(Locale.US, "%d:%02d %s", displayHour, safeMinute, suffix)
    }

    fun lateTipDismissed(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LATE_TIP_DISMISSED, false)

    fun dismissLateTip(context: Context) {
        prefs(context).edit().putBoolean(KEY_LATE_TIP_DISMISSED, true).apply()
    }

    fun armedSettingsFingerprint(context: Context): String? =
        prefs(context).getString(KEY_ARMED_SETTINGS, null)

    fun armedZoneId(context: Context): String? =
        prefs(context).getString(KEY_ARMED_ZONE, null)

    fun recordArmed(context: Context, settings: ReminderSettings, zoneId: String) {
        prefs(context)
            .edit()
            .putString(KEY_ARMED_SETTINGS, encode(settings.validated()))
            .putString(KEY_ARMED_ZONE, zoneId)
            .apply()
    }

    fun currentSettingsFingerprint(context: Context): String =
        encode(settings(context).validated())

    private fun isSystem24Hour(context: Context): Boolean =
        DateFormat.is24HourFormat(context)

    private fun migrateIfNeeded(prefs: SharedPreferences) {
        if (prefs.getBoolean(KEY_SETTINGS_MIGRATED, false)) return

        val hadLegacy = prefs.contains(KEY_MORNING_ENABLED) ||
            prefs.contains(KEY_MORNING_HOUR) ||
            prefs.contains(KEY_MORNING_MINUTE) ||
            prefs.contains(KEY_TIME_FORMAT) ||
            prefs.contains(KEY_FULL_SCREEN)

        val explicitTime = prefs.contains(KEY_MORNING_HOUR) ||
            prefs.contains(KEY_MORNING_MINUTE)

        val migrated = if (hadLegacy) {
            val legacyFormat = prefs.getString(KEY_TIME_FORMAT, null)
            val coreFormat = when (legacyFormat) {
                ReminderTimeFormat.TwentyFourHour.name -> CoreReminderTimeFormat.H24
                else -> CoreReminderTimeFormat.H12
            }
            val time = LocalTime.of(
                prefs.getInt(KEY_MORNING_HOUR, DEFAULT_HOUR).coerceIn(0, 23),
                prefs.getInt(KEY_MORNING_MINUTE, DEFAULT_MINUTE).coerceIn(0, 59),
            )
            ReminderSettings(
                enabled = prefs.getBoolean(KEY_MORNING_ENABLED, false),
                timeFormat = coreFormat,
                times = listOf(time),
                minDue = 5,
            ).validated()
        } else {
            ReminderSettings().validated()
        }

        val editor = prefs.edit()
            .putString(KEY_SETTINGS_V2, encode(migrated))
            .putBoolean(KEY_SETTINGS_MIGRATED, true)
            .putBoolean(KEY_TIME_EXPLICIT, explicitTime)
            .remove(KEY_MORNING_ENABLED)
            .remove(KEY_MORNING_HOUR)
            .remove(KEY_MORNING_MINUTE)
            .remove(KEY_TIME_FORMAT)
        editor.apply()
    }

    private fun encode(settings: ReminderSettings): String {
        val s = settings.validated()
        return listOf(
            "v2",
            s.enabled.toString(),
            s.timeFormat.name,
            s.times.joinToString(",") { it.toString() },
            s.days.sortedBy { it.value }.joinToString(",") { it.name },
            s.quietStart.toString(),
            s.quietEnd.toString(),
            s.minDue.toString(),
            s.maxPerDay.toString(),
            s.skipIfReviewedToday.toString(),
            s.streakProtection.toString(),
            s.adaptive.toString(),
            s.whenNothingDue.name,
            s.dueAlerts.toString(),
            s.dueAlertMin.toString(),
            s.dueAlertMaxPerDay.toString(),
            s.dueAlertGapHours.toString(),
            s.dueAlertBatchMinutes.toString(),
        ).joinToString("|")
    }

    private fun decode(value: String): ReminderSettings? {
        val parts = value.split('|')
        if (parts.size < 18 || parts[0] != "v2") return null
        return runCatching {
            ReminderSettings(
                enabled = parts[1].toBoolean(),
                timeFormat = CoreReminderTimeFormat.valueOf(parts[2]),
                times = parts[3]
                    .split(',')
                    .filter { it.isNotBlank() }
                    .map(LocalTime::parse),
                days = parts[4]
                    .split(',')
                    .filter { it.isNotBlank() }
                    .map(DayOfWeek::valueOf)
                    .toSet(),
                quietStart = LocalTime.parse(parts[5]),
                quietEnd = LocalTime.parse(parts[6]),
                minDue = parts[7].toInt(),
                maxPerDay = parts[8].toInt(),
                skipIfReviewedToday = parts[9].toBoolean(),
                streakProtection = parts[10].toBoolean(),
                adaptive = parts[11].toBoolean(),
                whenNothingDue = app.reelvocab.core.data.reminders.NothingDuePolicy.valueOf(parts[12]),
                dueAlerts = parts[13].toBoolean(),
                dueAlertMin = parts[14].toInt(),
                dueAlertMaxPerDay = parts[15].toInt(),
                dueAlertGapHours = parts[16].toInt(),
                dueAlertBatchMinutes = parts[17].toInt(),
            ).validated()
        }.getOrNull()
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
