package com.monofocus.core.data.xposed

import android.content.Context
import android.content.SharedPreferences
import com.monofocus.core.model.FocusConfig
import com.monofocus.core.model.FocusConfigCodec
import com.monofocus.core.model.XposedPrefsContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface ConfigMirror {
    suspend fun sync(
        config: FocusConfig,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean

    fun isLsposedModuleActive(): Boolean

    fun readLastSyncedConfig(): FocusConfig?
}

/**
 * Mirrors FocusConfig (including serialized ScheduleRule JSON) into a single SharedPreferences file.
 * Uses MODE_WORLD_READABLE when LSPosed hooks MonoFocus (which also serves as the reliable
 * active-module probe), falling back to MODE_PRIVATE on stock/non-root Android 7+.
 */
class XposedConfigMirror(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ConfigMirror {
    private val appContext: Context = context.applicationContext

    override suspend fun sync(config: FocusConfig, nowMillis: Long): Boolean =
        withContext(ioDispatcher) {
            // The hook only needs times, days and targets. Keep user-written rule names private.
            val encoded = FocusConfigCodec.encode(
                config.copy(schedules = config.schedules.map { it.copy(name = "") }),
            )
            openPrefs().edit()
                .putString(XposedPrefsContract.KEY_CONFIG_JSON, encoded)
                .putLong(XposedPrefsContract.KEY_UPDATED_AT_MS, nowMillis)
                .commit()
        }

    override fun isLsposedModuleActive(): Boolean =
        runCatching { openWorldReadablePrefs() }.isSuccess

    override fun readLastSyncedConfig(): FocusConfig? {
        val raw = runCatching {
            openPrefs().getString(XposedPrefsContract.KEY_CONFIG_JSON, null)
        }.getOrNull()
        return FocusConfigCodec.decode(raw)
    }

    private fun openPrefs(): SharedPreferences =
        runCatching { openWorldReadablePrefs() }
            .getOrElse {
                appContext.getSharedPreferences(XposedPrefsContract.PREFS_NAME, Context.MODE_PRIVATE)
            }

    @Suppress("DEPRECATION")
    private fun openWorldReadablePrefs(): SharedPreferences =
        appContext.getSharedPreferences(XposedPrefsContract.PREFS_NAME, Context.MODE_WORLD_READABLE)
}
