package com.monofocus.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.monofocus.core.model.BlockEvent
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget

@Entity(
    tableName = "block_events",
    indices = [
        Index(value = ["timestampMillis"]),
        Index(value = ["target", "timestampMillis"]),
    ],
)
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val timestampMillis: Long,
    val target: String,
    val mechanism: String,
    val packageName: String,
)

fun BlockEventEntity.toDomain(): BlockEvent? {
    val parsedTarget = runCatching { BlockTarget.valueOf(target) }.getOrNull() ?: return null
    val parsedMechanism = runCatching { BlockMechanism.valueOf(mechanism) }.getOrNull() ?: return null
    return BlockEvent(
        id = id,
        timestampMillis = timestampMillis,
        target = parsedTarget,
        mechanism = parsedMechanism,
        packageName = packageName,
    )
}

fun BlockEvent.toEntity(): BlockEventEntity = BlockEventEntity(
    id = id,
    timestampMillis = timestampMillis,
    target = target.name,
    mechanism = mechanism.name,
    packageName = packageName,
)
