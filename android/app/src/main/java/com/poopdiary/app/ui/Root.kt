package com.poopdiary.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.Profile
import com.poopdiary.app.data.bristolOf
import com.poopdiary.app.service.TimerOverlay
import com.poopdiary.app.service.TimerService
import com.poopdiary.app.update.UpdateApi
import com.poopdiary.app.update.UpdateInfo
import com.poopdiary.app.ui.screens.FoodScreen
import com.poopdiary.app.ui.screens.HomeScreen
import com.poopdiary.app.ui.screens.InsightScreen
import com.poopdiary.app.ui.screens.LogScreen
import com.poopdiary.app.ui.screens.RankScreen

private val TABS = listOf("首页", "记录", "饮食", "趋势", "排行")

@Composable
fun RootScreen(state: AppState) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ctx = LocalContext.current
    Profile.init(ctx)

    // 版本与更新：启动静默检查，不提供「检查更新」按钮
    val currentVersion = remember { UpdateApi.currentVersion(ctx) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }

    LaunchedEffect(Unit) {
        // 安装 / 覆盖更新上报：每台设备每个版本只报一次
        val prefs = ctx.getSharedPreferences("update", android.content.Context.MODE_PRIVATE)
        val lastVc = prefs.getInt("installed_vc", 0)
        if (lastVc != currentVersion.code) {
            UpdateApi.reportInstall(ctx, currentVersion.code, isUpdate = lastVc > 0)
            prefs.edit().putInt("installed_vc", currentVersion.code).apply()
        }
        pendingUpdate = UpdateApi.check(ctx)
    }

    // 计时结束（通知 / 悬浮岛 / App 内）都会把用时写进 pendingSeconds，这里跳去记录页
    val pending = PoopTimer.pendingSeconds.value
    LaunchedEffect(pending) {
        if (pending > 0) tab = 1
    }

    var askOverlay by remember { mutableStateOf(false) }

    fun doStart() {
        TimerService.start(ctx)
        if (!TimerOverlay.canShow(ctx)) askOverlay = true
    }

    // 计时开始前顺手申请通知与定位：定位只用于排行榜的城市归属，拒绝也能继续计时
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        doStart()
    }

    fun startTimer() {
        permLauncher.launch(
            arrayOf(
                Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            AppBottomBar(selected = tab, onSelect = { tab = it })
        }
    ) { inner ->
        Box(
            Modifier
                .padding(inner)
                .fillMaxSize()
        ) {
            when (tab) {
                0 -> HomeScreen(
                    state = state,
                    onAdd = { tab = 1 },
                    onSeeAll = { tab = 3 },
                    onStartTimer = { startTimer() },
                    onFinishTimer = {
                        TimerService.finishTiming(ctx)
                        tab = 1
                    },
                    onCancelTimer = { TimerService.cancelTiming(ctx) }
                )

                1 -> LogScreen(
                    state = state,
                    initialDurationSec = pending,
                    onSaved = { level ->
                        val b = bristolOf(level)
                        PoopTimer.consumePending()
                        Toast.makeText(ctx, "已记录 ${level} 型 · ${b.title}", Toast.LENGTH_SHORT).show()
                        tab = 0
                    }
                )

                2 -> FoodScreen(state = state)

                3 -> InsightScreen(state = state)

                else -> RankScreen()
            }
        }
    }

    pendingUpdate?.let { info ->
        UpdateDialog(
            info = info,
            currentVersion = currentVersion.name,
            onDismiss = { pendingUpdate = null }
        )
    }

    if (askOverlay) {
        AlertDialog(
            onDismissRequest = { askOverlay = false },
            containerColor = CardBg,
            shape = RoundedCornerShape(24.dp),
            title = {
                Text("开启悬浮计时窗", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            },
            text = {
                Text(
                    "允许「显示在其他应用上层」之后，你切去微信、刷视频、锁屏再回来，" +
                        "那颗计时小卡片都会浮在屏幕上，可以拖到任意位置，也能直接点结束。",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Ink2
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    askOverlay = false
                    runCatching {
                        ctx.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + ctx.packageName)
                            )
                        )
                    }
                }) {
                    Text("去开启", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = BrownDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { askOverlay = false }) {
                    Text("先不用", fontSize = 13.sp, color = Ink3)
                }
            }
        )
    }
}

@Composable
private fun AppBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Surface(
        color = CardBg,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            TABS.forEachIndexed { index, label ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) Color(0xFFFBEEDD) else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavIcon(kind = index, tint = if (active) BrownDeep else Ink3)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (active) BrownDeep else Ink3
                    )
                }
            }
        }
    }
}
