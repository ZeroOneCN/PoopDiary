package com.poopdiary.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.media.MediaDrm
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import java.security.MessageDigest
import java.util.UUID

/**
 * 本机便友身份。
 *
 * Android 10 起第三方应用已经拿不到真实 MAC，而且部分国产 ROM 的 ANDROID_ID
 * 每次安装都会变。这里优先用 MediaDrm 的设备唯一 ID（厂商 TEE 里，恢复出厂才变），
 * 取 SHA-256 前 32 位作为设备标识，卸载重装不会被当成新便友。
 * 升级前的旧 ID 会暂存为 legacyDeviceId，由服务端把旧数据并入新身份。
 *
 * 首次启动服务端即签发同步码，游客也有码，用于换机找回。
 */
object Profile {

    private const val PREFS = "poop_profile"
    private const val KEY_DEVICE = "device_id"
    private const val KEY_LEGACY = "legacy_device_id"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_CODE = "code"
    private const val KEY_CODE_ACK = "code_acked"
    private const val KEY_PROVINCE = "province"
    private const val KEY_CITY = "city"
    private const val KEY_LAT = "lat"
    private const val KEY_LNG = "lng"

    private var ready = false
    private var prefs: SharedPreferences? = null
    private var _deviceId = ""
    private var _legacyId = ""

    /** 昵称，空字符串表示匿名 */
    val nickname = mutableStateOf("")

    /** 同步码，空字符串表示还没从服务端拿到 */
    val code = mutableStateOf("")

    /** 用户是否已经确认保存过当前同步码 */
    val codeSaved = mutableStateOf(false)

    /** 最近一次解析出的省份 / 城市 */
    val province = mutableStateOf("")
    val city = mutableStateOf("")

    /** 最近一次定位坐标，仅用于服务端反查城市 */
    var lat: Double = 0.0
        private set
    var lng: Double = 0.0
        private set

    /**
     * 初始化身份信息，重复调用无副作用。
     * @param ctx 任意 Context，内部只使用 applicationContext
     */
    fun init(ctx: Context) {
        if (ready) return
        synchronized(this) {
            if (ready) return
            val app = ctx.applicationContext
            val sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

            // 设备标识：MediaDrm 硬件 ID → ANDROID_ID → 本地随机 UUID 逐级兜底
            val stableId = stableDeviceId()
                ?: androidIdOf(app)?.let { "a$it" }
                ?: ""

            val stored = sp.getString(KEY_DEVICE, null)
            if (stableId.isNotBlank()) {
                if (!stored.isNullOrBlank() && stored != stableId) {
                    // 旧随机 UUID 交给服务端做一次性数据合并
                    sp.edit().putString(KEY_LEGACY, stored).apply()
                }
                _deviceId = stableId
                if (stored != stableId) sp.edit().putString(KEY_DEVICE, stableId).apply()
            } else {
                var id = stored
                if (id.isNullOrBlank()) {
                    id = UUID.randomUUID().toString().replace("-", "")
                    sp.edit().putString(KEY_DEVICE, id).apply()
                }
                _deviceId = id
            }

            _legacyId = sp.getString(KEY_LEGACY, "") ?: ""
            nickname.value = sp.getString(KEY_NICKNAME, "") ?: ""
            code.value = sp.getString(KEY_CODE, "") ?: ""
            codeSaved.value = sp.getBoolean(KEY_CODE_ACK, false)
            province.value = sp.getString(KEY_PROVINCE, "") ?: ""
            city.value = sp.getString(KEY_CITY, "") ?: ""
            lat = sp.getString(KEY_LAT, "0")?.toDoubleOrNull() ?: 0.0
            lng = sp.getString(KEY_LNG, "0")?.toDoubleOrNull() ?: 0.0
            prefs = sp
            ready = true
        }
    }

    /** Widevine 的 UUID，用它的 deviceUniqueId 做硬件标识 */
    private val WIDEVINE_UUID: UUID = UUID.fromString("edef8ba9-79d6-4ace-a3c8-27dcd51d21ed")

