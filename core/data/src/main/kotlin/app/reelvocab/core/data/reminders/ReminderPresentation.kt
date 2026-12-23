package app.reelvocab.core.data.reminders

enum class ReminderPresentation { Overlay, Notification }

fun reminderPresentation(
    keyguardLocked: Boolean,
    canDrawOverlays: Boolean,
): ReminderPresentation =
    if (!keyguardLocked && canDrawOverlays) {
        ReminderPresentation.Overlay
    } else {
        ReminderPresentation.Notification
    }
