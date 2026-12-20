package com.monofocus.core.data.root

import com.monofocus.core.model.RootManagerType

/**
 * Pure Kotlin shell command builder for root enforcement actions.
 * Strictly validates package names and UIDs to prevent command injection.
 */
object RootCommandBuilder {
    private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
    private val COMPONENT_REGEX = Regex("^[a-zA-Z0-9._]+/[a-zA-Z0-9._$]+$")
    private const val FIREWALL_CHAIN = "MONOFOCUS_UID"
    private const val MIN_APP_UID = 10_000
    const val MAGISK_CONFIG_DIR = "/data/adb/monofocus"
    const val MAGISK_CONFIG_FILE = "$MAGISK_CONFIG_DIR/config.env"
    const val MAGISK_MODULE_DIR = "/data/adb/modules/monofocus"
    const val MAGISK_UPDATE_MODULE_DIR = "/data/adb/modules_update/monofocus"
    const val MAGISK_APPLY_SCRIPT = "$MAGISK_MODULE_DIR/apply_hosts.sh"
    const val MAGISK_FALLBACK_APPLY_SCRIPT = "$MAGISK_CONFIG_DIR/apply_hosts.sh"

    fun validatePackageName(packageName: String): String {
        require(packageName.isNotBlank() && PACKAGE_REGEX.matches(packageName)) {
            "Invalid package name: $packageName"
        }
        return packageName
    }

    fun validateComponentName(component: String): String {
        require(component.isNotBlank() && COMPONENT_REGEX.matches(component)) {
            "Invalid component name: $component"
        }
        return component
    }

    fun buildSuspendCommand(packageName: String, suspend: Boolean): String {
        val pkg = validatePackageName(packageName)
        val verb = if (suspend) "suspend" else "unsuspend"
        return "pm $verb --user 0 $pkg"
    }

    fun buildUidFirewallCommands(uid: Int, block: Boolean): List<String> {
        require(uid >= MIN_APP_UID) { "Refusing to modify firewall for system UID: $uid" }
        return if (block) {
            listOf(
                "iptables -N $FIREWALL_CHAIN 2>/dev/null || true",
                "iptables -C OUTPUT -j $FIREWALL_CHAIN 2>/dev/null || iptables -I OUTPUT 1 -j $FIREWALL_CHAIN",
                "iptables -C $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT 2>/dev/null || iptables -A $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT",
                "ip6tables -N $FIREWALL_CHAIN 2>/dev/null || true",
                "ip6tables -C OUTPUT -j $FIREWALL_CHAIN 2>/dev/null || ip6tables -I OUTPUT 1 -j $FIREWALL_CHAIN",
                "ip6tables -C $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT 2>/dev/null || ip6tables -A $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT",
            )
        } else {
            listOf(
                "iptables -D $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT 2>/dev/null || true",
                "ip6tables -D $FIREWALL_CHAIN -m owner --uid-owner $uid -j REJECT 2>/dev/null || true",
            )
        }
    }

    fun buildFlushUidFirewallCommands(): List<String> = listOf(
        "iptables -F $FIREWALL_CHAIN 2>/dev/null || true",
        "ip6tables -F $FIREWALL_CHAIN 2>/dev/null || true",
    )

    fun buildGrantAccessibilityCommands(
        packageName: String,
        serviceComponent: String,
    ): List<String> {
        val pkg = validatePackageName(packageName)
        val comp = validateComponentName(serviceComponent)
        return listOf(
            "appops set $pkg ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || true",
            "CURRENT=\$(settings get secure enabled_accessibility_services); " +
                "case \"\$CURRENT\" in " +
                "*\"$comp\"*) ;; " +
                "\"\"|\"null\") settings put secure enabled_accessibility_services \"$comp\" ;; " +
                "*) settings put secure enabled_accessibility_services \"\$CURRENT:$comp\" ;; " +
                "esac",
            "settings put secure accessibility_enabled 1",
        )
    }

    fun buildSyncMagiskConfigCommands(
        hostsEnabled: Boolean,
        blockActive: Boolean,
    ): List<String> {
        val enabledVal = if (hostsEnabled) "1" else "0"
        val activeVal = if (blockActive) "1" else "0"
        return listOf(
            "mkdir -p $MAGISK_CONFIG_DIR",
            "printf 'HOSTS_ENABLED=%s\\nBLOCK_ACTIVE=%s\\n' '$enabledVal' '$activeVal' > $MAGISK_CONFIG_FILE",
            "if [ -x $MAGISK_APPLY_SCRIPT ]; then sh $MAGISK_APPLY_SCRIPT; elif [ -x $MAGISK_FALLBACK_APPLY_SCRIPT ]; then sh $MAGISK_FALLBACK_APPLY_SCRIPT; fi",
        )
    }

    fun buildDetectRootManagerCommand(): String =
        "if command -v ksud >/dev/null 2>&1 || [ -x /data/adb/ksud ]; then echo KERNELSU; " +
            "elif command -v apd >/dev/null 2>&1 || [ -x /data/adb/apd ]; then echo APATCH; " +
            "elif command -v magisk >/dev/null 2>&1 || [ -x /sbin/magisk ] || [ -x /debug_ramdisk/magisk ]; then echo MAGISK; " +
            "elif [ -d /data/adb/ksu ]; then echo KERNELSU; " +
            "elif [ -d /data/adb/ap ]; then echo APATCH; " +
            "elif [ -d /data/adb/magisk ]; then echo MAGISK; " +
            "else echo GENERIC_SU; fi"

    fun parseRootManagerOutput(lines: List<String>): RootManagerType {
        val tag = lines.firstNotNullOfOrNull { it.trim().takeIf(String::isNotEmpty) }
        return when (tag) {
            "KERNELSU" -> RootManagerType.KERNELSU
            "APATCH" -> RootManagerType.APATCH
            "MAGISK" -> RootManagerType.MAGISK
            else -> RootManagerType.GENERIC_SU
        }
    }
}
