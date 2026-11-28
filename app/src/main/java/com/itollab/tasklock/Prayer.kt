package com.itollab.tasklock

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.util.Calendar
import java.util.Date

data class City(val name: String, val lat: Double, val lng: Double)

val CITIES = listOf(
    City("إربد", 32.5556, 35.8500),
    City("عمّان", 31.9539, 35.9106),
    City("الزرقاء", 32.0728, 36.0880),
    City("جرش", 32.2749, 35.8961),
    City("عجلون", 32.3326, 35.7517),
    City("المفرق", 32.3406, 36.2080),
    City("السلط", 32.0392, 35.7272),
    City("مأدبا", 31.7160, 35.7940),
    City("الكرك", 31.1853, 35.7048),
    City("الطفيلة", 30.8375, 35.6044),
    City("معان", 30.1962, 35.7341),
    City("العقبة", 29.5321, 35.0063),
    City("القدس", 31.7683, 35.2137),
    City("دمشق", 33.5138, 36.2765),
    City("بيروت", 33.8938, 35.5018),
    City("القاهرة", 30.0444, 31.2357),
    City("الرياض", 24.7136, 46.6753),
    City("مكة المكرمة", 21.3891, 39.8579)
)

object Prayer {
    // زاوية 18 للفجر والعشاء + العصر بالظل الواحد (تقريب للحساب المعتمد في الأردن)
    fun times(lat: Double, lng: Double, date: Date = Date()): Map<Slot, Long> {
        val params = CalculationMethod.OTHER.parameters
        params.fajrAngle = 18.0
        params.ishaAngle = 18.0
        params.madhab = Madhab.SHAFI
        val cal = Calendar.getInstance()
        cal.time = date
        val dc = DateComponents(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        val pt = PrayerTimes(Coordinates(lat, lng), dc, params)
        return mapOf(
            Slot.FAJR to pt.fajr.time,
            Slot.DHUHR to pt.dhuhr.time,
            Slot.ASR to pt.asr.time,
            Slot.MAGHRIB to pt.maghrib.time,
            Slot.ISHA to pt.isha.time
        )
    }
}

object LockLogic {
    private fun cityTimes(store: Store): Map<Slot, Long> {
        val c = CITIES[store.cityIndex.coerceIn(0, CITIES.size - 1)]
        return Prayer.times(c.lat, c.lng)
    }

    fun pendingFor(store: Store, slot: Slot): List<Task> {
        val done = store.doneToday()
        return store.tasks().filter { it.slot == slot && it.id !in done }
    }

    /** الوقت الذي يجب أن يكون القفل فعّالاً فيه: من (الوقت - lead) حتى (الوقت + overrun) وبقي مهام ناقصة */
    fun activeLockSlot(store: Store, now: Long = System.currentTimeMillis()): Slot? {
        if (!store.lockEnabled) return null
        val lead = store.leadMin * 60_000L
        val over = store.overrunMin * 60_000L
        for ((slot, t) in cityTimes(store)) {
            if (now >= t - lead && now <= t + over && pendingFor(store, slot).isNotEmpty()) return slot
        }
        return null
    }

    /** كل المهام الناقصة لأوقات بدأت نافذتها اليوم (للتذكير عند فتح التلفون) */
    fun pendingStarted(store: Store, now: Long = System.currentTimeMillis()): List<Task> {
        val lead = store.leadMin * 60_000L
        val out = mutableListOf<Task>()
        for ((slot, t) in cityTimes(store)) {
            if (now >= t - lead) out += pendingFor(store, slot)
        }
        return out
    }
}
