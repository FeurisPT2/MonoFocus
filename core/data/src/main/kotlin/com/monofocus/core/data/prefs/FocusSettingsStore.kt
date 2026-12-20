package com.monofocus.core.data.prefs

import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.TimedSession
import kotlinx.coroutines.flow.Flow

data class FocusSettings(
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
    val statsCooldownSeconds: Int = 15,
    val operationMode: OperationMode = OperationMode.NON_ROOT,
    val operationModeSelected: Boolean = false,
    val session: TimedSession? = null,
)

interface FocusSettingsStore {
    val settingsFlow: Flow<FocusSettings>

    suspend fun setMasterEnabled(enabled: Boolean)
    suspend fun setSession(session: TimedSession?)
    suspend fun applySchedule(targets: Set<BlockTarget>)
    suspend fun setTargetMode(target: BlockTarget, mode: BlockMode)
    suspend fun setBlockFbWatchUrls(enabled: Boolean)
    suspend fun setBlockToastEnabled(enabled: Boolean)
    suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int? = null)
    suspend fun setRootSuspendTikTok(enabled: Boolean)
    suspend fun setRootUidFirewallTikTok(enabled: Boolean)
    suspend fun setStatsCooldownSeconds(seconds: Int)
    suspend fun setOperationMode(mode: OperationMode)
}
