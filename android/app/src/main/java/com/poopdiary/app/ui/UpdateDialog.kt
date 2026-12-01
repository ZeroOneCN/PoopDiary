package com.poopdiary.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.poopdiary.app.update.Installer
import com.poopdiary.app.update.UpdateApi
import com.poopdiary.app.update.UpdateInfo
import kotlinx.coroutines.launch

/**
 * 更新弹窗。没有「检查更新」这个动作——启动静默检查，有版本才弹出来。
 * 强制更新时不可取消、不提供「稍后」。
 */
@Composable
fun UpdateDialog(info: UpdateInfo, currentVersion: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var percent by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!info.forceUpdate) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !info.forceUpdate,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CardBg,
            tonalElevation = 0.dp
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = if (info.forceUpdate) "需要更新才能继续" else "发现新版本",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Coral,
                    letterSpacing = 1.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "v${info.versionName}",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "当前 v$currentVersion" +
                        if (info.fileSize > 0) " · ${UpdateApi.formatSize(info.fileSize)}" else "",
                    fontSize = 11.sp,
                    color = Ink3
                )

                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .background(Color(0xFFF7F1E7), RoundedCornerShape(16.dp))
                        .padding(13.dp)
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(
                            text = info.changelog.ifBlank { "修复已知问题，优化使用体验。" },
                            fontSize = 11.5.sp,
                            lineHeight = 19.sp,
                            color = Ink2
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                if (percent >= 0) {
                    LinearProgressIndicator(
                        progress = { percent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = Brown,
                        trackColor = Color(0xFFEDE3D6)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (percent >= 100) "正在打开安装器…" else "正在下载 $percent%",
                        fontSize = 10.5.sp,
                        color = Ink3
                    )
                }

                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, fontSize = 11.sp, color = CoralText, lineHeight = 16.sp)
                }

                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!info.forceUpdate) {
                        TextButton(onClick = onDismiss) {
                            Text("稍后", fontSize = 13.sp, color = Ink3)
                        }
                    }
                    PrimaryButton(
                        text = if (percent >= 0) "下载中…" else "立即更新",
                        onClick = {
                            if (percent < 0) {
                                if (!Installer.canInstall(ctx)) {
                                    Installer.openPermissionSettings(ctx)
                                    error = "已跳到设置页。允许「安装未知应用」后回来再点一次更新。"
                                } else {
                                    error = null
                                    percent = 0
                                    scope.launch {
                                        UpdateApi.download(ctx, info) { percent = it }
                                            .onSuccess { file ->
                                                percent = 100
                                                runCatching { Installer.install(ctx, file) }
                                                    .onFailure { error = "无法打开安装器：${it.message}" }
                                            }
                                            .onFailure {
                                                percent = -1
                                                error = it.message ?: "下载失败，请检查网络后重试"
                                            }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        height = 46.dp,
                        showPlus = false
                    )
                }
            }
        }
    }
}
