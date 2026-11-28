package com.itollab.tasklock

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class Slot(val ar: String) {
    FAJR("الفجر"), DHUHR("الظهر"), ASR("العصر"), MAGHRIB("المغرب"), ISHA("العشاء")
}

data class Task(val id: String, val title: String, val slot: Slot)

object LockState {
    @Volatile var pausedUntil: Long = 0L
}

class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("tasklock", Context.MODE_PRIVATE)

    fun tasks(): List<Task> {
        val arr = JSONArray(p.getString("tasks", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Task(o.getString("id"), o.getString("title"), Slot.valueOf(o.getString("slot")))
        }
    }

    private fun saveTasks(list: List<Task>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title).put("slot", it.slot.name))
        }
        p.edit().putString("tasks", arr.toString()).apply()
    }

    fun addTask(title: String, slot: Slot) {
        saveTasks(tasks() + Task(UUID.randomUUID().toString(), title, slot))
    }

    fun removeTask(id: String) {
        saveTasks(tasks().filter { it.id != id })
    }

    private fun todayKey() = "done_" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun doneToday(): Set<String> = p.getStringSet(todayKey(), emptySet())?.toSet() ?: emptySet()

    fun setDone(id: String, done: Boolean) {
        val key = todayKey()
        val s = doneToday().toMutableSet()
        if (done) s.add(id) else s.remove(id)
        val e = p.edit()
        p.all.keys.filter { it.startsWith("done_") && it != key }.forEach { e.remove(it) }
        e.putStringSet(key, s).apply()
    }

    var cityIndex: Int
        get() = p.getInt("city", 0)
        set(v) { p.edit().putInt("city", v).apply() }

    var leadMin: Int
        get() = p.getInt("lead", 30)
        set(v) { p.edit().putInt("lead", v).apply() }

    var overrunMin: Int
        get() = p.getInt("overrun", 60)
        set(v) { p.edit().putInt("overrun", v).apply() }

    var lockEnabled: Boolean
        get() = p.getBoolean("lock", true)
        set(v) { p.edit().putBoolean("lock", v).apply() }
}
