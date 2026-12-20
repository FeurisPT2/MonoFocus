package com.monofocus.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monofocus.core.model.BlockMode
import com.monofocus.core.model.BlockTarget
import com.monofocus.core.model.OperationMode
import com.monofocus.ui.components.FrictionConfirmDialog
import com.monofocus.ui.screens.EngineScreen
import com.monofocus.ui.screens.FocusScreen
import com.monofocus.ui.screens.ScheduleScreen
import com.monofocus.ui.screens.StatsScreen

private enum class MonoFocusDestination(
    val route: String,
    val label: String,
    val title: String,
    val icon: ImageVector,
) {
    FOCUS("focus", "Bảo vệ", "MonoFocus", Icons.Default.Home),
    SCHEDULE("schedule", "Lịch", "Lịch trình", Icons.Default.DateRange),
    STATS("stats", "Thống kê", "Thống kê", Icons.Default.Info),
    ENGINE("engine", "Engine", "Engine & Root", Icons.Default.Settings),
}

private enum class PendingFrictionType {
    DISABLE_MASTER,
    DISABLE_STRICT_MODE,
    DISABLE_TARGET,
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

    var pendingFrictionKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingFrictionTargetKey by rememberSaveable { mutableStateOf<String?>(null) }
    var dismissedModePromptThisSession by rememberSaveable { mutableStateOf(false) }

    val pendingFrictionType = pendingFrictionKey?.let { key ->
        PendingFrictionType.entries.firstOrNull { it.name == key }
    }
    val pendingFrictionTarget = pendingFrictionTargetKey?.let { key ->
        BlockTarget.entries.firstOrNull { it.name == key }
    }

    fun clearPendingFriction() {
        pendingFrictionKey = null
        pendingFrictionTargetKey = null
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startVpn()
        } else {
            viewModel.showMessage("Chưa cấp quyền VPN")
        }
    }

    DisposableEffect(lifecycleOwner) {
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

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = currentDestination.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                            icon = { Icon(imageVector = dest.icon, contentDescription = null) },
                            label = {
                                Text(
                                    text = dest.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                .consumeWindowInsets(innerPadding),
        ) {
            composable(MonoFocusDestination.FOCUS.route) {
                FocusScreen(
                    uiState = uiState,
                    onToggleMaster = { enabled ->
                        if (!enabled && viewModel.requiresFrictionToDisable()) {
                            pendingFrictionKey = PendingFrictionType.DISABLE_MASTER.name
                            pendingFrictionTargetKey = null
                        } else {
                            viewModel.setMasterEnabled(enabled)
                        }
                    },
                    onSelectTargetMode = { target: BlockTarget, mode: BlockMode ->
                        if (mode == BlockMode.DISABLED && viewModel.requiresFrictionToDisable(target)) {
                            pendingFrictionKey = PendingFrictionType.DISABLE_TARGET.name
                            pendingFrictionTargetKey = target.name
                        } else {
                            viewModel.setTargetMode(target, mode)
                        }
                    },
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
                StatsScreen(
                    uiState = uiState,
                    onClearStats = viewModel::clearStats,
                    contentPadding = innerPadding,
                )
            }

            composable(MonoFocusDestination.ENGINE.route) {
                EngineScreen(
                    uiState = uiState,
                    onRefreshStatus = viewModel::refreshSystemStatus,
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
                                Uri.parse("package:${context.packageName}"),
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
                            val consent = viewModel.prepareVpnIntent()
                            if (consent != null) {
                                vpnPermissionLauncher.launch(consent)
                            } else {
                                viewModel.startVpn()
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
                    onToggleStrictMode = { enabled ->
                        if (!enabled && viewModel.requiresFrictionToDisable()) {
                            pendingFrictionKey = PendingFrictionType.DISABLE_STRICT_MODE.name
                            pendingFrictionTargetKey = null
                        } else {
                            viewModel.setStrictMode(enabled)
                        }
                    },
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

    if (pendingFrictionType != null) {
        val dialogTitle = when (pendingFrictionType) {
            PendingFrictionType.DISABLE_MASTER -> "Tạm tắt MonoFocus?"
            PendingFrictionType.DISABLE_STRICT_MODE -> "Tắt Strict Mode?"
            PendingFrictionType.DISABLE_TARGET -> {
                val targetName = pendingFrictionTarget?.let(UiFormatters::targetLabel) ?: "nền tảng này"
                "Tắt chặn $targetName?"
            }
        }
        FrictionConfirmDialog(
            title = dialogTitle,
            cooldownSeconds = uiState.config.strictCooldownSeconds,
            onConfirm = {
                val actionType = pendingFrictionType
                val target = pendingFrictionTarget
                clearPendingFriction()
                when (actionType) {
                    PendingFrictionType.DISABLE_MASTER -> viewModel.setMasterEnabled(false)
                    PendingFrictionType.DISABLE_STRICT_MODE -> viewModel.setStrictMode(false)
                    PendingFrictionType.DISABLE_TARGET -> {
                        if (target != null) {
                            viewModel.setTargetMode(target, BlockMode.DISABLED)
                        }
                    }
                }
            },
            onDismiss = ::clearPendingFriction,
        )
    } else if (uiState.shouldPromptOperationMode && !dismissedModePromptThisSession) {
        val managerLabel = UiFormatters.rootManagerLabel(uiState.engineStatus.rootManagerType)
        AlertDialog(
            onDismissRequest = { dismissedModePromptThisSession = true },
            title = {
                Text(text = "Phát hiện quyền Root ($managerLabel)")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MonoFocus đã được cấp quyền Root. Hãy chọn chế độ hoạt động bạn muốn:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "• Chế độ Root (Khuyên dùng): Dùng LSPosed, Magisk/KSU Hosts, UID Firewall — chặn sâu, mượt, không cần bật Local DNS VPN.",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "• Chế độ Non-Root: Chỉ dùng Accessibility & Local DNS VPN — tắt hoàn toàn can thiệp Hosts/Firewall/LSPosed.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        text = "Bạn có thể đổi lại bất cứ lúc nào trong tab Engine.",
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
                        text = "Dùng Non-Root",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
    }
}
