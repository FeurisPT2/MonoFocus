package com.monofocus.di

import android.content.Context
import com.monofocus.core.data.db.MonoFocusDatabase
import com.monofocus.core.data.prefs.FocusPreferencesDataSource
import com.monofocus.core.data.repository.FocusConfigRepository
import com.monofocus.core.data.repository.StatsRepository
import com.monofocus.core.data.root.LibsuRootShellHelper
import com.monofocus.core.data.xposed.XposedConfigMirror
import com.monofocus.core.policy.BlockPolicyEvaluator
import com.monofocus.core.policy.DomainMatcher
import com.monofocus.core.policy.UrlMatcher
import com.monofocus.schedule.ScheduleAlarmScheduler
import com.monofocus.schedule.ScheduleTransitionCoordinator
import com.monofocus.service.accessibility.AccessibilityBlockDetector
import com.monofocus.service.accessibility.DiagnosticSnapshotStore
import com.monofocus.service.vpn.PrivateDnsDetector
import com.monofocus.service.vpn.UpstreamDnsResolver
import com.monofocus.service.vpn.VpnController

/** Manual dependency injection container; expanded in Phases 3–5. */
class AppContainer(
    private val appContext: Context,
) {
    val domainMatcher: DomainMatcher by lazy { DomainMatcher() }
    val urlMatcher: UrlMatcher by lazy { UrlMatcher(domainMatcher) }
    val blockPolicyEvaluator: BlockPolicyEvaluator by lazy { BlockPolicyEvaluator() }

    val database: MonoFocusDatabase by lazy { MonoFocusDatabase.create(appContext) }
    val preferencesDataSource: FocusPreferencesDataSource by lazy {
        FocusPreferencesDataSource(appContext)
    }
    val xposedConfigMirror: XposedConfigMirror by lazy { XposedConfigMirror(appContext) }
    val rootShellHelper: LibsuRootShellHelper by lazy { LibsuRootShellHelper(appContext) }
    val scheduleAlarmScheduler: ScheduleAlarmScheduler by lazy { ScheduleAlarmScheduler(appContext) }

    val focusConfigRepository: FocusConfigRepository by lazy {
        FocusConfigRepository(
            settingsStore = preferencesDataSource,
            scheduleRuleDao = database.scheduleRuleDao(),
            configMirror = xposedConfigMirror,
            onConfigChanged = { config ->
                scheduleAlarmScheduler.scheduleNextTransition(config.schedules)
                scheduleTransitionCoordinator.syncRootEnforcement(config)
            },
        )
    }

    val statsRepository: StatsRepository by lazy {
        StatsRepository(blockEventDao = database.blockEventDao())
    }

    val scheduleTransitionCoordinator: ScheduleTransitionCoordinator by lazy {
        ScheduleTransitionCoordinator(
            configRepository = focusConfigRepository,
            alarmScheduler = scheduleAlarmScheduler,
            policyEvaluator = blockPolicyEvaluator,
            rootBridge = rootShellHelper,
        )
    }

    val diagnosticSnapshotStore: DiagnosticSnapshotStore by lazy { DiagnosticSnapshotStore() }
    val accessibilityBlockDetector: AccessibilityBlockDetector by lazy {
        AccessibilityBlockDetector(
            policyEvaluator = blockPolicyEvaluator,
            urlMatcher = urlMatcher,
        )
    }
    val privateDnsDetector: PrivateDnsDetector by lazy { PrivateDnsDetector(appContext) }
    val upstreamDnsResolver: UpstreamDnsResolver by lazy { UpstreamDnsResolver(appContext) }
    val vpnController: VpnController by lazy { VpnController() }
}
