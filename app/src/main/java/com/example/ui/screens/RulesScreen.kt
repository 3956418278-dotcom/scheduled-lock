package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppRuleItem
import com.example.data.model.LockMode
import com.example.data.model.LockWindowState
import com.example.data.model.RuleFilter
import com.example.domain.AppSearchMatcher
import com.example.domain.LockWindowPolicy
import com.example.ui.components.AppIconBadge
import com.example.ui.components.MinimalCard
import com.example.ui.components.UnlockWindowPill
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@Composable
fun RulesScreen(
    allApps: List<AppRuleItem>,
    windowState: LockWindowState,
    batchMode: Boolean,
    selectedPackages: Set<String>,
    loadIcon: suspend (String) -> Bitmap?,
    onToggleBatchMode: () -> Unit,
    onToggleSelectPackage: (String) -> Unit,
    onBatchSelectMany: (List<String>, Boolean) -> Unit,
    onOpenBatchEditor: () -> Unit,
    onSelectApp: (AppRuleItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val focusManager = LocalFocusManager.current
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(RuleFilter.ALL) }

    val filteredApps by remember(allApps, searchQuery, filter) {
        derivedStateOf {
            allApps.filter { app ->
                val matchesQuery = AppSearchMatcher.matches(
                    appLabel = app.appLabel,
                    packageName = app.packageName,
                    rawQuery = searchQuery
                )
                val matchesFilter = when (filter) {
                    RuleFilter.ALL -> true
                    RuleFilter.LOCKED -> app.hasRule
                    RuleFilter.SCHEDULE -> app.hasRule && app.mode == LockMode.SCHEDULE
                    RuleFilter.DURATION -> app.hasRule && app.mode == LockMode.DURATION
                }
                matchesQuery && matchesFilter
            }
        }
    }

    val allVisibleSelected = remember(filteredApps, selectedPackages) {
        filteredApps.isNotEmpty() && filteredApps.all { it.packageName in selectedPackages }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Pinned top controls: Title, Search (always reachable), Filter pills
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 20.dp)
                    .padding(top = 14.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.nav_rules),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnlockWindowPill(windowState = windowState)
                        if (windowState.canModifyRules) {
                            Surface(
                                onClick = onToggleBatchMode,
                                shape = CircleShape,
                                color = if (batchMode) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (batchMode) MaterialTheme.colorScheme.onSurface else ext.hairline
                                ),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("toggle_batch_mode_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (batchMode) Icons.Rounded.Close else Icons.Outlined.Checklist,
                                        contentDescription = stringResource(R.string.cd_batch),
                                        tint = if (batchMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (batchMode) "取消" else "批量",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (batchMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Always-visible pinned smart search bar (supports name, package, pinyin/initials)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rules_search_input"),
                    placeholder = {
                        Text(
                            text = "搜索应用 / 拼音",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = if (searchQuery.isNotEmpty()) ext.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清除",
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ext.accent,
                        unfocusedBorderColor = ext.hairline,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // Filter chips + match count / quick Select-All in batch mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(RuleFilter.entries) { entry ->
                            val selected = filter == entry
                            Surface(
                                onClick = { filter = entry },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    0.75.dp,
                                    if (selected) MaterialTheme.colorScheme.onSurface else ext.hairline
                                ),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = entry.label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (batchMode && filteredApps.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onBatchSelectMany(filteredApps.map { it.packageName }, !allVisibleSelected)
                            },
                            modifier = Modifier.testTag("batch_select_all_button")
                        ) {
                            Text(
                                text = if (allVisibleSelected) "清空" else "全选",
                                style = MaterialTheme.typography.labelLarge,
                                color = ext.accent
                            )
                        }
                    } else if (searchQuery.isNotEmpty()) {
                        Text(
                            text = "${filteredApps.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = ext.hairline)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 12.dp,
                    bottom = if (batchMode) 96.dp else 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredApps.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 52.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SearchOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "无匹配",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (searchQuery.isNotEmpty() || filter != RuleFilter.ALL) {
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        filter = RuleFilter.ALL
                                    }
                                ) {
                                    Text("清空", color = ext.accent)
                                }
                            }
                        }
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { item ->
                        val isSelected = item.packageName in selectedPackages
                        AppRuleRow(
                            item = item,
                            batchMode = batchMode,
                            isSelected = isSelected,
                            loadIcon = loadIcon,
                            onClick = {
                                focusManager.clearFocus()
                                if (batchMode) {
                                    onToggleSelectPackage(item.packageName)
                                } else {
                                    onSelectApp(item)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Floating batch action pill bar
        AnimatedVisibility(
            visible = batchMode && selectedPackages.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "已选 ${selectedPackages.size}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = TabularMono),
                        color = MaterialTheme.colorScheme.surface
                    )
                    Button(
                        onClick = onOpenBatchEditor,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("open_batch_editor_button"),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ext.accent,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "设规则",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRuleRow(
    item: AppRuleItem,
    batchMode: Boolean,
    isSelected: Boolean,
    loadIcon: suspend (String) -> Bitmap?,
    onClick: () -> Unit
) {
    val ext = ZhiLvThemeTokens.colors
    MinimalCard(
        onClick = onClick,
        modifier = Modifier.testTag("rule_row_${item.packageName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (batchMode) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) ext.accent else Color.Transparent)
                        .border(
                            1.5.dp,
                            if (isSelected) ext.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            AppIconBadge(
                packageName = item.packageName,
                appLabel = item.appLabel,
                loadIcon = loadIcon,
                size = 40.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.usedTodayMillis > 0L) {
                    Text(
                        text = LockWindowPolicy.formatDurationCompact(item.usedTodayMillis),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.hasRule) {
                val fg = if (item.isCurrentlyBlocked) ext.danger else ext.accent
                val bg = if (item.isCurrentlyBlocked) ext.dangerContainer else ext.accentContainer
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = item.shortRuleSummary(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = TabularMono,
                            fontWeight = FontWeight.Medium
                        ),
                        color = fg
                    )
                }
            }
        }
    }
}
