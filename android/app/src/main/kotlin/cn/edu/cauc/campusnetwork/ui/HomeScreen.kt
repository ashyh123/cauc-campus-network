package cn.edu.cauc.campusnetwork.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.edu.cauc.campusnetwork.core.AccountProfile
import cn.edu.cauc.campusnetwork.core.CampusQuota
import cn.edu.cauc.campusnetwork.core.PortalQueryResult

private val OnlineGreen = Color(0xFF1E9E52)
private val WarningOrange = Color(0xFFE07A18)

@Composable
fun HomeScreen(
    state: CampusUiState,
    onRefresh: () -> Unit,
    onStop: () -> Unit,
    onStartAuth: () -> Unit,
    onOpenPortal: () -> Unit,
    onOpenProfiles: () -> Unit,
) {
    val context = LocalContext.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWideTablet = maxWidth >= 680.dp
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .widthIn(max = if (isWideTablet) 900.dp else 520.dp)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (isWideTablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        HeaderCard(state = state, onRefresh = onRefresh, onStop = onStop)
                        DualStackRow(state = state)
                        PrimaryActionButton(
                            state = state,
                            onStartAuth = onStartAuth,
                            onRefresh = onRefresh,
                            onStop = onStop,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        QuotaOrHintSection(state = state)
                        ActiveProfileCard(
                            profile = state.defaultProfile,
                            onClick = onOpenProfiles,
                        )
                        UtilityActionsRow(
                            onOpenPortal = onOpenPortal,
                            onOpenProfiles = onOpenProfiles,
                            onOpenAutofillSettings = {
                                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                    Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                } else {
                                    Intent(Settings.ACTION_SETTINGS)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            onOpenWifiSettings = {
                                runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                            },
                        )
                    }
                }
            } else {
                HeaderCard(state = state, onRefresh = onRefresh, onStop = onStop)
                DualStackRow(state = state)
                QuotaOrHintSection(state = state)
                ActiveProfileCard(
                    profile = state.defaultProfile,
                    onClick = onOpenProfiles,
                )
                PrimaryActionButton(
                    state = state,
                    onStartAuth = onStartAuth,
                    onRefresh = onRefresh,
                    onStop = onStop,
                )
                UtilityActionsRow(
                    onOpenPortal = onOpenPortal,
                    onOpenProfiles = onOpenProfiles,
                    onOpenAutofillSettings = {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                        } else {
                            Intent(Settings.ACTION_SETTINGS)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    onOpenWifiSettings = {
                        runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                    },
                )
            }
        }
    }
}

