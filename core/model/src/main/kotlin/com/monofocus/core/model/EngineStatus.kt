package com.monofocus.core.model

data class EngineStatus(
    val accessibilityEnabled: Boolean = false,
    val vpnActive: Boolean = false,
    val privateDnsEnabled: Boolean = false,
    val exactAlarmAllowed: Boolean = true,
    val rootAvailable: Boolean = false,
    val rootManagerType: RootManagerType = RootManagerType.NONE,
    val lsposedActive: Boolean = false,
    val magiskModuleInstalled: Boolean = false,
    val tikTokSuspended: Boolean = false,
)
