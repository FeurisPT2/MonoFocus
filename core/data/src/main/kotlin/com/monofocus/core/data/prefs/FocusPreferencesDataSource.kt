package com.monofocus.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.OperationMode
import com.monofocus.core.model.TimedSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.focusSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "monofocus_settings",
)

class FocusPreferencesDataSource(
    context: Context,
) : FocusSettingsStore {
    private val dataStore: DataStore<Preferences> = context.applicationContext.focusSettingsDataStore

    override val settingsFlow: Flow<FocusSettings> = dataStore.data.map { prefs ->
        FocusSettings(
            masterEnabled = prefs[KEY_MASTER_ENABLED] ?: true,
            targetModes = mapOf(
                BlockTarget.YOUTUBE_SHORTS to decodeMode(prefs[KEY_MODE_YOUTUBE]),
                BlockTarget.TIKTOK to decodeMode(prefs[KEY_MODE_TIKTOK]),
                BlockTarget.FACEBOOK_REELS to decodeMode(prefs[KEY_MODE_FACEBOOK]),
            ),
            blockFbWatchUrls = prefs[KEY_BLOCK_FB_WATCH] ?: false,
            blockToastEnabled = prefs[KEY_BLOCK_TOAST] ?: true,
            strictModeEnabled = prefs[KEY_STRICT_MODE] ?: false,
            strictCooldownSeconds = (prefs[KEY_STRICT_COOLDOWN_SEC] ?: DEFAULT_STRICT_COOLDOWN_SEC)
                .coerceIn(MIN_STRICT_COOLDOWN_SEC, MAX_STRICT_COOLDOWN_SEC),
            rootSuspendTikTok = prefs[KEY_ROOT_SUSPEND_TIKTOK] ?: false,
            rootUidFirewallTikTok = prefs[KEY_ROOT_UID_FIREWALL_TIKTOK] ?: false,
            statsCooldownSeconds = (prefs[KEY_STATS_COOLDOWN_SEC] ?: DEFAULT_STATS_COOLDOWN_SEC)
                .coerceIn(MIN_STATS_COOLDOWN_SEC, MAX_STATS_COOLDOWN_SEC),
            operationMode = decodeOperationMode(prefs[KEY_OPERATION_MODE]),
            operationModeSelected = prefs[KEY_OPERATION_MODE_SELECTED] ?: false,
            session = prefs[KEY_SESSION_END]?.let { end ->
                TimedSession(
                    targets = BlockTarget.entries.filterTo(mutableSetOf()) {
                        it.name in prefs[KEY_SESSION_TARGETS].orEmpty()
                    },
                    block = prefs[KEY_SESSION_BLOCK] ?: true,
                    startedAtMillis = prefs[KEY_SESSION_START] ?: end,
                    endsAtMillis = end,
                )
            },
        )
    }

    override suspend fun setMasterEnabled(enabled: Boolean) {
        dataStore.edit {
            it[KEY_MASTER_ENABLED] = enabled
            if (!enabled) it.clearSession()
        }
    }

    private fun MutablePreferences.clearSession() {
        remove(KEY_SESSION_START)
        remove(KEY_SESSION_END)
        remove(KEY_SESSION_TARGETS)
        remove(KEY_SESSION_BLOCK)
    }

    override suspend fun setSession(session: TimedSession?) {
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.clearSession()
            } else if (prefs[KEY_MASTER_ENABLED] != false) {
                prefs[KEY_SESSION_START] = session.startedAtMillis
                prefs[KEY_SESSION_END] = session.endsAtMillis
                prefs[KEY_SESSION_TARGETS] = session.targets.map { it.name }.toSet()
                prefs[KEY_SESSION_BLOCK] = session.block
            }
        }
    }

    override suspend fun applySchedule(targets: Set<BlockTarget>) {
        dataStore.edit { prefs ->
            targets.forEach { prefs[modeKeyFor(it)] = BlockMode.SCHEDULED.name }
        }
    }

    override suspend fun setTargetMode(target: BlockTarget, mode: BlockMode) {
        dataStore.edit { it[modeKeyFor(target)] = mode.name }
    }

    override suspend fun setBlockFbWatchUrls(enabled: Boolean) {
        dataStore.edit { it[KEY_BLOCK_FB_WATCH] = enabled }
    }

    override suspend fun setBlockToastEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_BLOCK_TOAST] = enabled }
    }

    override suspend fun setStrictMode(enabled: Boolean, cooldownSeconds: Int?) {
        dataStore.edit { prefs ->
            prefs[KEY_STRICT_MODE] = enabled
            if (cooldownSeconds != null) {
                prefs[KEY_STRICT_COOLDOWN_SEC] =
                    cooldownSeconds.coerceIn(MIN_STRICT_COOLDOWN_SEC, MAX_STRICT_COOLDOWN_SEC)
            }
        }
    }

    override suspend fun setRootSuspendTikTok(enabled: Boolean) {
        dataStore.edit { it[KEY_ROOT_SUSPEND_TIKTOK] = enabled }
    }

    override suspend fun setRootUidFirewallTikTok(enabled: Boolean) {
        dataStore.edit { it[KEY_ROOT_UID_FIREWALL_TIKTOK] = enabled }
    }

    override suspend fun setStatsCooldownSeconds(seconds: Int) {
        dataStore.edit {
            it[KEY_STATS_COOLDOWN_SEC] =
                seconds.coerceIn(MIN_STATS_COOLDOWN_SEC, MAX_STATS_COOLDOWN_SEC)
        }
    }

    override suspend fun setOperationMode(mode: OperationMode) {
        dataStore.edit { prefs ->
            prefs[KEY_OPERATION_MODE] = mode.name
            prefs[KEY_OPERATION_MODE_SELECTED] = true
        }
    }

    private fun modeKeyFor(target: BlockTarget): Preferences.Key<String> = when (target) {
        BlockTarget.YOUTUBE_SHORTS -> KEY_MODE_YOUTUBE
        BlockTarget.TIKTOK -> KEY_MODE_TIKTOK
        BlockTarget.FACEBOOK_REELS -> KEY_MODE_FACEBOOK
    }

    private fun decodeMode(raw: String?): BlockMode =
        raw?.let { runCatching { BlockMode.valueOf(it) }.getOrNull() } ?: BlockMode.ALWAYS

    private fun decodeOperationMode(raw: String?): OperationMode =
        raw?.let { runCatching { OperationMode.valueOf(it) }.getOrNull() } ?: OperationMode.NON_ROOT

    private companion object {
        val KEY_MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val KEY_SESSION_START = longPreferencesKey("session_start")
        val KEY_SESSION_END = longPreferencesKey("session_end")
        val KEY_SESSION_TARGETS = stringSetPreferencesKey("session_targets")
        val KEY_SESSION_BLOCK = booleanPreferencesKey("session_block")
        val KEY_MODE_YOUTUBE = stringPreferencesKey("mode_youtube_shorts")
        val KEY_MODE_TIKTOK = stringPreferencesKey("mode_tiktok")
        val KEY_MODE_FACEBOOK = stringPreferencesKey("mode_facebook_reels")
        val KEY_BLOCK_FB_WATCH = booleanPreferencesKey("block_fb_watch_urls")
        val KEY_BLOCK_TOAST = booleanPreferencesKey("block_toast_enabled")
        val KEY_STRICT_MODE = booleanPreferencesKey("strict_mode_enabled")
        val KEY_STRICT_COOLDOWN_SEC = intPreferencesKey("strict_cooldown_sec")
        val KEY_ROOT_SUSPEND_TIKTOK = booleanPreferencesKey("root_suspend_tiktok")
        val KEY_ROOT_UID_FIREWALL_TIKTOK = booleanPreferencesKey("root_uid_firewall_tiktok")
        val KEY_STATS_COOLDOWN_SEC = intPreferencesKey("stats_cooldown_sec")
        val KEY_OPERATION_MODE = stringPreferencesKey("operation_mode")
        val KEY_OPERATION_MODE_SELECTED = booleanPreferencesKey("operation_mode_selected")

        const val DEFAULT_STRICT_COOLDOWN_SEC = 20
        const val MIN_STRICT_COOLDOWN_SEC = 15
        const val MAX_STRICT_COOLDOWN_SEC = 30

        const val DEFAULT_STATS_COOLDOWN_SEC = 15
        const val MIN_STATS_COOLDOWN_SEC = 10
        const val MAX_STATS_COOLDOWN_SEC = 30
    }
}
