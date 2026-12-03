package com.poopdiary.app.net

import com.poopdiary.app.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** 排行榜地区 */
data class BoardRegion(
    val province: String,
    val city: String,
    val resolved: Boolean
)

/** 榜单一行 */
data class BoardItem(
    val rank: Int,
    val name: String,
    val count: Int,
    val avgType: Float,
    val avgDurationSec: Int,
    val isMe: Boolean
)

/** 城市热度 */
data class CityHot(val name: String, val count: Int)

/** 我的数据 */
data class BoardMe(
    val name: String,
    val today: Int,
    val week: Int,
    val rank: Int,
    val isGuest: Boolean
)

/** 排行榜完整数据 */
data class BoardData(
    val region: BoardRegion,
    val scope: String,
    val window: String,
    val live: Int,
    val todayRecords: Int,
    val todayUsers: Int,
    val weekRecords: Int,
    val weekUsers: Int,
    val avgDurationSec: Int,
    val distribution: List<Int>,
    val items: List<BoardItem>,
    val cities: List<CityHot>,
    val me: BoardMe
)

/** 账号接口返回 */
data class AccountResult(
    val nickname: String,
    val code: String,
    val isNew: Boolean,
    val legacyMerged: Boolean = false
)

/**
 * 便便日记服务端接口。
 * 与更新接口共用 apps.01iot.top，全部使用 HttpURLConnection，不引入网络库。
 * 所有方法都是阻塞调用，必须放在后台线程执行；网络异常统一返回 null。
 */
object PoopApi {

    private const val TIMEOUT = 8_000

    /** 服务地址由构建类型注入：正式包走站点，调试包走本机 */
    private val BASE: String = BuildConfig.POOP_API_BASE

    /**
     * 开始计时会话。
     * @param deviceId 设备标识
     * @param province 客户端解析到的省份，可为空
     * @param city 客户端解析到的城市，可为空
     * @returns 会话 ID 与服务端确认的地区
     */
    fun startSession(
        deviceId: String,
        province: String,
        city: String,
        lat: Double,
        lng: Double
    ): Pair<String, BoardRegion>? {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("action", "start")
            .put("province", province)
            .put("city", city)
        if (lat != 0.0 && lng != 0.0) payload.put("lat", lat).put("lng", lng)
        val root = postJson("/api/poop/session", payload) ?: return null
        val id = root.optString("sessionId", "")
        if (id.isBlank()) return null
        val r = root.optJSONObject("region")
        val region = BoardRegion(
            province = r?.optString("province", "") ?: "",
            city = r?.optString("city", "") ?: "",
            resolved = !(r?.optString("city", "") ?: "").isNullOrBlank()
        )
        return id to region
    }

    /**
     * 会话心跳，让「正在拉」统计保持在线。
     * @param deviceId 设备标识
     * @param sessionId 会话 ID
     * @returns 是否成功
     */
    fun ping(deviceId: String, sessionId: String): Boolean {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("action", "ping")
            .put("sessionId", sessionId)
        return postJson("/api/poop/session", payload)?.optBoolean("ok") == true
    }

    /**
     * 结束会话。
     * @param deviceId 设备标识
     * @param sessionId 会话 ID
     * @param durationSec 用时秒数
     * @param cancelled 是否取消计时
     */
    fun endSession(deviceId: String, sessionId: String?, durationSec: Int, cancelled: Boolean) {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("action", if (cancelled) "cancel" else "end")
            .put("durationSec", durationSec)
        if (!sessionId.isNullOrBlank()) payload.put("sessionId", sessionId)
        postJson("/api/poop/session", payload)
    }

    /**
     * 上报一条便便记录。
     * @param deviceId 设备标识
     * @param recordId 本地记录 ID
     * @param type 布里斯托分型 1-7
     * @param amount 量
     * @param feeling 感受
     * @param durationSec 用时秒数
     * @param occurredAt 记录时间戳
     * @param province 省份
     * @param city 城市
     * @returns 是否成功
     */
    fun reportRecord(
        deviceId: String,
        recordId: Long,
        type: Int,
        amount: String,
        feeling: String,
        durationSec: Int,
        occurredAt: Long,
        province: String,
        city: String,
        lat: Double,
        lng: Double
    ): Boolean {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("recordId", recordId.toString())
            .put("type", type)
            .put("amount", amount)
            .put("feeling", feeling)
            .put("durationSec", durationSec)
            .put("occurredAt", occurredAt)
            .put("province", province)
            .put("city", city)
        if (lat != 0.0 && lng != 0.0) payload.put("lat", lat).put("lng", lng)
        return postJson("/api/poop/record", payload)?.optBoolean("ok") == true
    }

