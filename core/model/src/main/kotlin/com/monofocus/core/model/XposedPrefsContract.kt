package com.monofocus.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object XposedPrefsContract {
    const val PREFS_NAME = "monofocus_xposed_prefs"
    const val KEY_CONFIG_JSON = "focus_config_json"
    const val KEY_UPDATED_AT_MS = "updated_at_ms"
}

object FocusConfigCodec {
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(config: FocusConfig): String = json.encodeToString(config)

    fun decode(raw: String?): FocusConfig? {
        if (raw.isNullOrBlank()) return null
        return runCatching { json.decodeFromString<FocusConfig>(raw) }.getOrNull()
    }
}
