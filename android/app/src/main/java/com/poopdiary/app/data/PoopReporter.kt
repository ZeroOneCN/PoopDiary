package com.poopdiary.app.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.poopdiary.app.net.PoopApi
import java.util.concurrent.Executors

/**
 * 排行榜数据上报。
 *
 * 计时开始 / 心跳 / 结束与记录保存都走这里，统一在后台线程发网络请求。
 * 上报失败不影响本地记录，下一次操作会自然带上最新数据。
 */
object PoopReporter {

    private val io = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "poop-reporter").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())

    /** 当前会话 ID，服务端返回前为空 */
    @Volatile
    private var sessionId: String? = null

    /**
     * 开始计时后调用：解析城市并创建服务端会话。
     * @param ctx 上下文
     */
    fun startSession(ctx: Context) {
        Profile.init(ctx)
        val app = ctx.applicationContext
        val deviceId = Profile.deviceId
        val province = Profile.province.value
        val city = Profile.city.value
        io.execute {
            val fix = RegionResolver.fix(app)
            if (fix != null) {
                main.post { Profile.saveFix(fix.province, fix.city, fix.lat, fix.lng) }
            }
            val result = PoopApi.startSession(
                deviceId,
                fix?.province ?: province,
                fix?.city ?: city,
                fix?.lat ?: Profile.lat,
                fix?.lng ?: Profile.lng
            )
            if (result != null) {
                sessionId = result.first
                val region = result.second
                if (region.city.isNotBlank() || region.province.isNotBlank()) {
                    main.post { Profile.saveRegion(region.province, region.city) }
                }
            }
        }
    }

    /** 计时中的心跳，每分钟一次 */
    fun ping() {
        val id = sessionId ?: return
        val deviceId = Profile.deviceId
        io.execute { PoopApi.ping(deviceId, id) }
    }

    /**
     * 结束计时后调用。
     * @param durationSec 用时秒数
     */
    fun endSession(durationSec: Int) {
        val id = sessionId
        sessionId = null
        val deviceId = Profile.deviceId
        io.execute { PoopApi.endSession(deviceId, id, durationSec, cancelled = false) }
    }

    /** 取消计时后调用 */
    fun cancelSession() {
        val id = sessionId
        sessionId = null
        val deviceId = Profile.deviceId
        io.execute { PoopApi.endSession(deviceId, id, 0, cancelled = true) }
    }

    /**
     * 删除记录后同步服务端，避免排行榜还保留已删掉的那一条。
     * @param recordId 本地记录 ID
     */
    fun deleteRecord(recordId: Long) {
        val deviceId = Profile.deviceId
        io.execute { PoopApi.deleteRecord(deviceId, recordId) }
    }

    /**
     * 保存记录后上报。
     * @param ctx 上下文
     * @param entry 刚保存的本地记录
     */
    fun reportRecord(ctx: Context, entry: PoopEntry) {
        Profile.init(ctx)
        val deviceId = Profile.deviceId
        val province = Profile.province.value
        val city = Profile.city.value
        io.execute {
            PoopApi.reportRecord(
                deviceId = deviceId,
                recordId = entry.id,
                type = entry.type,
                amount = entry.amount,
                feeling = entry.feeling,
                durationSec = entry.durationSec,
                occurredAt = entry.time,
                province = province,
                city = city,
                lat = Profile.lat,
                lng = Profile.lng
            )
        }
    }
}
