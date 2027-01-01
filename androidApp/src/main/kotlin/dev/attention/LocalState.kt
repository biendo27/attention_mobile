package dev.attention

import android.app.AppOpsManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import androidx.core.net.toUri
import android.os.Process
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import java.time.ZonedDateTime

class AttentionApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Observe revocation while Settings is in front, before a later grant can reuse the cutoff.
        getSystemService(AppOpsManager::class.java).startWatchingMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS, packageName
        ) { _, _ -> refresh(change()) }
    }
}

internal fun now(time: ZonedDateTime = ZonedDateTime.now()): Moment {
    val date = time.toLocalDate()
    return Moment(time.toInstant().toEpochMilli(), date.toEpochDay().toInt(),
        time.hour * 60 + time.minute, date.atStartOfDay(time.zone).toInstant().toEpochMilli(),
        date.plusDays(1).atStartOfDay(time.zone).toInstant().toEpochMilli())
}

internal fun AttentionState.say(en: String, vi: String) = if (language == "vi") vi else en

@Suppress("DEPRECATION")
internal fun Context.granted(access: Access): Boolean = when (access) {
    Access.PROTECTION -> getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.let { service ->
            service.packageName == packageName && service.name == Protection::class.java.name
        } }
    Access.USAGE -> getSystemService(AppOpsManager::class.java)
        .checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) ==
        AppOpsManager.MODE_ALLOWED
    Access.NOTIFICATIONS -> getSystemService(NotificationManager::class.java).let {
        it.areNotificationsEnabled() &&
            it.getNotificationChannel(BUDGET_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }
}

internal fun Context.excludedApps(): Set<String> = buildSet {
    add(packageName)
    addAll(listOf("android", "com.android.systemui", "com.android.phone", "com.android.settings",
        "com.android.emergency", "com.android.server.telecom", "com.android.permissioncontroller",
        "com.google.android.permissioncontroller", "com.google.android.apps.safetyhub"))
    listOf(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
        Intent(Intent.ACTION_DIAL, "tel:".toUri())).forEach { intent ->
        packageManager.queryIntentActivities(intent, 0).forEach { add(it.activityInfo.packageName) }
    }
    getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
}

internal val Context.prefs get() = getSharedPreferences("attention", Context.MODE_PRIVATE)
internal fun Context.state() = decodeState(prefs.getString("snapshot", null))

// All writers run in this process. Keep the disclosure boundary and snapshot in one preference edit.
internal fun Context.change(
    resetHistory: Boolean = false,
    transform: (AttentionState) -> AttentionState = { it },
): AttentionState = synchronized(LocalStateLock) {
    val previous = state()
    val at = now()
    val next = transform(previous.tick(at))
    val since = prefs.getLong("since", 0)
    val cutoff = when {
        !next.usage || !granted(Access.USAGE) -> 0L
        resetHistory || !previous.usage || since == 0L ||
            next.apps[Group.BUDGET] != previous.apps[Group.BUDGET] -> at.nowMs
        else -> since
    }
    if (next != previous || since != cutoff) {
        prefs.edit { putString("snapshot", next.encode()).putLong("since", cutoff) }
        refresh(next)
    }
    next
}

private object LocalStateLock

internal fun Context.refresh(snapshot: AttentionState) {
    GoalWidget.draw(this, snapshot)
    scheduleBudget(snapshot)
}

internal fun Context.launcherChoices(): List<AppChoice> {
    val excluded = excludedApps()
    return packageManager.queryIntentActivities(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .filterNot { it.activityInfo.packageName in excluded }
        .distinctBy { it.activityInfo.packageName }
        .map { AppChoice(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
        .sortedBy { it.label.lowercase() }
}

internal fun Context.isDark(state: AttentionState): Boolean = when (state.appearance) {
    Appearance.LIGHT -> false
    Appearance.DARK -> true
    Appearance.SYSTEM -> resources.configuration.isNightMode()
}

private fun android.content.res.Configuration.isNightMode() =
    uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
