package cn.edu.cauc.campusnetwork.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import cn.edu.cauc.campusnetwork.core.AccountProfile
import cn.edu.cauc.campusnetwork.core.CampusEndpoints
import java.util.UUID

@Composable
fun AccountProfileScreen(
    profiles: List<AccountProfile>,
    onBack: () -> Unit,
    onSave: (AccountProfile) -> Unit,
    onDelete: (String) -> Unit,
    onSetDefault: (String) -> Unit,
) {
    var editingProfile by remember { mutableStateOf<AccountProfile?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "账号配置",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        editingProfile = AccountProfile(
                            id = UUID.randomUUID().toString(),
                            label = if (profiles.isEmpty()) "默认账号" else "校园网账号 ${profiles.size + 1}",
                            username = "",
                            password = "",
                            portalUrl = CampusEndpoints.DEFAULT_PORTAL_URL,
                            autoFillEnabled = true,
                            autoSubmitEnabled = true,
                            preferSilentLogin = false,
                            isDefault = profiles.isEmpty(),
                        )
                        showEditor = true
                    },
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("新增账号")
                }
            }

            Text(
                text = "保存的账号与密码使用 Android Keystore（AES-256-GCM）本机加密保存，不参与云备份。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (profiles.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "还没有保存的校园网账号",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "点击右上角「新增账号」，配置后即可在打开认证页、快捷磁贴或自动化流程中自动填入并登录。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    profiles.forEach { profile ->
                        ProfileItemCard(
                            profile = profile,
                            onEdit = {
                                editingProfile = profile
                                showEditor = true
                            },
                            onDelete = { onDelete(profile.id) },
                            onSetDefault = { onSetDefault(profile.id) },
                        )
                    }
                }
            }
        }
    }

    if (showEditor && editingProfile != null) {
        ProfileEditorDialog(
            initial = editingProfile!!,
            onDismiss = { showEditor = false },
            onConfirm = { saved ->
                onSave(saved)
                showEditor = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileItemCard(
    profile: AccountProfile,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetDefault: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (profile.isDefault) 2.dp else 0.dp,
        border = BorderStroke(
            width = if (profile.isDefault) 1.dp else 0.6.dp,
            color = if (profile.isDefault) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = profile.label,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        )
                        if (profile.isDefault) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "默认",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${profile.maskedUsername()} · ${profile.normalizedPortalUrl()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                IconButton(onClick = onEdit) {
                    Icon(imageVector = Icons.Rounded.Edit, contentDescription = "编辑")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "删除",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (profile.autoFillEnabled) {
                    TagBadge("自动填入")
                }
                if (profile.autoSubmitEnabled) {
                    TagBadge("自动点击登录")
                }
                if (profile.preferSilentLogin) {
                    TagBadge("优先静默直连")
                }
            }

            if (!profile.isDefault) {
                OutlinedButton(
                    onClick = onSetDefault,
                    shape = CircleShape,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("设为默认账号")
                }
            }
        }
    }
}

@Composable
private fun TagBadge(text: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditorDialog(
    initial: AccountProfile,
    onDismiss: () -> Unit,
    onConfirm: (AccountProfile) -> Unit,
) {
    var label by remember(initial.id) { mutableStateOf(initial.label) }
    var username by remember(initial.id) { mutableStateOf(initial.username) }
    var password by remember(initial.id) { mutableStateOf(initial.password) }
    var portalUrl by remember(initial.id) { mutableStateOf(initial.portalUrl) }
    var autoFillEnabled by remember(initial.id) { mutableStateOf(initial.autoFillEnabled) }
    var autoSubmitEnabled by remember(initial.id) { mutableStateOf(initial.autoSubmitEnabled) }
    var preferSilentLogin by remember(initial.id) { mutableStateOf(initial.preferSilentLogin) }
    var isDefault by remember(initial.id) { mutableStateOf(initial.isDefault) }
    var showPassword by remember { mutableStateOf(false) }

    val canSave = username.trim().isNotEmpty() && password.isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initial.username.isEmpty()) "新增校园网账号" else "编辑校园网账号")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("配置名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("学号 / 账号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("校园网密码") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "隐藏密码" else "显示密码",
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = portalUrl,
                    onValueChange = { portalUrl = it },
                    label = { Text("认证页地址") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = portalUrl.contains("192.168.100.200"),
                        onClick = { portalUrl = CampusEndpoints.DEFAULT_PORTAL_URL },
                        label = { Text("192.168.100.200 (默认)") },
                    )
                    FilterChip(
                        selected = portalUrl.contains("192.168.4.252"),
                        onClick = { portalUrl = CampusEndpoints.WIFI_PORTAL_URL },
                        label = { Text("192.168.4.252 (无线)") },
                    )
                }

                SwitchRow(
                    title = "打开认证页自动填入",
                    checked = autoFillEnabled,
                    onCheckedChange = { autoFillEnabled = it },
                )
                SwitchRow(
                    title = "填入后自动点击登录",
                    checked = autoSubmitEnabled,
                    enabled = autoFillEnabled,
                    onCheckedChange = { autoSubmitEnabled = it },
                )
                SwitchRow(
                    title = "优先尝试协议静默认证",
                    checked = preferSilentLogin,
                    onCheckedChange = { preferSilentLogin = it },
                )
                SwitchRow(
                    title = "设为默认账号",
                    checked = isDefault,
                    onCheckedChange = { isDefault = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        initial.copy(
                            label = label,
                            username = username,
                            password = password,
                            portalUrl = portalUrl,
                            autoFillEnabled = autoFillEnabled,
                            autoSubmitEnabled = autoSubmitEnabled,
                            preferSilentLogin = preferSilentLogin,
                            isDefault = isDefault,
                        )
                    )
                },
                enabled = canSave,
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
    )
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            },
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
        )
    }
}
