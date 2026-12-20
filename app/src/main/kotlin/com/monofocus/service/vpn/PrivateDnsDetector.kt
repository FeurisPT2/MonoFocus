package com.monofocus.service.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings

data class PrivateDnsStatus(
    val mode: String,
    val isPrivateDnsActive: Boolean,
    val specifier: String?,
)

class PrivateDnsDetector(
    context: Context,
) {
    private val appContext = context.applicationContext

    fun inspect(): PrivateDnsStatus {
        val mode = runCatching {
            Settings.Global.getString(appContext.contentResolver, KEY_PRIVATE_DNS_MODE)
        }.getOrNull().orEmpty().ifBlank { MODE_OPPORTUNISTIC }

        val specifier = runCatching {
            Settings.Global.getString(appContext.contentResolver, KEY_PRIVATE_DNS_SPECIFIER)
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val linkPrivateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val cm = appContext.getSystemService(ConnectivityManager::class.java)
                val active = cm?.activeNetwork ?: return@runCatching false
                cm.getLinkProperties(active)?.isPrivateDnsActive == true
            }.getOrDefault(false)
        } else {
            false
        }

        val isActive = mode.equals(MODE_HOSTNAME, ignoreCase = true) || linkPrivateDnsActive
        return PrivateDnsStatus(
            mode = mode,
            isPrivateDnsActive = isActive,
            specifier = specifier,
        )
    }

    companion object {
        const val KEY_PRIVATE_DNS_MODE = "private_dns_mode"
        const val KEY_PRIVATE_DNS_SPECIFIER = "private_dns_specifier"
        const val MODE_OFF = "off"
        const val MODE_OPPORTUNISTIC = "opportunistic"
        const val MODE_HOSTNAME = "hostname"
    }
}
