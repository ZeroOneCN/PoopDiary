package com.poopdiary.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf
import java.util.UUID

/**
 * 本机便友身份。
 *
 * 默认为游客：只用一个随机设备 ID 参与排行榜，不需要任何注册。
 * 选择「登录」后服务端会返回一个 8 位同步码，换手机输入同步码即可恢复身份与昵称。
 */
object Profile {

    private const val PREFS = "poop_profile"
    private const val KEY_DEVICE = "device_id"
    private const val KEY_NICKNAME = "nickname"
    private const val KEY_CODE = "code"
    private const val KEY_PROVINCE = "province"
    private const val KEY_CITY = "city"
    private const val KEY_LAT = "lat"
    private const val KEY_LNG = "lng"

    private var ready = false
    private var prefs: SharedPreferences? = null
    private var _deviceId = ""

    /** 昵称，空字符串表示匿名 */
    val nickname = mutableStateOf("")

    /** 同步码，空字符串表示游客 */
    val code = mutableStateOf("")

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
            val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            var id = sp.getString(KEY_DEVICE, null)
            if (id.isNullOrBlank()) {
                id = UUID.randomUUID().toString().replace("-", "")
                sp.edit().putString(KEY_DEVICE, id).apply()
            }
            _deviceId = id
            nickname.value = sp.getString(KEY_NICKNAME, "") ?: ""
            code.value = sp.getString(KEY_CODE, "") ?: ""
            province.value = sp.getString(KEY_PROVINCE, "") ?: ""
            city.value = sp.getString(KEY_CITY, "") ?: ""
            lat = sp.getString(KEY_LAT, "0")?.toDoubleOrNull() ?: 0.0
            lng = sp.getString(KEY_LNG, "0")?.toDoubleOrNull() ?: 0.0
            prefs = sp
            ready = true
        }
    }

    /** 设备标识，初始化后一定非空 */
    val deviceId: String
        get() = _deviceId

    /** 是否已登录（持有同步码） */
    val loggedIn: Boolean
        get() = code.value.isNotBlank()

    /**
     * 保存昵称与同步码。
     * @param name 昵称
     * @param syncCode 同步码
     */
    fun saveAccount(name: String, syncCode: String) {
        nickname.value = name
        code.value = syncCode
        prefs?.edit()?.putString(KEY_NICKNAME, name)?.putString(KEY_CODE, syncCode)?.apply()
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

    /** 退出登录，回到游客身份（数据仍按设备保留） */
    fun logout() {
        nickname.value = ""
        code.value = ""
        prefs?.edit()?.remove(KEY_NICKNAME)?.remove(KEY_CODE)?.apply()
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
