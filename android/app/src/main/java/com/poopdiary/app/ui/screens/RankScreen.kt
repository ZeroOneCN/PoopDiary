package com.poopdiary.app.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.BRISTOL
import com.poopdiary.app.data.PoopTimer
import com.poopdiary.app.data.Profile
import com.poopdiary.app.data.RegionResolver
import com.poopdiary.app.net.BoardData
import com.poopdiary.app.net.BoardItem
import com.poopdiary.app.net.PoopApi
import com.poopdiary.app.ui.AppCard
import com.poopdiary.app.ui.CardBg
import com.poopdiary.app.ui.Chip
import com.poopdiary.app.ui.Coral
import com.poopdiary.app.ui.DividerLine
import com.poopdiary.app.ui.Ink
import com.poopdiary.app.ui.Ink2
import com.poopdiary.app.ui.Ink3
import com.poopdiary.app.ui.Line
import com.poopdiary.app.ui.Mint
import com.poopdiary.app.ui.SectionHeader
import com.poopdiary.app.ui.Tan
import com.poopdiary.app.ui.groupText
import com.poopdiary.app.ui.groupColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 排行范围：本市 / 全省 / 全国 */
private val SCOPES = listOf("city" to "本市", "province" to "全省", "nation" to "全国")

/** 时间窗口：今日 / 本周 */
private val WINDOWS = listOf("today" to "今日", "week" to "本周")

@Composable
fun RankScreen() {
    val ctx = LocalContext.current
    Profile.init(ctx)

    var scope by rememberSaveable { mutableStateOf("city") }
    var window by rememberSaveable { mutableStateOf("today") }
    var refresh by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var data by remember { mutableStateOf<BoardData?>(null) }
    var showAccount by remember { mutableStateOf(false) }
    var showSaveCode by remember { mutableStateOf(false) }
    var locationGranted by remember { mutableStateOf(RegionResolver.hasPermission(ctx)) }

    val nickname = Profile.nickname.value

    // 首次进入排行榜（或刚领到同步码）时提醒保存一次
    LaunchedEffect(Profile.code.value, Profile.codeSaved.value) {
        if (Profile.code.value.isNotBlank() && !Profile.codeSaved.value) showSaveCode = true
    }

    // 排行榜数据：切范围、切窗口、登录、下拉刷新都会重新拉取
    LaunchedEffect(scope, window, refresh, Profile.code.value) {
        loading = true
        failed = false
        val result = withContext(Dispatchers.IO) {
            val fix = RegionResolver.fix(ctx)
            fix to PoopApi.board(
                Profile.deviceId,
                scope,
                window,
                fix?.lat ?: Profile.lat,
                fix?.lng ?: Profile.lng
            )
        }
        val local = result.first
        val board = result.second
        if (local != null) Profile.saveFix(local.province, local.city, local.lat, local.lng)
        if (board != null) {
            data = board
            Profile.saveRegion(board.region.province, board.region.city)
        } else {
            failed = true
        }
        loading = false
    }

    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        locationGranted = grants.values.any { it } || RegionResolver.hasPermission(ctx)
        refresh += 1
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("便便排行榜", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = locationLine(data),
                    fontSize = 11.sp,
                    color = Ink3
                )
            }
            IdentityChip(nickname = nickname, onClick = { showAccount = true })
        }

        Spacer(Modifier.height(12.dp))

        if (!locationGranted) {
            LocationHint {
                locationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        LiveCard(data = data, loading = loading)

        SectionHeader("榜单范围", if (failed) "刷新" else null, onAction = { refresh += 1 })

        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            SCOPES.forEach { (key, label) ->
                Chip(label, scope == key) { scope = key }
            }
            Spacer(Modifier.width(4.dp))
            WINDOWS.forEach { (key, label) ->
                Chip(label, window == key) { window = key }
            }
        }

        Spacer(Modifier.height(12.dp))

        when {
            loading && data == null -> LoadingCard()
            failed && data == null -> ErrorCard { refresh += 1 }
            else -> data?.let { board ->
                BoardList(board)
                SectionHeader("今日便便状态", "完整分布")
                DistributionCard(board)
                if (board.cities.isNotEmpty()) {
                    SectionHeader("城市热度", "今日次数")
                    CityList(board)
                }
                SectionHeader("我的数据", if (Profile.hasNickname) "已登录" else "游客")
                MyCard(board)
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "数据来自便友匿名上报，仅统计城市级别位置，不上传经纬度与个人内容。",
            fontSize = 10.sp,
            lineHeight = 15.sp,
            color = Ink3,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(28.dp))
    }

    if (showAccount) {
        AccountDialog(
            initialNickname = Profile.nickname.value,
            currentCode = Profile.code.value,
            onDismiss = { showAccount = false },
            onDone = {
                refresh += 1
                if (Profile.code.value.isNotBlank() && !Profile.codeSaved.value) showSaveCode = true
            }
        )
    }

    if (showSaveCode) {
        SaveCodeDialog(
            code = Profile.code.value,
            onConfirm = {
                Profile.markCodeSaved()
                showSaveCode = false
            }
        )
    }
}