    /**
     * 读取硬件设备唯一 ID 并做 SHA-256，取前 32 位。
     * 不直接上传厂商原始 ID；卸载重装、清数据都不变，恢复出厂才可能变化。
     * @returns 设备标识，取不到返回 null
     */
    @SuppressLint("HardwareIds")
    private fun stableDeviceId(): String? {
        val raw = runCatching {
            val drm = MediaDrm(WIDEVINE_UUID)
            try {
                drm.getPropertyByteArray(MediaDrm.PROPERTY_DEVICE_UNIQUE_ID)
            } finally {
                drm.release()
            }
        }.getOrNull()
        if (raw == null || raw.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256").digest(raw)
        return "m" + digest.joinToString("") {
            (it.toInt() and 0xFF).toString(16).padStart(2, '0')
        }.take(32)
    }

    /** 系统 ANDROID_ID，取不到或为已知无效值返回 null */
    private fun androidIdOf(ctx: Context): String? {
        val id = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()
        return if (!id.isNullOrBlank() && id != "9774d56d682e549c") id else null
    }

    /** 设备标识，初始化后一定非空；卸载重装保持不变 */
    val deviceId: String
        get() = _deviceId

    /** 升级前遗留的旧设备 ID，服务端合并成功后清空 */
    val legacyDeviceId: String
        get() = _legacyId

    /** 是否已设置昵称 */
    val hasNickname: Boolean
        get() = nickname.value.isNotBlank()

    /** 是否已登录（持有同步码） */
    val loggedIn: Boolean
        get() = code.value.isNotBlank()

    /**
     * 保存昵称与同步码。换了一串新码时重置「已确认保存」标记。
     * @param name 昵称
     * @param syncCode 同步码
     */
    fun saveAccount(name: String, syncCode: String) {
        val changed = syncCode != code.value
        nickname.value = name
        code.value = syncCode
        prefs?.edit()?.putString(KEY_NICKNAME, name)?.putString(KEY_CODE, syncCode)?.apply()
        if (changed) markCodeUnsaved()
    }

    /** 用户确认已保存当前同步码 */
    fun markCodeSaved() {
        codeSaved.value = true
        prefs?.edit()?.putBoolean(KEY_CODE_ACK, true)?.apply()
    }

    /** 同步码发生变化或被清除时，需要重新提醒用户保存 */
    private fun markCodeUnsaved() {
        codeSaved.value = false
        prefs?.edit()?.remove(KEY_CODE_ACK)?.apply()
    }

    /** 服务端已合并旧设备数据，清掉遗留标记 */
    fun clearLegacy() {
        _legacyId = ""
        prefs?.edit()?.remove(KEY_LEGACY)?.apply()
    }

    /**
     * 保存定位解析结果。
     * @param provinceName 省份
     * @param cityName 城市
     */
    fun saveRegion(provinceName: String, cityName: String) {
        if (provinceName.isBlank() && cityName.isBlank()) return
        if (province.value == provinceName && city.value == cityName) return
        province.value = provinceName
        city.value = cityName
        prefs?.edit()?.putString(KEY_PROVINCE, provinceName)?.putString(KEY_CITY, cityName)?.apply()
    }

    /** 退出登录，回到没有昵称的状态（数据仍按设备保留） */
    fun logout() {
        nickname.value = ""
        code.value = ""
        codeSaved.value = false
        prefs?.edit()
            ?.remove(KEY_NICKNAME)
            ?.remove(KEY_CODE)
            ?.remove(KEY_CODE_ACK)
            ?.apply()
    }

    /**
     * 保存定位坐标与城市。
     * @param provinceName 省份，可为空
     * @param cityName 城市，可为空
     * @param latitude 纬度
     * @param longitude 经度
     */
    fun saveFix(provinceName: String, cityName: String, latitude: Double, longitude: Double) {
        lat = latitude
        lng = longitude
        prefs?.edit()?.putString(KEY_LAT, latitude.toString())?.putString(KEY_LNG, longitude.toString())?.apply()
        saveRegion(provinceName, cityName)
    }
}
