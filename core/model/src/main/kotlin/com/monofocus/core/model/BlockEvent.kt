package com.monofocus.core.model

data class BlockEvent(
    val id: Long = 0L,
    val timestampMillis: Long,
    val target: BlockTarget,
    val mechanism: BlockMechanism,
    val packageName: String,
)