/** 顶部定位说明 */
private fun locationLine(data: BoardData?): String {
    val region = data?.region
    if (region == null) return "正在确认你在哪座城市…"
    if (!region.resolved && region.province.isBlank()) return "定位未开启 · 按全国统计"
    if (!region.resolved) return "${region.province} · 可开启定位精确到城市"
    return "${region.city} · ${region.province} · 正在拉屎实时统计"
}

@Composable
private fun IdentityChip(nickname: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFFBEEDD),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = if (nickname.isBlank()) "登录" else nickname,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF6B462B),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun LocationHint(onEnable: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFDF0DC),
        modifier = Modifier.fillMaxWidth().clickable { onEnable() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "开启定位后，能看到你所在城市此刻有多少人正在努力",
                fontSize = 10.5.sp,
                lineHeight = 15.sp,
                color = Color(0xFF8C6B4C),
                modifier = Modifier.weight(1f)
            )
            Text("开启", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB57C2A))
        }
    }
}

/** 实时在线卡片 */
@Composable
private fun LiveCard(data: BoardData?, loading: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF3D2B1D), Color(0xFF241A12))
                )
            )
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PulseDot()
                Spacer(Modifier.width(7.dp))
                Text(
                    "此刻正在拉屎",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFD9B593),
                    letterSpacing = 1.2.sp
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (loading && data == null) "—" else "${data?.live ?: 0}",
                    fontSize = 42.sp,
                    lineHeight = 46.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFFF7EC)
                )
                Text(
                    text = " 位便友",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD9B593),
                    modifier = Modifier.padding(bottom = 7.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                LiveStat("今日", "${data?.todayUsers ?: 0} 人", "${data?.todayRecords ?: 0} 次")
                LiveStat("本周", "${data?.weekUsers ?: 0} 人", "${data?.weekRecords ?: 0} 次")
                LiveStat("平均用时", avgLabel(data?.avgDurationSec ?: 0), "")
            }
        }
    }
}

@Composable
private fun LiveStat(label: String, value: String, sub: String) {
    Column {
        Text(label, fontSize = 9.5.sp, color = Color(0xFF9C7A5C))
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFFFF7EC))
            if (sub.isNotEmpty()) {
                Text(
                    " · $sub",
                    fontSize = 9.5.sp,
                    color = Color(0xFFC9A98C),
                    modifier = Modifier.padding(bottom = 1.dp)
                )
            }
        }
    }
}

private fun avgLabel(sec: Int): String =
    if (sec > 0) PoopTimer.humanDuration(sec) else "—"

@Composable
private fun PulseDot() {    Box(
        Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(Color(0xFF5FBF9A))
    )
}

/** 榜单列表 */
@Composable
private fun BoardList(board: BoardData) {
    if (board.items.isEmpty()) {
        Surface(shape = RoundedCornerShape(18.dp), color = Color(0xFFF7F1E7), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "这个范围还没有记录。你拉的第一泡，就是这里的榜一。",
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = Ink2,
                modifier = Modifier.padding(20.dp)
            )
        }
        return
    }

    AppCard(padding = 6.dp) {
        board.items.forEachIndexed { index, item ->
            BoardRow(item)
            if (index != board.items.lastIndex) DividerLine(Modifier.padding(horizontal = 12.dp))
        }
    }
}

