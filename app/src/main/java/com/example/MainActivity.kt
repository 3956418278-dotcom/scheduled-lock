package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.data.model.ThemePreference
import com.example.ui.components.BatchScheduleSheet
import com.example.ui.components.LockShieldContent
import com.example.ui.components.RuleEditorSheet
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.theme.ZhiLvTheme
import com.example.ui.theme.ZhiLvThemeTokens
import com.example.ui.viewmodel.MainViewModel

private const val ROUTE_OVERVIEW = "overview"
private const val ROUTE_RULES = "rules"
private const val ROUTE_INSIGHTS = "insights"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val iconOutlined: ImageVector,
    val iconFilled: ImageVector,
    val testTag: String
)

private val NAV_ITEMS = listOf(
    NavDestinationItem(ROUTE_OVERVIEW, R.string.nav_overview, Icons.Outlined.RadioButtonChecked, Icons.Rounded.RadioButtonChecked, "nav_overview"),
    NavDestinationItem(ROUTE_RULES, R.string.nav_rules, Icons.Outlined.Lock, Icons.Rounded.Lock, "nav_rules"),
    NavDestinationItem(ROUTE_INSIGHTS, R.string.nav_insights, Icons.Outlined.BarChart, Icons.Rounded.BarChart, "nav_insights")
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (state.themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            ZhiLvTheme(darkTheme = useDark) {
                LockRootApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun LockRootApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    val ext = ZhiLvThemeTokens.colors

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    val openUsageSettings = {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { context.startActivity(intent) }
        Unit
    }

    val openNotificationSettings = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            runCatching { context.startActivity(intent) }
        }
        Unit
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllData()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!isWide) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                        ) {
                            HorizontalDivider(thickness = 0.75.dp, color = ext.hairline)
                            NavigationBar(
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                NAV_ITEMS.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(item.route) },
                                        modifier = Modifier.testTag(item.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.iconFilled else item.iconOutlined,
                                                contentDescription = stringResource(item.labelRes),
                                                modifier = Modifier.size(21.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(item.labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isWide) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            NAV_ITEMS.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(item.route) },
                                    modifier = Modifier.testTag(item.testTag),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.iconFilled else item.iconOutlined,
                                            contentDescription = stringResource(item.labelRes),
                                            modifier = Modifier.size(21.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                )
                            }
                        }
                        VerticalDivider(thickness = 0.75.dp, color = ext.hairline)
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_OVERVIEW,
                        modifier = Modifier.weight(1f),
                        enterTransition = { fadeIn(tween(160)) },
                        exitTransition = { fadeOut(tween(120)) }
                    ) {
                        composable(ROUTE_OVERVIEW) {
                            OverviewScreen(
                                totalTodayMillis = state.totalTodayMillis,
                                dailyTargetMinutes = state.dailyTargetMinutes,
                                hasUsagePermission = state.hasUsagePermission,
                                monitoringEnabled = state.monitoringEnabled,
                                windowState = state.windowState,
                                guardedApps = state.guardedApps,
                                topApps = state.topApps,
                                loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                                onOpenSettings = { viewModel.openSettings() },
                                onGrantUsageAccess = openUsageSettings,
                                onOpenRulesTab = { navigateTo(ROUTE_RULES) },
                                onSelectApp = { viewModel.openRuleEditor(it) }
                            )
                        }
                        composable(ROUTE_RULES) {
                            RulesScreen(
                                allApps = state.allApps,
                                windowState = state.windowState,
                                batchMode = state.batchMode,
                                selectedPackages = state.selectedPackages,
                                loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                                onToggleBatchMode = { viewModel.toggleBatchMode() },
                                onToggleSelectPackage = { viewModel.togglePackageSelection(it) },
                                onBatchSelectMany = { pkgs, select -> viewModel.setBatchSelection(pkgs, select) },
                                onOpenBatchEditor = { viewModel.openBatchEditor() },
                                onSelectApp = { viewModel.openRuleEditor(it) }
                            )
                        }
                        composable(ROUTE_INSIGHTS) {
                            InsightsScreen(
                                hasUsagePermission = state.hasUsagePermission,
                                totalTodayMillis = state.totalTodayMillis,
                                hourlyBuckets = state.hourlyBuckets,
                                weeklyTrend = state.weeklyTrend,
                                topApps = state.topApps,
                                loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                                onGrantUsageAccess = openUsageSettings
                            )
                        }
                    }
                }
            }
        }

        val editing = state.editingApp
        if (editing != null) {
            RuleEditorSheet(
                appItem = editing,
                canModify = state.windowState.canModifyRules,
                countdownToUnlockMillis = state.windowState.countdownMillis,
                loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                onSave = { mode, limitMin, windows, arm ->
                    viewModel.saveRule(editing, mode, limitMin, windows, arm)
                },
                onDelete = { viewModel.deleteRule(editing) },
                onPreviewShield = { viewModel.previewShield(editing) },
                onDismiss = { viewModel.closeRuleEditor() }
            )
        }

        if (state.showBatchEditor) {
            val selectedItems = state.allApps.filter { it.packageName in state.selectedPackages }
            if (selectedItems.isNotEmpty()) {
                BatchScheduleSheet(
                    selectedApps = selectedItems,
                    loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                    onApplyBatch = { drafts -> viewModel.applyBatchRules(drafts) },
                    onDismiss = { viewModel.closeBatchEditor() }
                )
            }
        }

        if (state.showSettings) {
            SettingsSheet(
                themePreference = state.themePreference,
                monitoringEnabled = state.monitoringEnabled,
                dailyTargetMinutes = state.dailyTargetMinutes,
                hasUsagePermission = state.hasUsagePermission,
                onSelectTheme = { viewModel.setThemePreference(it) },
                onToggleMonitoring = { viewModel.setMonitoringEnabled(it) },
                onChangeDailyTarget = { viewModel.setDailyTargetMinutes(it) },
                onGrantUsageAccess = openUsageSettings,
                onRequestNotifications = openNotificationSettings,
                onPreviewShield = { viewModel.previewShield() },
                onDismiss = { viewModel.closeSettings() }
            )
        }

        val preview = state.shieldPreview
        AnimatedVisibility(
            visible = preview != null,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180))
        ) {
            if (preview != null) {
                BackHandler { viewModel.closeShieldPreview() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    LockShieldContent(
                        appLabel = preview.appLabel,
                        packageName = preview.packageName,
                        reason = preview.reason,
                        countdownMillis = state.windowState.countdownMillis,
                        loadIcon = { pkg -> viewModel.loadAppIcon(pkg) },
                        onExitHome = { viewModel.closeShieldPreview() },
                        isPreview = true
                    )
                }
            }
        }
    }
}
