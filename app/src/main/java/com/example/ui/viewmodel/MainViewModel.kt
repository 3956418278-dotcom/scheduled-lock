package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ZhiLvApplication
import com.example.data.local.LockRuleEntity
import com.example.data.model.AppRuleItem
import com.example.data.model.AppUsageSummary
import com.example.data.model.DailyTrendPoint
import com.example.data.model.HourlyUsagePoint
import com.example.data.model.InstalledAppInfo
import com.example.data.model.LockMode
import com.example.data.model.LockReason
import com.example.data.model.LockWindowState
import com.example.data.model.RuleDraft
import com.example.data.model.ThemePreference
import com.example.data.model.TimeWindow
import com.example.domain.LockWindowPolicy
import com.example.service.UsageMonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ShieldPreviewData(
    val packageName: String?,
    val appLabel: String,
    val reason: LockReason
)

data class MainUiState(
    val isLoading: Boolean = true,
    val hasUsagePermission: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val monitoringEnabled: Boolean = true,
    val dailyTargetMinutes: Int = 180,
    val windowState: LockWindowState = LockWindowPolicy.computeWindowState(hasAnyArmedRule = false),
    val totalTodayMillis: Long = 0L,
    val hourlyBuckets: List<HourlyUsagePoint> = (0..23).map { HourlyUsagePoint(it, 0L) },
    val weeklyTrend: List<DailyTrendPoint> = emptyList(),
    val topApps: List<AppUsageSummary> = emptyList(),
    val allApps: List<AppRuleItem> = emptyList(),
    val guardedApps: List<AppRuleItem> = emptyList(),
    val editingApp: AppRuleItem? = null,
    val batchMode: Boolean = false,
    val selectedPackages: Set<String> = emptySet(),
    val showBatchEditor: Boolean = false,
    val showSettings: Boolean = false,
    val shieldPreview: ShieldPreviewData? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZhiLvApplication
    private val repo = app.repository

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    private val _hasPermission = MutableStateFlow(repo.hasUsageAccessPermission())
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val _totalTodayMillis = MutableStateFlow(0L)
    private val _appSummaries = MutableStateFlow<Map<String, AppUsageSummary>>(emptyMap())
    private val _hourlyBuckets = MutableStateFlow((0..23).map { HourlyUsagePoint(it, 0L) })
    private val _weeklyTrend = MutableStateFlow<List<DailyTrendPoint>>(emptyList())
    private val _editingPackage = MutableStateFlow<String?>(null)
    private val _batchMode = MutableStateFlow(false)
    private val _selectedPackages = MutableStateFlow<Set<String>>(emptySet())
    private val _showBatchEditor = MutableStateFlow(false)
    private val _showSettings = MutableStateFlow(false)
    private val _shieldPreview = MutableStateFlow<ShieldPreviewData?>(null)
    private val _isLoading = MutableStateFlow(true)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val coreDataFlow = combine(
        repo.allRules,
        repo.themePreference,
        repo.monitoringEnabled,
        repo.dailyTargetMinutes,
        _nowMillis
    ) { rules, theme, monitoring, targetMin, now ->
        CoreBundle(rules, theme, monitoring, targetMin, now)
    }

    private val usageBundleFlow = combine(
        _hasPermission,
        _installedApps,
        _totalTodayMillis,
        _appSummaries,
        _hourlyBuckets
    ) { hasPerm, installed, total, summaries, hourly ->
        UsageBundle(hasPerm, installed, total, summaries, hourly)
    }

    private val batchFlow = combine(
        _batchMode,
        _selectedPackages,
        _showBatchEditor
    ) { batch, selected, showBatch ->
        BatchBundle(batch, selected, showBatch)
    }

    private val uiOverlayFlow = combine(
        _weeklyTrend,
        _editingPackage,
        _showSettings,
        _shieldPreview,
        batchFlow
    ) { weekly, editingPkg, showSettings, preview, batch ->
        OverlayBundle(weekly, editingPkg, showSettings, preview, batch)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        usageBundleFlow,
        uiOverlayFlow,
        _isLoading
    ) { core, usage, overlay, loading ->
        val ruleMap = core.rules.associateBy { it.packageName }
        val hasArmedRule = core.rules.any { it.isArmed }
        val windowState = LockWindowPolicy.computeWindowState(core.now, hasArmedRule)

        val allItems = usage.installed.map { info ->
            val rule = ruleMap[info.packageName]
            val summary = usage.summaries[info.packageName]
            val usedToday = summary?.durationMillis ?: 0L
            val launches = summary?.launchCount ?: 0
            val status = rule?.let {
                LockWindowPolicy.evaluateAppLock(it, usedToday, core.now)
            }
            AppRuleItem(
                packageName = info.packageName,
                appLabel = info.appLabel,
                usedTodayMillis = usedToday,
                launchCountToday = launches,
                hasRule = rule != null,
                mode = rule?.let {
                    runCatching { LockMode.valueOf(it.mode) }.getOrDefault(LockMode.DURATION)
                } ?: LockMode.DURATION,
                dailyLimitMinutes = rule?.dailyLimitMinutes ?: 30,
                timeWindows = rule?.let { TimeWindow.parse(it.timeWindowsSerialized) }.orEmpty(),
                isArmed = rule?.isArmed ?: false,
                lockedUntilEpochMillis = rule?.lockedUntilEpochMillis ?: 0L,
                isCurrentlyBlocked = status?.isBlocked ?: false,
                lockReason = status?.reason
            )
        }.sortedWith(
            compareByDescending<AppRuleItem> { it.hasRule }
                .thenByDescending { it.isCurrentlyBlocked }
                .thenByDescending { it.usedTodayMillis }
                .thenBy { it.appLabel.lowercase() }
        )

        val guarded = allItems.filter { it.hasRule }
        val topApps = usage.summaries.values
            .filter { it.durationMillis > 0L }
            .sortedByDescending { it.durationMillis }
            .take(12)
        val editingApp = overlay.editingPackage?.let { pkg -> allItems.firstOrNull { it.packageName == pkg } }

        MainUiState(
            isLoading = loading,
            hasUsagePermission = usage.hasPermission,
            themePreference = core.theme,
            monitoringEnabled = core.monitoring,
            dailyTargetMinutes = core.dailyTargetMinutes,
            windowState = windowState,
            totalTodayMillis = usage.totalTodayMillis,
            hourlyBuckets = usage.hourlyBuckets,
            weeklyTrend = overlay.weeklyTrend,
            topApps = topApps,
            allApps = allItems,
            guardedApps = guarded,
            editingApp = editingApp,
            batchMode = overlay.batch.batchMode,
            selectedPackages = overlay.batch.selectedPackages,
            showBatchEditor = overlay.batch.showBatchEditor,
            showSettings = overlay.showSettings,
            shieldPreview = overlay.shieldPreview
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        startClockTicker()
        refreshAllData()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (isActive) {
                _nowMillis.value = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }

    fun refreshAllData() {
        viewModelScope.launch {
            val hasPerm = repo.hasUsageAccessPermission()
            _hasPermission.value = hasPerm
            val apps = repo.getLaunchableApps()
            _installedApps.value = apps
            val snapshot = repo.refreshAndPersistUsage(apps)
            _totalTodayMillis.value = snapshot.totalMillis
            _appSummaries.value = snapshot.appSummaries
            _hourlyBuckets.value = snapshot.hourlyBuckets
            _weeklyTrend.value = snapshot.weeklyTrend
            _isLoading.value = false
            syncMonitoringService(uiState.value.monitoringEnabled, hasPerm)
        }
    }

    suspend fun loadAppIcon(packageName: String): Bitmap? = repo.loadAppIcon(packageName)

    fun openRuleEditor(item: AppRuleItem) {
        _editingPackage.value = item.packageName
    }

    fun closeRuleEditor() {
        _editingPackage.value = null
    }

    fun toggleBatchMode() {
        val next = !_batchMode.value
        _batchMode.value = next
        if (!next) {
            _selectedPackages.value = emptySet()
            _showBatchEditor.value = false
        }
    }

    fun togglePackageSelection(packageName: String) {
        val current = _selectedPackages.value
        _selectedPackages.value = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
    }

    fun setBatchSelection(packageNames: List<String>, select: Boolean) {
        val current = _selectedPackages.value
        _selectedPackages.value = if (select) {
            current + packageNames
        } else {
            current - packageNames.toSet()
        }
    }

    fun setBatchSelection(packageNames: List<String>, select: Boolean) {
        val current = _selectedPackages.value
        _selectedPackages.value = if (select) {
            current + packageNames
        } else {
            current - packageNames.toSet()
        }
    }

    fun openBatchEditor() {
        if (_selectedPackages.value.isNotEmpty()) {
            _showBatchEditor.value = true
        }
    }

    fun closeBatchEditor() {
        _showBatchEditor.value = false
    }

    fun applyBatchRules(drafts: List<RuleDraft>) {
        viewModelScope.launch {
            val result = repo.saveRulesBatch(drafts)
            result.onSuccess { count ->
                _showBatchEditor.value = false
                _batchMode.value = false
                _selectedPackages.value = emptySet()
                _events.tryEmit("已锁定 $count 个应用")
                refreshAllData()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "08–09 可改")
            }
        }
    }

    fun openSettings() {
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun previewShield(item: AppRuleItem? = null) {
        _editingPackage.value = null
        _showSettings.value = false
        _shieldPreview.value = if (item != null) {
            ShieldPreviewData(
                packageName = item.packageName,
                appLabel = item.appLabel,
                reason = item.lockReason ?: if (item.mode == LockMode.DURATION) {
                    LockReason.QUOTA_EXCEEDED
                } else {
                    LockReason.OUTSIDE_SCHEDULE
                }
            )
        } else {
            val first = uiState.value.guardedApps.firstOrNull()
            ShieldPreviewData(
                packageName = first?.packageName,
                appLabel = first?.appLabel ?: "lock",
                reason = first?.lockReason ?: LockReason.QUOTA_EXCEEDED
            )
        }
    }

    fun closeShieldPreview() {
        _shieldPreview.value = null
    }

    fun saveRule(
        item: AppRuleItem,
        mode: LockMode,
        dailyLimitMinutes: Int,
        windows: List<TimeWindow>,
        armImmediately: Boolean
    ) {
        viewModelScope.launch {
            val result = repo.saveRule(
                packageName = item.packageName,
                appLabel = item.appLabel,
                mode = mode,
                dailyLimitMinutes = dailyLimitMinutes,
                timeWindows = windows,
                armImmediately = armImmediately
            )
            result.onSuccess {
                _editingPackage.value = null
                _events.tryEmit("已锁定 ${item.appLabel}")
                refreshAllData()
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "08–09 可改")
            }
        }
    }

    fun deleteRule(item: AppRuleItem) {
        viewModelScope.launch {
            val result = repo.removeRule(item.packageName)
            result.onSuccess {
                _editingPackage.value = null
                _events.tryEmit("已移除")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "08–09 可改")
            }
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { repo.setThemePreference(theme) }
    }

    fun setDailyTargetMinutes(minutes: Int) {
        viewModelScope.launch { repo.setDailyTargetMinutes(minutes) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repo.setMonitoringEnabled(enabled)
            syncMonitoringService(enabled, _hasPermission.value)
        }
    }

    private fun syncMonitoringService(enabled: Boolean, hasPermission: Boolean) {
        if (enabled && hasPermission) {
            UsageMonitorService.start(app)
        } else {
            UsageMonitorService.stop(app)
        }
    }

    private data class CoreBundle(
        val rules: List<LockRuleEntity>,
        val theme: ThemePreference,
        val monitoring: Boolean,
        val dailyTargetMinutes: Int,
        val now: Long
    )

    private data class UsageBundle(
        val hasPermission: Boolean,
        val installed: List<InstalledAppInfo>,
        val totalTodayMillis: Long,
        val summaries: Map<String, AppUsageSummary>,
        val hourlyBuckets: List<HourlyUsagePoint>
    )

    private data class BatchBundle(
        val batchMode: Boolean,
        val selectedPackages: Set<String>,
        val showBatchEditor: Boolean
    )

    private data class OverlayBundle(
        val weeklyTrend: List<DailyTrendPoint>,
        val editingPackage: String?,
        val showSettings: Boolean,
        val shieldPreview: ShieldPreviewData?,
        val batch: BatchBundle
    )
}