@Composable
private fun BoardRow(item: BoardItem) {
    val highlight = item.isMe
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlight) Color(0xFFFBEEDD) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(rankColor(item.rank)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${item.rank}",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink,
                    maxLines = 1
                )
                if (item.isMe) {
                    Spacer(Modifier.width(6.dp))
                    Text("我", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB57C2A))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "均 ${String.format(java.util.Locale.US, "%.1f", item.avgType)} 型 · " +
                    PoopTimer.humanDuration(item.avgDurationSec),
                fontSize = 9.5.sp,
                color = Ink3
            )
        }
        Text(
            text = "${item.count} 次",
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF6B462B)
        )
    }
}

private fun rankColor(rank: Int): Color = when (rank) {
    1 -> Color(0xFFE8A34B)
    2 -> Color(0xFFB0A79B)
    3 -> Color(0xFFC98A5E)
    else -> Color(0xFFD8CBBB)
}

/** 七型分布 */
@Composable
private fun DistributionCard(board: BoardData) {
    val total = board.distribution.sum()
    AppCard {
        if (total == 0) {
            Text("今天还没有人留下记录。", fontSize = 11.5.sp, color = Ink2)
            return@AppCard
        }
        Text(
            text = "今日共 $total 次，按布里斯托分型拆分",
            fontSize = 10.5.sp,
            color = Ink3
        )
        Spacer(Modifier.height(12.dp))
        board.distribution.forEachIndexed { index, count ->
            val level = index + 1
            val item = BRISTOL[index]
            val ratio = if (total > 0) count.toFloat() / total else 0f
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "TYPE $level",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = groupText(item.group),
                    modifier = Modifier.width(46.dp)
                )
                Text(
                    text = item.title,
                    fontSize = 10.5.sp,
                    color = Ink2,
                    modifier = Modifier.width(82.dp),
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(Color(0xFFF3E7D8))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ratio.coerceIn(0f, 1f))
                            .height(7.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(groupColor(item.group))
                    )
                }
                Text(
                    text = "$count",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink2,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(38.dp)
                )
            }
            if (index != board.distribution.lastIndex) Spacer(Modifier.height(9.dp))
        }
    }
}

/** 城市热度 */
@Composable
private fun CityList(board: BoardData) {
    AppCard(padding = 6.dp) {
        board.cities.forEachIndexed { index, city ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${index + 1}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink3,
                    modifier = Modifier.width(22.dp)
                )
                Text(
                    text = city.name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Ink,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${city.count} 次",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF8C6B4C)
                )
            }
            if (index != board.cities.lastIndex) DividerLine(Modifier.padding(horizontal = 12.dp))
        }
    }
}

/** 我的数据：不套外层卡片，直接贴在页面上 */
@Composable
private fun MyCard(board: BoardData) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(Tan),
                contentAlignment = Alignment.Center
            ) {
                Text("便", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF7A4F30))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = board.me.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Ink
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = run {
                        val code = Profile.code.value
                        when {
                            code.isBlank() -> "正在生成同步码…"
                            Profile.hasNickname -> "同步码 $code"
                            else -> "同步码 $code · 游客身份"
                        }
                    },
                    fontSize = 10.sp,
                    color = Ink3
                )
            }
            Text(
                text = if (board.me.rank > 0) "第 ${board.me.rank} 名" else "暂未上榜",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFB57C2A)
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            MyStat("今日", "${board.me.today} 次", Modifier.weight(1f))
            StatDivider()
            MyStat("本周", "${board.me.week} 次", Modifier.weight(1f))
            StatDivider()
            MyStat("定位", board.region.city.ifBlank { board.region.province.ifBlank { "未知" } }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(24.dp)
            .background(Line)
    )
}

@Composable
private fun MyStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 9.5.sp, color = Ink3)
    }
}