    /**
     * 创建档案或按同步码登录。
     * @param deviceId 设备标识
     * @param nickname 昵称，可为空
     * @param code 同步码，为空表示创建 / 更新本机档案
     * @param legacyDeviceId 升级前的旧设备 ID，用于让服务端合并旧数据，可为空
     * @returns 账号信息，失败返回 null
     */
    fun account(
        deviceId: String,
        nickname: String,
        code: String,
        legacyDeviceId: String = ""
    ): AccountResult? {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("nickname", nickname)
        if (code.isNotBlank()) payload.put("code", code)
        if (legacyDeviceId.isNotBlank()) payload.put("legacyDeviceId", legacyDeviceId)
        val root = postJson("/api/poop/account", payload) ?: return null
        val syncCode = root.optString("code", "")
        if (syncCode.isBlank()) return null
        return AccountResult(
            nickname = root.optString("nickname", ""),
            code = syncCode,
            isNew = root.optBoolean("isNew", false),
            legacyMerged = root.optBoolean("legacyMerged", false)
        )
    }

    /**
     * 退出登录：解除设备与同步码档案的绑定。
     * @param deviceId 设备标识
     */
    fun logout(deviceId: String) {
        val payload = JSONObject()
            .put("deviceId", deviceId)
            .put("action", "logout")
        postJson("/api/poop/account", payload)
    }

    /**
     * 删除服务端对应记录，保证排行榜统计与本地一致。
     * @param deviceId 设备标识
     * @param recordId 本地记录 ID
     */
    fun deleteRecord(deviceId: String, recordId: Long) {
        runCatching {
            val conn = (URL("$BASE/api/poop/record?deviceId=$deviceId&recordId=$recordId")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = TIMEOUT
                readTimeout = TIMEOUT
            }
            try {
                conn.responseCode
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * 拉取排行榜。
     * @param deviceId 设备标识，用于标记「我」与计算我的排名
     * @param scope city | province | nation
     * @param window today | week
     * @returns 榜单数据，失败返回 null
     */
    fun board(deviceId: String, scope: String, window: String, lat: Double, lng: Double): BoardData? {
        val coords = if (lat != 0.0 && lng != 0.0) "&lat=$lat&lng=$lng" else ""
        val url = URL("$BASE/api/poop/board?deviceId=$deviceId&scope=$scope&window=$window$coords")
        val body = getText(url) ?: return null
        return runCatching {
            val root = JSONObject(body)
            val regionJson = root.optJSONObject("region")
            val region = BoardRegion(
                province = regionJson?.optString("province", "") ?: "",
                city = regionJson?.optString("city", "") ?: "",
                resolved = regionJson?.optBoolean("resolved", false) ?: false
            )
            val today = root.optJSONObject("today")
            val week = root.optJSONObject("week")
            val distribution = mutableListOf<Int>()
            val distArr = root.optJSONArray("distribution") ?: JSONArray()
            for (i in 0 until distArr.length()) distribution += distArr.optInt(i, 0)

            val items = mutableListOf<BoardItem>()
            val itemArr = root.optJSONArray("items") ?: JSONArray()
            for (i in 0 until itemArr.length()) {
                val o = itemArr.optJSONObject(i) ?: continue
                items += BoardItem(
                    rank = o.optInt("rank", i + 1),
                    name = o.optString("name", "便友"),
                    count = o.optInt("count", 0),
                    avgType = o.optDouble("avgType", 0.0).toFloat(),
                    avgDurationSec = o.optInt("avgDurationSec", 0),
                    isMe = o.optBoolean("isMe", false)
                )
            }

            val cities = mutableListOf<CityHot>()
            val cityArr = root.optJSONArray("cities") ?: JSONArray()
            for (i in 0 until cityArr.length()) {
                val o = cityArr.optJSONObject(i) ?: continue
                cities += CityHot(o.optString("name", ""), o.optInt("count", 0))
            }

            val meJson = root.optJSONObject("me") ?: JSONObject()
            BoardData(
                region = region,
                scope = root.optString("scope", scope),
                window = root.optString("window", window),
                live = root.optInt("live", 0),
                todayRecords = today?.optInt("records", 0) ?: 0,
                todayUsers = today?.optInt("users", 0) ?: 0,
                weekRecords = week?.optInt("records", 0) ?: 0,
                weekUsers = week?.optInt("users", 0) ?: 0,
                avgDurationSec = root.optInt("avgDurationSec", 0),
                distribution = distribution,
                items = items,
                cities = cities.filter { it.name.isNotBlank() },
                me = BoardMe(
                    name = meJson.optString("name", "我"),
                    today = meJson.optInt("today", 0),
                    week = meJson.optInt("week", 0),
                    rank = meJson.optInt("rank", 0),
                    isGuest = meJson.optBoolean("isGuest", true)
                )
            )
        }.getOrNull()
    }

    /**
     * 发送 JSON POST 请求并解析响应。
     * @param path 接口路径
     * @param payload 请求体
     * @returns 响应 JSON，非 2xx 或解析失败返回 null
     */
    private fun postJson(path: String, payload: JSONObject): JSONObject? {
        return runCatching {
            val conn = (URL("$BASE$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = TIMEOUT
                readTimeout = TIMEOUT
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                conn.outputStream.use { it.write(payload.toString().toByteArray()) }
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                JSONObject(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * 简单的 GET 文本请求。
     * @param url 完整地址
     * @returns 响应文本，失败返回 null
     */
    private fun getText(url: URL): String? {
        return runCatching {
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT
                readTimeout = TIMEOUT
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }
}
