package com.poopdiary.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * 极简本地存储：SharedPreferences + JSON。
 * 记录量级是「一天几条」，不需要数据库。
 */
class Store(context: Context) {

    private val sp = context.getSharedPreferences("poop_diary", Context.MODE_PRIVATE)

    fun loadPoops(): MutableList<PoopEntry> {
        val out = mutableListOf<PoopEntry>()
        val raw = sp.getString(KEY_POOPS, null) ?: return out
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out += PoopEntry(
                    id = o.optLong("id"),
                    time = o.optLong("time"),
                    type = o.optInt("type", 4),
                    color = o.optString("color", "棕色"),
                    feeling = o.optString("feeling", "轻松"),
                    durationSec = o.optInt("duration", 0),
                    amount = o.optString("amount", "中等")
                )
            }
        }
        return out
    }

    fun savePoops(list: List<PoopEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("time", it.time)
                    .put("type", it.type)
                    .put("color", it.color)
                    .put("feeling", it.feeling)
                    .put("duration", it.durationSec)
                    .put("amount", it.amount)
            )
        }
        sp.edit().putString(KEY_POOPS, arr.toString()).apply()
    }

    fun loadFoods(): MutableList<FoodEntry> {
        val out = mutableListOf<FoodEntry>()
        val raw = sp.getString(KEY_FOODS, null) ?: return out
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val tags = mutableListOf<String>()
                val ta = o.optJSONArray("tags")
                if (ta != null) {
                    for (j in 0 until ta.length()) tags += ta.getString(j)
                }
                out += FoodEntry(
                    id = o.optLong("id"),
                    time = o.optLong("time"),
                    meal = o.optString("meal", "加餐"),
                    name = o.optString("name", ""),
                    tags = tags
                )
            }
        }
        return out
    }

    fun saveFoods(list: List<FoodEntry>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("time", it.time)
                    .put("meal", it.meal)
                    .put("name", it.name)
                    .put("tags", JSONArray(it.tags))
            )
        }
        sp.edit().putString(KEY_FOODS, arr.toString()).apply()
    }

    var seeded: Boolean
        get() = sp.getBoolean(KEY_SEEDED, false)
        set(value) {
            sp.edit().putBoolean(KEY_SEEDED, value).apply()
        }

    fun clearAll() {
        sp.edit().clear().apply()
    }

    private companion object {
        const val KEY_POOPS = "poops"
        const val KEY_FOODS = "foods"
        const val KEY_SEEDED = "seeded_v1"
    }
}
