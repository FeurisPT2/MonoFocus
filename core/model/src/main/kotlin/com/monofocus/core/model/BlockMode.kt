package com.monofocus.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BlockMode {
    ALWAYS,
    SCHEDULED,
    DISABLED,
}
