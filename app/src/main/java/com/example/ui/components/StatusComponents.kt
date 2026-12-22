package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.LockReason
import com.example.data.model.LockWindowState
import com.example.domain.LockWindowPolicy
import com.example.ui.theme.ShieldAccent
import com.example.ui.theme.ShieldBackground
import com.example.ui.theme.ShieldTextMuted
import com.example.ui.theme.ShieldTextPrimary
import com.example.ui.theme.TabularMono
import com.example.ui.theme.ZhiLvThemeTokens

@Composable
fun MinimalCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val ext = ZhiLvThemeTokens.colors
    if (onClick != null) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            onClick = onClick,
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, ext.hairline)
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(0.75.dp, ext.hairline)
        ) {
            content()
        }
    }
}

@Composable
fun UnlockWindowPill(
    windowState: LockWindowState,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    val isOpen = windowState.isEditableNow
    val bgColor by animateColorAsState(
        targetValue = if (isOpen) ext.amberContainer else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(200),
        label = "pill_bg"
    )
    val accentColor by animateColorAsState(
        targetValue = if (isOpen) ext.amber else if (!windowState.hasAnyArmedRule) ext.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(200),
        label = "pill_fg"
    )

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bgColor)
            .border(0.75.dp, if (isOpen) ext.amber.copy(alpha = 0.45f) else ext.hairline, CircleShape)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (windowState.canModifyRules) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = when {
                isOpen -> "08–09"
                !windowState.hasAnyArmedRule -> "未锁"
                else -> LockWindowPolicy.formatCountdownHms(windowState.countdownMillis)
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = TabularMono,
                fontWeight = FontWeight.Medium
            ),
            color = accentColor
        )
    }
}

@Composable
fun PermissionPromptCard(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    MinimalCard(
        modifier = modifier,
        onClick = onGrantClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = null,
                tint = ext.accent,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "授权使用统计",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Rounded.ArrowOutward,
                contentDescription = null,
                tint = ext.accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun EmptyUsageStateCard(
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    MinimalCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Clean stark geometric bar mark
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
                modifier = Modifier.height(52.dp)
            ) {
                listOf(24.dp, 46.dp, 32.dp, 18.dp).forEachIndexed { idx, h ->
                    Box(
                        modifier = Modifier
                            .size(width = 12.dp, height = h)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (idx == 1) ext.accent else ext.surfaceSubtle)
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "需使用统计权限",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onGrantClick,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_usage_access_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Text(
                    text = stringResource(R.string.permission_grant),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun LockShieldContent(
    appLabel: String,
    packageName: String?,
    reason: LockReason,
    countdownMillis: Long,
    loadIcon: (suspend (String) -> Bitmap?)?,
    onExitHome: () -> Unit,
    isPreview: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ShieldBackground)
    ) {
        // Ultra-subtle stark cobalt halo on pure OLED black
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ShieldAccent.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.36f),
                    radius = size.width * 0.85f
                ),
                center = Offset(size.width / 2f, size.height * 0.36f),
                radius = size.width * 0.85f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isPreview) "lock · 预览" else "lock",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = TabularMono,
                    letterSpacing = 1.sp
                ),
                color = ShieldTextMuted
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (packageName != null && loadIcon != null) {
                    AppIconBadge(
                        packageName = packageName,
                        appLabel = appLabel,
                        loadIcon = loadIcon,
                        size = 72.dp
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = ShieldTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = appLabel,
                    style = MaterialTheme.typography.headlineMedium,
                    color = ShieldTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = reason.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShieldAccent,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(38.dp))

                Text(
                    text = LockWindowPolicy.formatCountdownHms(countdownMillis),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = TabularMono,
                        fontSize = 44.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = ShieldTextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "08:00",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = TabularMono),
                    color = ShieldTextMuted
                )
            }

            Button(
                onClick = onExitHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("lock_shield_exit_button"),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ShieldTextPrimary,
                    contentColor = ShieldBackground
                )
            ) {
                Icon(
                    imageVector = if (isPreview) Icons.Outlined.Lock else Icons.Rounded.Home,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isPreview) "关闭" else "桌面",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
fun SegmentedChoiceRow(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ZhiLvThemeTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(0.75.dp, ext.hairline, CircleShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        items.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "seg_fg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = fg
                )
            }
        }
    }
}
