package com.monofocus.core.model

import kotlinx.serialization.Serializable

@Serializable
data class FocusConfig(
    val masterEnabled: Boolean = true,
    val targetModes: Map<BlockTarget, BlockMode> = mapOf(
        BlockTarget.YOUTUBE_SHORTS to BlockMode.ALWAYS,
        BlockTarget.TIKTOK to BlockMode.ALWAYS,
        BlockTarget.FACEBOOK_REELS to BlockMode.ALWAYS,
    ),
    val blockFbWatchUrls: Boolean = false,
    val blockToastEnabled: Boolean = true,
    val strictModeEnabled: Boolean = false,
    val strictCooldownSeconds: Int = 20,
    val rootSuspendTikTok: Boolean = false,
    val rootUidFirewallTikTok: Boolean = false,
    val schedules: List<ScheduleRule> = emptyList(),
    val operationMode: OperationMode = OperationMode.NON_ROOT,
    val operationModeSelected: Boolean = false,
    val statsCooldownSeconds: Int = 15,
    val session: TimedSession? = null,
)

/** An overlay on the usual modes. Deadlines survive process death and changes of time zone. */
@Serializable
data class TimedSession(
    val targets: Set<BlockTarget>,
    val block: Boolean,
    val startedAtMillis: Long,
    val endsAtMillis: Long,
) {
    fun isActive(nowMillis: Long): Boolean =
        targets.isNotEmpty() && nowMillis in startedAtMillis until endsAtMillis
}
