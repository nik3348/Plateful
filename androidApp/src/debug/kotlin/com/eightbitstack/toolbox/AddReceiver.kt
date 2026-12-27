package com.eightbitstack.toolbox

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.LocalDate

/** Debug builds only: lets `toolbox-add` add items over adb. The manifest limits callers to the adb shell. */
class AddReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AndroidContext.applicationContext = context.applicationContext
        val result = addFromCommand(sharedRepository, intent::getStringExtra)
        // The app's own listener does this only while a screen is open
        ReminderScheduler.sync(context, sharedRepository.state)
        ExpiryScheduler.sync(context, sharedRepository.state)
        setResult(Activity.RESULT_OK, result, null)
    }
}

internal fun addFromCommand(repo: ToolboxRepository, extra: (String) -> String?): String {
    val name = extra("name")?.trim().orEmpty()
    if (name.isEmpty()) return "error: name is empty"
    when (val type = extra("type")) {
        "shopping" -> repo.addShoppingItem(name, extra("qty").orEmpty())
        "fridge" -> {
            val expiry = extra("expiry") ?: DateUtils.getTodayPlusDays(5)
            val location = extra("location") ?: "fridge"
            if (runCatching { LocalDate.parse(expiry) }.isFailure) return "error: expiry must be YYYY-MM-DD"
            if (location !in listOf("fridge", "freezer", "pantry")) return "error: unknown location $location"
            repo.addFridge(name, extra("qty") ?: "1", expiry, location)
        }
        "reminder" -> {
            val time = extra("time").orEmpty()
            val repeat = extra("repeat").orEmpty()
            if (!Regex("([01]\\d|2[0-3]):[0-5]\\d").matches(time)) return "error: time must be HH:MM"
            if (repeat !in listOf("", "daily", "weekdays", "weekly", "monthly")) return "error: unknown repeat $repeat"
            repo.addReminder(name, time, repeat, "banner")
        }
        else -> return "error: unknown type $type"
    }
    return "ok: added $name"
}