@Composable
private fun LoadingCard() {
    AppCard {
        Text("正在统计这附近的便友…", fontSize = 11.5.sp, color = Ink2)
    }
}

@Composable
private fun ErrorCard(onRetry: () -> Unit) {
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "排行榜暂时连不上，可能是网络问题。",
                fontSize = 11.5.sp,
                color = Ink2,
                modifier = Modifier.weight(1f)
            )
            Text(
                "重试",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Coral,
                modifier = Modifier.clickable { onRetry() }.padding(6.dp)
            )
        }
    }
}

/**
 * 同步码保存提醒。
 * 首次进入排行榜或设置昵称后弹一次，用户点「我已保存」后才算完成。
 */
@Composable
private fun SaveCodeDialog(code: String, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = { },
        containerColor = CardBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "记下你的同步码",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Ink
            )
        },
        text = {
            Column {
                Text(
                    text = "卸载重装、清数据或换手机后，只有这串码能把你的榜单身份找回来。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = Ink2
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF7F1E7),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = code,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF7A4F30),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "建议截图或记在备忘录里。我们只用它恢复身份，不会发送任何通知。",
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    color = Ink3
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = "我已保存",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF6B462B)
                )
            }
        }
    )
}

/**
 * 登录 / 昵称设置弹窗。
 * 不填同步码就是给本机起个昵称；填了别人的同步码则把身份迁移过来。
 */
@Composable
private fun AccountDialog(
    initialNickname: String,
    currentCode: String,
    onDismiss: () -> Unit,
    onDone: () -> Unit
) {
    val ctx = LocalContext.current
    var nickname by remember { mutableStateOf(initialNickname) }
    var codeInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = CardBg,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "便友身份",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Ink
            )
        },
        text = {
            Column {
                Text(
                    text = "不登录也能看榜。起个昵称只是让别人知道是你拉的；" +
                        "同步码可以在换手机后找回身份。",
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    color = Ink2
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { if (it.length <= 12) nickname = it },
                    label = { Text("昵称（最多 12 字）", fontSize = 11.sp) },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { value ->
                        codeInput = value.uppercase().filter { it.isLetterOrDigit() }.take(8)
                    },
                    label = { Text("同步码（可选）", fontSize = 11.sp) },
                    placeholder = { Text("换手机时填旧同步码", fontSize = 11.sp) },
                    singleLine = true,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (currentCode.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "当前同步码：$currentCode",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB57C2A)
                    )
                }
                if (error.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, fontSize = 10.5.sp, color = Coral)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    busy = true
                    error = ""
                    Thread {
                        val result = PoopApi.account(
                            Profile.deviceId,
                            nickname.trim(),
                            codeInput.trim().ifBlank { if (currentCode.isNotBlank()) currentCode else "" }
                        )
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            busy = false
                            if (result != null) {
                                Profile.saveAccount(result.nickname, result.code)
                                Toast.makeText(ctx, "已保存身份", Toast.LENGTH_SHORT).show()
                                onDone()
                                onDismiss()
                            } else {
                                error = "保存失败，请检查同步码或网络"
                            }
                        }
                    }.start()
                }
            ) {
                Text(
                    text = if (busy) "保存中…" else "保存",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF6B462B)
                )
            }
        },
        dismissButton = {
            Row {
                if (Profile.hasNickname) {
                    TextButton(onClick = {
                        val deviceId = Profile.deviceId
                        Profile.logout()
                        Thread { PoopApi.logout(deviceId) }.start()
                        onDone()
                        onDismiss()
                    }) {
                        Text("退出登录", fontSize = 12.sp, color = Ink3)
                    }
                }
                TextButton(onClick = { if (!busy) onDismiss() }) {
                    Text("关闭", fontSize = 12.sp, color = Ink3)
                }
            }
        }
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFFB5834E),
    unfocusedBorderColor = Line,
    focusedLabelColor = Color(0xFF8C6B4C),
    unfocusedLabelColor = Ink3,
    cursorColor = Color(0xFF8C6B4C)
)