@Composable
private fun HeaderCard(
    state: CampusUiState,
    onRefresh: () -> Unit,
    onStop: () -> Unit,
) {
    val dotColor = when {
        state.connectivity?.isDualStackOnline == true -> OnlineGreen
        state.connectivity?.ipv4 == true ||
            state.connectivity?.ipv6 == true ||
            state.portalResult == PortalQueryResult.Offline -> WarningOrange
        state.isBusy -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "CAUC 校园网",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
                if (state.isBusy) {
                    Spacer(modifier = Modifier.width(8.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                ) {
                    IconButton(
                        onClick = { if (state.isBusy) onStop() else onRefresh() },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = if (state.isBusy) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (state.isBusy) "停止检测" else "重新检测",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (state.lastCheckedTime != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = state.lastCheckedTime,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DualStackRow(state: CampusUiState) {
    val v6OfflineHint = if (state.localGlobalIpv6 != null) "未连通 · 已获 IPv6" else "未连通 · 无全局地址"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StackStatusTile(
            title = "IPv4",
            reachable = state.connectivity?.ipv4,
            isBusy = state.isBusy,
            modifier = Modifier.weight(1f),
        )
        StackStatusTile(
            title = "IPv6",
            reachable = state.connectivity?.ipv6,
            isBusy = state.isBusy,
            offlineSubtitle = v6OfflineHint,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StackStatusTile(
    title: String,
    reachable: Boolean?,
    isBusy: Boolean,
    offlineSubtitle: String = "未连通",
    modifier: Modifier = Modifier,
) {
    val bgColor = when (reachable) {
        true -> OnlineGreen.copy(alpha = 0.11f)
        false -> WarningOrange.copy(alpha = 0.11f)
        null -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when (reachable) {
        true -> OnlineGreen.copy(alpha = 0.30f)
        false -> WarningOrange.copy(alpha = 0.30f)
        null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    }
    val subtitle = when (reachable) {
        true -> "公网可达"
        false -> offlineSubtitle
        null -> if (isBusy) "检测中…" else "待检测"
    }
    val subtitleColor = when (reachable) {
        true -> OnlineGreen
        false -> WarningOrange
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = bgColor,
        border = BorderStroke(0.75.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.weight(1f))
                when {
                    reachable == true -> Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = OnlineGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    reachable == false -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = WarningOrange,
                        modifier = Modifier.size(18.dp),
                    )
                    isBusy -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                    )
                    else -> Icon(
                        imageVector = Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                color = subtitleColor,
            )
        }
    }
}

@Composable
private fun QuotaOrHintSection(state: CampusUiState) {
    val quota = state.displayedQuota
    AnimatedVisibility(visible = quota != null || state.showQuotaUnreachableHint) {
        if (quota != null) {
            QuotaCard(
                quota = quota,
                cachedTimeText = if (state.isShowingCachedQuota) state.cachedQuotaTimeText else null,
            )
        } else if (state.showQuotaUnreachableHint) {
            QuotaUnavailableCard()
        }
    }
}

@Composable
private fun QuotaCard(
    quota: CampusQuota,
    cachedTimeText: String?,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "校园网额度",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (quota.accountID != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = quota.accountID!!,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "剩余流量",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = quota.remainingText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (quota.isLowRemainingFlow) WarningOrange else MaterialTheme.colorScheme.onSurface,
                    )
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .width(1.dp)
                        .height(34.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "账户余额",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = quota.balanceText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (quota.isLowBalance) WarningOrange else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (quota.usedText != null || (quota.ipv6UsedKB ?: 0L) > 0L || cachedTimeText != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                if (quota.usedText != null || (quota.ipv6UsedKB ?: 0L) > 0L) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (quota.usedText != null) {
                            Text(
                                text = "累计已用 ${quota.usedText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (quota.ipv6UsedText != null && (quota.ipv6UsedKB ?: 0L) > 0L) {
                            Text(
                                text = "IPv6 免计 ${quota.ipv6UsedText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (cachedTimeText != null) {
                    Text(
                        text = "网关暂不可达 · 上次同步 $cachedTimeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuotaUnavailableCard() {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "校园网额度暂不可读取",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "当前无法直连 192.168.100.200，请确认已连上校园 WLAN，或先在认证页完成登录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActiveProfileCard(
    profile: AccountProfile?,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ManageAccounts,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (profile != null) "${profile.label} · ${profile.maskedUsername()}" else "尚未配置自动登录账号",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = if (profile != null) {
                    buildList {
                        add(profile.portalHost().ifEmpty { profile.normalizedPortalUrl() })
                        if (profile.autoFillEnabled) {
                            add(if (profile.autoSubmitEnabled) "自动填入并登录" else "仅自动填入")
                        }
                        if (profile.preferSilentLogin) add("优先静默直连")
                    }.joinToString(" · ")
                } else {
                    "点击保存学号和密码，开启一键自动认证"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = if (profile != null) "管理" else "添加",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun PrimaryActionButton(
    state: CampusUiState,
    onStartAuth: () -> Unit,
    onRefresh: () -> Unit,
    onStop: () -> Unit,
) {
    val isDualOnline = state.connectivity?.isDualStackOnline == true
    val containerColor = when {
        state.isBusy -> MaterialTheme.colorScheme.primaryContainer
        isDualOnline -> OnlineGreen.copy(alpha = 0.15f)
        else -> MaterialTheme.colorScheme.primary
    }
    val contentColor = when {
        state.isBusy -> MaterialTheme.colorScheme.onPrimaryContainer
        isDualOnline -> OnlineGreen
        else -> MaterialTheme.colorScheme.onPrimary
    }

    Button(
        onClick = {
            when {
                state.isBusy -> onStop()
                isDualOnline -> onRefresh()
                else -> onStartAuth()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp),
    ) {
        when {
            state.isBusy -> {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (state.isAuthenticating) "正在认证中…（点此停止）" else "正在检测网络…",
                    fontWeight = FontWeight.Medium,
                )
            }
            isDualOnline -> {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("双栈已连通 · 重新检测", fontWeight = FontWeight.SemiBold)
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                val label = if (state.defaultProfile?.autoFillEnabled == true) "一键自动认证" else "开始认证"
                Text(label, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UtilityActionsRow(
    onOpenPortal: () -> Unit,
    onOpenProfiles: () -> Unit,
    onOpenAutofillSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        UtilityPillButton(
            label = "打开认证页",
            icon = Icons.Rounded.OpenInBrowser,
            onClick = onOpenPortal,
        )
        UtilityPillButton(
            label = "账号配置",
            icon = Icons.Rounded.Settings,
            onClick = onOpenProfiles,
        )
        UtilityPillButton(
            label = "系统自动填充",
            icon = Icons.Rounded.AutoAwesome,
            onClick = onOpenAutofillSettings,
        )
        UtilityPillButton(
            label = "WLAN 设置",
            icon = Icons.Rounded.Wifi,
            onClick = onOpenWifiSettings,
        )
    }
}

@Composable
private fun UtilityPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
