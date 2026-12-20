package com.monofocus.xposed

import android.content.res.Resources
import android.util.SparseBooleanArray
import android.view.View
import com.monofocus.core.model.BlockTarget

/**
 * Caches resolved Android view resource IDs in SparseBooleanArrays so hot paths like
 * View.setVisibility / onAttachedToWindow never repeatedly call getResourceEntryName().
 */
class ResourceIdBlockCache(
    private val target: BlockTarget,
) {
    private val lock = Any()
    private val knownIds = SparseBooleanArray()
    private val blockedIds = SparseBooleanArray()

    fun shouldHide(view: View): Boolean {
        val id = view.id
        if (id == View.NO_ID || id <= 0) return false

        synchronized(lock) {
            if (knownIds.get(id, false)) {
                return blockedIds.get(id, false)
            }
        }

        val shouldBlock = runCatching {
            val resources: Resources = view.resources ?: return@runCatching false
            val entryName = resources.getResourceEntryName(id)
            ResourceNameMatcher.shouldHideResource(target, entryName)
        }.getOrDefault(false)

        synchronized(lock) {
            knownIds.put(id, true)
            blockedIds.put(id, shouldBlock)
        }
        return shouldBlock
    }
}
