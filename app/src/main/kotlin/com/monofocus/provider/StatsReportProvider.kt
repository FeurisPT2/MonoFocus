package com.monofocus.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.SystemClock
import com.monofocus.MonoFocusApplication
import com.monofocus.core.model.BlockMechanism
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.StatsReportContract
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives asynchronous blocked-event reports from LSPosed hooks running inside target apps.
 * Strictly validates caller UID via Binder.getCallingUid() -> PackageManager.getPackagesForUid().
 */
class StatsReportProvider : ContentProvider() {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (method != StatsReportContract.METHOD_REPORT_EVENT) return null
        val ctx = context ?: return null
        val bundle = extras ?: return null

        val targetRaw = bundle.getString(StatsReportContract.EXTRA_TARGET) ?: return null
        val mechanismRaw = bundle.getString(StatsReportContract.EXTRA_MECHANISM) ?: return null
        val reportedPackage = bundle.getString(StatsReportContract.EXTRA_PACKAGE) ?: return null
        val timestampMs = bundle.getLong(StatsReportContract.EXTRA_TIMESTAMP_MS, System.currentTimeMillis())

        val target = runCatching { BlockTarget.valueOf(targetRaw) }.getOrNull() ?: return null
        val mechanism = runCatching { BlockMechanism.valueOf(mechanismRaw) }.getOrNull() ?: return null

        val callingUid = Binder.getCallingUid()
        val callerPackages = runCatching {
            ctx.packageManager.getPackagesForUid(callingUid)?.toSet().orEmpty()
        }.getOrDefault(emptySet())

        if (!StatsReportCallerValidator.isAuthorizedCaller(callerPackages, reportedPackage)) {
            return null
        }
        val now = System.currentTimeMillis()
        if (!StatsReportCallerValidator.validReport(reportedPackage, target, mechanism, timestampMs, now)) {
            return Bundle.EMPTY
        }

        val app = ctx.applicationContext as? MonoFocusApplication ?: return null
        val elapsed = SystemClock.elapsedRealtime()
        if (app.container.hookActivity.isRateLimited(reportedPackage, elapsed)) return Bundle.EMPTY
        app.container.hookActivity.record(reportedPackage, elapsed - (now - timestampMs))
        ioScope.launch {
            app.container.statsRepository.recordBlockEvent(
                target = target,
                mechanism = mechanism,
                packageName = reportedPackage,
                timestampMillis = timestampMs,
            )
        }
        return Bundle().apply { putBoolean("accepted", true) }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
