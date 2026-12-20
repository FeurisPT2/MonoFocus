package com.monofocus.core.data.root

import com.monofocus.core.model.RootManagerType
import com.monofocus.core.model.TargetPackages

/**
 * Pure Kotlin shell command builder for root enforcement actions.
 * Strictly validates package names and UIDs to prevent command injection.
 */
object RootCommandBuilder {
    private val PACKAGE_REGEX = Regex("^[a-zA-Z0-9._]+$")
    private val COMPONENT_REGEX = Regex("^[a-zA-Z0-9._]+/[a-zA-Z0-9._$]+$")
    private const val FIREWALL_CHAIN = "MONOFOCUS_UID"
    private val OWNER_APP_UIDS = 10_000..19_999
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

    fun ownerPackageState(packageName: String): String =
        "dumpsys package ${validatePackageName(packageName)} | grep -m 1 '^[[:space:]]*User 0:'"

    /** Normal schedule changes must leave suspensions by other tools alone. */
    fun buildManagedSuspendCommand(
        packageName: String,
        uid: Int?,
        suspend: Boolean,
        emergency: Boolean = false,
    ): String {
        require(packageName in TargetPackages.TIKTOK_PACKAGES)
        require(!emergency || !suspend)
        val marker = "$MAGISK_CONFIG_DIR/suspended.$packageName"
        if (uid == null) return "rm -f $marker"
        require(uid in OWNER_APP_UIDS)
        val cmd = buildSuspendCommand(packageName, suspend)
        val state = ownerPackageState(packageName)
        // Each command runs in its own subshell. UID changes invalidate old
        // ownership records, including after uninstalling and reinstalling.
        val checkMarker = "if [ -f $marker ] && [ \"\$(cat $marker)\" != '$uid' ]; then rm -f $marker || exit 1; fi"
        val apply = if (suspend) {
            """
            case "${'$'}STATE" in
              *suspended=true*) exit 0 ;;
              *suspended=false*) ;;
              *) exit 1 ;;
            esac
            umask 077
            mkdir -p $MAGISK_CONFIG_DIR && printf '%s\n' '$uid' > $marker || exit 1
            $cmd && $state | grep -q 'suspended=true' || { rm -f $marker; exit 1; }
            """.trimIndent()
        } else {
            """
            case "${'$'}STATE" in
              *suspended=true*) $cmd && $state | grep -q 'suspended=false' || exit 1 ;;
              *suspended=false*) ;;
              *) exit 1 ;;
            esac
            rm -f $marker
            """.trimIndent()
        }
        val guard = if (suspend || emergency) "" else "[ -f $marker ] || exit 0; "
        return "( $checkMarker; ${guard}STATE=\$($state) || exit 1; $apply )"
    }

    fun buildUidFirewallCommands(uid: Int, block: Boolean): List<String> {
        require(uid in OWNER_APP_UIDS) { "Only Android owner app UIDs may be blocked" }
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

    // Rebuild this one private chain to remove obsolete UIDs even when all
    // targets have been uninstalled. Never flush OUTPUT or another app's chain.
    fun buildFirewallSyncCommands(uids: Set<Int>): List<String> {
        require(uids.all { it in OWNER_APP_UIDS })
        return listOf("iptables", "ip6tables").map { tool ->
            if (uids.isEmpty()) {
                "if $tool -S $FIREWALL_CHAIN >/dev/null 2>&1; then " +
                    "$tool -F $FIREWALL_CHAIN && " +
                    "while $tool -D OUTPUT -j $FIREWALL_CHAIN 2>/dev/null; do :; done && " +
                    "$tool -X $FIREWALL_CHAIN; fi"
            } else {
                val rules = uids.joinToString(" && ") {
                    "$tool -A $FIREWALL_CHAIN -m owner --uid-owner $it -j REJECT"
                }
                "( $tool -S $FIREWALL_CHAIN >/dev/null 2>&1 || $tool -N $FIREWALL_CHAIN ) && " +
                    "$tool -F $FIREWALL_CHAIN && $rules && " +
                    "( $tool -C OUTPUT -j $FIREWALL_CHAIN 2>/dev/null || $tool -I OUTPUT 1 -j $FIREWALL_CHAIN )"
            }
        }
    }

    /** Preserve failure status across commands without exiting libsu's shared shell. */
    fun buildBatch(commands: List<String>, independent: Boolean): String {
        require(commands.isNotEmpty())
        return if (independent) {
            commands.joinToString("; ", prefix = "( status=0; ", postfix = "; exit \"\$status\" )") {
                "( $it ) || status=1"
            }
        } else {
            commands.joinToString(" && ") { "( $it )" }
        }
    }

    fun buildGrantAccessibilityCommands(
        packageName: String,
        serviceComponent: String,
    ): List<String> {
        val pkg = validatePackageName(packageName)
        val comp = validateComponentName(serviceComponent)
        return listOf(
            "if [ \"\$(getprop ro.build.version.sdk)\" -ge 33 ]; then appops set --user 0 $pkg ACCESS_RESTRICTED_SETTINGS allow 2>/dev/null || true; fi",
            "CURRENT=\$(settings --user 0 get secure enabled_accessibility_services) && " +
                "case \":\$CURRENT:\" in " +
                "*':$comp:'*) ;; " +
                "'::'|':null:') settings --user 0 put secure enabled_accessibility_services '$comp' ;; " +
                "*) settings --user 0 put secure enabled_accessibility_services \"\$CURRENT:\"'$comp' ;; " +
                "esac",
            "settings --user 0 put secure accessibility_enabled 1",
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
            "umask 077; printf 'HOSTS_ENABLED=%s\\nBLOCK_ACTIVE=%s\\n' '$enabledVal' '$activeVal' > $MAGISK_CONFIG_FILE.\$\$ && " +
                "mv -f $MAGISK_CONFIG_FILE.\$\$ $MAGISK_CONFIG_FILE",
            "if [ -x $MAGISK_APPLY_SCRIPT ]; then sh $MAGISK_APPLY_SCRIPT; " +
                "elif [ -x $MAGISK_FALLBACK_APPLY_SCRIPT ]; then sh $MAGISK_FALLBACK_APPLY_SCRIPT; else exit 1; fi",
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
