package com.poopdiary.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 定位解析：取最近一次已知位置，再用系统 Geocoder 反查省 / 市。
 *
 * 只取城市级别，不上传经纬度；Geocoder 不可用时返回 null，
 * 服务端会退回按出口 IP 解析归属地。
 */
object RegionResolver {

    /** 一次定位结果：坐标用于服务端反查城市，省市可能为空 */
    data class Fix(
        val lat: Double,
        val lng: Double,
        val province: String,
        val city: String
    )

    /**
     * 是否已授予粗略定位权限。
     * @param ctx 上下文
     * @returns 已授权返回 true
     */
    fun hasPermission(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * 读取最近一次位置并尝试用系统 Geocoder 反查城市。
     * 国产 ROM 的 Geocoder 常常不可用，此时省市为空，由服务端按坐标反查。
     * @param ctx 上下文
     * @returns 定位结果；没有可用位置时返回 null
     */
    fun fix(ctx: Context): Fix? {
        if (!hasPermission(ctx)) return null
        val location = lastKnown(ctx) ?: return null
        val region = runCatching { geocode(ctx, location.latitude, location.longitude) }.getOrNull()
        return Fix(
            lat = location.latitude,
            lng = location.longitude,
            province = region?.first ?: "",
            city = region?.second ?: ""
        )
    }

    /**
     * 同步解析当前城市，耗时约几十毫秒到两秒，必须在后台线程调用。
     * @param ctx 上下文
     * @returns 省市对；无法解析时返回 null
     */
    fun resolveSync(ctx: Context): Pair<String, String>? {
        val fix = fix(ctx) ?: return null
        return if (fix.province.isBlank() && fix.city.isBlank()) null else fix.province to fix.city
    }

    /**
     * 读取所有定位提供者的最近一次位置，取时间最新的一条。
     * @param ctx 上下文
     * @returns 最近位置，读不到返回 null
     */
    private fun lastKnown(ctx: Context): Location? {
        val lm = ctx.getSystemService(LocationManager::class.java) ?: return null
        val providers = runCatching { lm.getProviders(true) }.getOrDefault(emptyList())
        return providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    /**
     * 经纬度反查省 / 市。Android 13 起同步方法被弃用，改走回调并加超时。
     * @param ctx 上下文
     * @param lat 纬度
     * @param lng 经度
     * @returns 省市对，解析不到时返回 null
     */
    private fun geocode(ctx: Context, lat: Double, lng: Double): Pair<String, String>? {
        val geocoder = Geocoder(ctx, Locale.CHINA)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val latch = CountDownLatch(1)
            var result: Pair<String, String>? = null
            geocoder.getFromLocation(lat, lng, 1) { addresses ->
                val address = addresses.firstOrNull()
                if (address != null) {
                    val province = address.adminArea?.trim().orEmpty()
                    val city = (address.locality ?: address.subAdminArea)?.trim().orEmpty()
                    if (province.isNotBlank() || city.isNotBlank()) result = province to city
                }
                latch.countDown()
            }
            latch.await(3, TimeUnit.SECONDS)
            return result
        }

        @Suppress("DEPRECATION")
        val address = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull() ?: return null
        val province = address.adminArea?.trim().orEmpty()
        val city = (address.locality ?: address.subAdminArea)?.trim().orEmpty()
        return if (province.isBlank() && city.isBlank()) null else province to city
    }
}
