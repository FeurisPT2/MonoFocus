package com.monofocus.service.accessibility

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.monofocus.service.MonoFocusAccessibilityService

object AccessibilityServiceStatus {
    fun isEnabled(context: Context): Boolean {
        val enabledServices = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
        }.getOrNull() ?: return false

        val expected = ComponentName(context, MonoFocusAccessibilityService::class.java)
        val expectedShort = expected.flattenToShortString()
        val expectedFull = expected.flattenToString()

        return enabledServices.split(':').any { entry ->
            entry.equals(expectedShort, ignoreCase = true) ||
                entry.equals(expectedFull, ignoreCase = true)
        }
    }
}
