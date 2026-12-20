package com.monofocus.service.accessibility

import java.util.concurrent.atomic.AtomicReference

/** Stores the latest sanitized Accessibility node dump for the Engine diagnostic screen. */
class DiagnosticSnapshotStore {
    private val latestDump = AtomicReference<String?>(null)

    fun update(sanitizedDump: String) {
        latestDump.set(sanitizedDump)
    }

    fun getLatest(): String? = latestDump.get()

    fun clear() {
        latestDump.set(null)
    }
}
