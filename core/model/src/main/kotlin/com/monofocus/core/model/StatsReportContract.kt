package com.monofocus.core.model

object StatsReportContract {
    const val HOST_PACKAGE = "com.monofocus.app"
    const val AUTHORITY = "com.monofocus.app.stats"
    const val METHOD_REPORT_EVENT = "report_block_event"

    const val EXTRA_TARGET = "target"
    const val EXTRA_MECHANISM = "mechanism"
    const val EXTRA_PACKAGE = "package_name"
    const val EXTRA_TIMESTAMP_MS = "timestamp_ms"
}
