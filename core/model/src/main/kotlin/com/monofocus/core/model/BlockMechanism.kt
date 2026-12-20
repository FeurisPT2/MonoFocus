package com.monofocus.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BlockMechanism {
    ACCESSIBILITY_APP,
    ACCESSIBILITY_BROWSER,
    DNS_VPN,
    LSPOSED_HOOK,
    ROOT_SUSPEND,
    ROOT_FIREWALL,
    MAGISK_HOSTS,
}
