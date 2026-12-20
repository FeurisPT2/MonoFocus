package com.monofocus.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monofocus.R
import com.monofocus.core.model.OperationMode
import com.monofocus.ui.components.AboutMonoFocus
import com.monofocus.ui.components.FrictionConfirmDialog
import com.monofocus.ui.components.MonoFocusBrand
import com.monofocus.ui.screens.EngineScreen
import com.monofocus.ui.screens.FocusScreen
import com.monofocus.ui.screens.ScheduleScreen
import com.monofocus.ui.screens.StatsScreen
import com.monofocus.ui.theme.MonoFocusThemeDefaults

private enum class MonoFocusDestination(
    val route: String,
    val label: String,
    val title: String,
    @DrawableRes val icon: Int,
) {
    FOCUS("focus", "Bảo vệ", "MonoFocus", R.drawable.ic_nav_protect),
    SCHEDULE("schedule", "Lịch", "Lịch trình", R.drawable.ic_nav_schedule),
    STATS("stats", "Thống kê", "Thống kê", R.drawable.ic_nav_stats),
    ENGINE("engine", "Cài đặt", "Cài đặt bảo vệ", R.drawable.ic_nav_engine),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonoFocusApp(
    viewModel: MonoFocusViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: MonoFocusDestination.FOCUS.route
    val currentDestination = MonoFocusDestination.entries.firstOrNull { it.route == currentRoute }
        ?: MonoFocusDestination.FOCUS

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val pending by viewModel.confirmation.collectAsStateWithLifecycle()
    var dailyStatsVisit by rememberSaveable { mutableIntStateOf(0) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val brandColors = MonoFocusThemeDefaults.statusColors
    var dismissedModePromptThisSession by rememberSaveable { mutableStateOf(false) }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpn()
        } else {
            viewModel.showMessage("Chưa cấp quyền VPN")
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun launchSafely(intent: Intent?, fallbackMessage: String) {
        if (intent == null) {
            viewModel.showMessage(fallbackMessage)
            return
        }
        runCatching { context.startActivity(intent) }
            .onFailure { viewModel.showMessage(fallbackMessage) }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (!uiState.isLoaded) {
        Box(
            Modifier.fillMaxSize().background(colorResource(R.color.brand_surface)),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.ic_monofocus), stringResource(R.string.app_name), Modifier.size(96.dp))
        }
        return
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        if (currentDestination == MonoFocusDestination.FOCUS) {
                            MonoFocusBrand()
                        } else {
                            Text(
                                text = currentDestination.title,
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    actions = {
                        if (currentDestination == MonoFocusDestination.FOCUS) {
                            IconButton(onClick = { showAbout = true }) {
                                Icon(Icons.Default.Info, stringResource(R.string.about_title))
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    MonoFocusDestination.entries.forEach { dest ->
                        NavigationBarItem(
                            selected = currentRoute == dest.route,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = { Icon(painterResource(dest.icon), contentDescription = null) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = brandColors.emerald,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                            ),
                            label = {
                                Text(
                                    text = dest.label,
                                    maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = MonoFocusDestination.FOCUS.route,
            modifier = Modifier
                .fillMaxSize()
                .wrapContentWidth()
                .widthIn(max = 680.dp)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(MonoFocusDestination.FOCUS.route) {
                FocusScreen(
                    uiState = uiState,
                    onToggleMaster = viewModel::setMasterEnabled,
                    onOpenStats = {
                        dailyStatsVisit++
                        navigateTopLevel(MonoFocusDestination.STATS.route)
                    },
                    onSelectTargetMode = viewModel::setTargetMode,
                    onStartSession = viewModel::startSession,
                    onFinishSession = viewModel::finishSession,
                    onOpenSchedule = { navigateTopLevel(MonoFocusDestination.SCHEDULE.route) },
                    onOpenEngineSetup = {
                        navigateTopLevel(MonoFocusDestination.ENGINE.route)
                    },
                    contentPadding = innerPadding,
                )
            }

            composable(MonoFocusDestination.SCHEDULE.route) {
                ScheduleScreen(
                    uiState = uiState,
                    onUpsertRule = viewModel::upsertScheduleRule,
                    onToggleRule = viewModel::setScheduleRuleEnabled,
                    onDeleteRule = viewModel::deleteScheduleRule,
                    onRequestExactAlarmPermission = {
                        launchSafely(
                            viewModel.createExactAlarmSettingsIntent(),
                            "Không thể mở cài đặt Exact Alarm",
                        )
                    },
                    contentPadding = innerPadding,
                )
            }

            composable(MonoFocusDestination.STATS.route) {
                // Opening today's overview starts a fresh visit, unlike switching tabs.
                key(dailyStatsVisit) {
                    StatsScreen(
                        uiState = uiState,
                        onClearStats = viewModel::clearStats,
                        onExportStats = viewModel::exportStats,
                        onMessage = viewModel::showMessage,
                        contentPadding = innerPadding,
                    )
                }
            }

            composable(MonoFocusDestination.ENGINE.route) {
                EngineScreen(
                    uiState = uiState,
                    onRefreshStatus = viewModel::retrySync,
                    onOpenAccessibilitySettings = {
                        launchSafely(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                            "Không thể mở cài đặt Accessibility",
                        )
                    },
                    onOpenAppInfoSettings = {
                        launchSafely(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                "package:${context.packageName}".toUri(),
                            ),
                            "Không thể mở thông tin ứng dụng",
                        )
                    },
                    onOpenNetworkSettings = {
                        launchSafely(
                            Intent(Settings.ACTION_WIRELESS_SETTINGS),
                            "Không thể mở cài đặt mạng",
                        )
                    },
                    onRequestExactAlarm = {
                        launchSafely(
                            viewModel.createExactAlarmSettingsIntent(),
                            "Không thể mở cài đặt Exact Alarm",
                        )
                    },
                    onToggleVpn = { enable ->
                        if (enable) {
                            try {
                                val consent = viewModel.prepareVpnIntent()
                                if (consent != null) vpnPermissionLauncher.launch(consent) else viewModel.startVpn()
                            } catch (_: RuntimeException) {
                                viewModel.showMessage("Không thể mở yêu cầu cấp quyền VPN trên thiết bị này.")
                            }
                        } else {
                            viewModel.stopVpn()
                        }
                    },
                    onSelectOperationMode = viewModel::setOperationMode,
                    onGrantAccessibilityViaRoot = viewModel::grantAccessibilityViaRoot,
                    onToggleRootSuspendTikTok = viewModel::setRootSuspendTikTok,
                    onEmergencyUnsuspendTikTok = viewModel::emergencyUnsuspendTikTok,
                    onToggleRootUidFirewallTikTok = viewModel::setRootUidFirewallTikTok,
                    onToggleBlockFbWatch = viewModel::setBlockFbWatchUrls,
                    onToggleBlockToast = viewModel::setBlockToastEnabled,
                    onToggleStrictMode = { viewModel.setStrictMode(it) },
                    onStrictCooldown = { viewModel.setStrictMode(true, it) },
                    onStatsCooldown = viewModel::setStatsCooldown,
                    onAddTile = { requestMonoFocusTile(context, viewModel::showMessage) },
                    onCopyDiagnosticDump = {
                        val dump = uiState.diagnosticDump ?: return@EngineScreen
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(ClipData.newPlainText("MonoFocus Dump", dump))
                        viewModel.showMessage("Đã sao chép diagnostic dump")
                    },
                    onShareDiagnosticDump = {
                        val dump = uiState.diagnosticDump ?: return@EngineScreen
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "MonoFocus Diagnostic Dump")
                            putExtra(Intent.EXTRA_TEXT, dump)
                        }
                        launchSafely(
                            Intent.createChooser(shareIntent, "Chia sẻ diagnostic dump"),
                            "Không thể mở hộp thoại chia sẻ",
                        )
                    },
                    contentPadding = innerPadding,
                )
            }
        }
    }

    val confirmation = pending
    if (confirmation != null) {
        FrictionConfirmDialog(
            title = confirmation.title,
            cooldownSeconds = uiState.config.strictCooldownSeconds,
            onConfirm = viewModel::confirmChange,
            onDismiss = viewModel::dismissConfirmation,
        )
    } else if (showAbout) {
        AboutMonoFocus(onDismiss = { showAbout = false })
    } else if (uiState.shouldPromptOperationMode && !dismissedModePromptThisSession) {
        val managerLabel = UiFormatters.rootManagerLabel(uiState.engineStatus.rootManagerType)
        AlertDialog(
            onDismissRequest = { dismissedModePromptThisSession = true },
            title = {
                Text(text = "Phát hiện quyền Root ($managerLabel)")
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Chọn cách MonoFocus chặn nội dung trên thiết bị này.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Chế độ Root dùng LSPosed, Magisk/KSU Hosts hoặc tường lửa theo ứng dụng.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Chế độ không Root chỉ dùng Trợ năng và VPN nội bộ. Các lớp chặn Root sẽ tạm dừng.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Bạn có thể đổi lại bất cứ lúc nào trong mục Cài đặt.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.setOperationMode(OperationMode.ROOT) }) {
                    Text(
                        text = "Dùng chế độ Root",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.setOperationMode(OperationMode.NON_ROOT) }) {
                    Text(
                        text = "Không dùng Root",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
    }
}
