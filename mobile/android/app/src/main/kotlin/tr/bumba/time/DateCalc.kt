package tr.bumba.time

import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/**
 * Tarih hesaplama kuralları (iOS'taki SaatCore/DateCalc.swift ve sitedeki src/js/dates.js ile aynı):
 * iş günü hafta sonu 0, resmî tatil 0, arife (yarım gün) 0,5, diğer günler 1.
 */
object DateCalc {
    data class Ymd(val years: Int, val months: Int, val days: Int)

    fun days(a: LocalDate, b: LocalDate): Int = ChronoUnit.DAYS.between(a, b).toInt()

    /** Ay ekler; hedef ayda o gün yoksa ayın son günü (LocalDate.plusMonths da böyle davranır) */
    fun addMonths(d: LocalDate, n: Int): LocalDate = d.plusMonths(n.toLong())

    /** a'dan b'ye tamamlanan yıl, ay, gün (a ≤ b): önce sığan en çok ay eklenir, kalan gündür (31 Ocak → 1 Mart = 1 ay 1 gün) */
    fun ymd(a: LocalDate, b: LocalDate): Ymd {
        var total = (b.year - a.year) * 12 + (b.monthValue - a.monthValue)
        if (addMonths(a, total).isAfter(b)) total -= 1
        return Ymd(total / 12, total % 12, days(addMonths(a, total), b))
    }

    /** Tatil ve yarım gün ağırlıkları (ISO tarih → 0 ya da 0,5); takvim verisinden */
    val offDays: Map<LocalDate, Double> by lazy {
        val out = HashMap<LocalDate, Double>()
        for ((day, list) in AppData.events) {
            for (e in list) {
                if (e.date != day) continue
                if (e.type == "holiday") out[day] = 0.0 else if (e.type == "half" && day !in out) out[day] = 0.5
            }
        }
        out
    }

    fun workWeight(d: LocalDate, off: Map<LocalDate, Double> = offDays): Double =
        if (d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY) 0.0 else off[d] ?: 1.0

    /** [a, b) arasındaki iş günü (başlangıç dahil, bitiş hariç) */
    fun workdays(a: LocalDate, b: LocalDate, off: Map<LocalDate, Double> = offDays): Double {
        var w = 0.0
        var d = a
        while (d.isBefore(b)) {
            w += workWeight(d, off)
            d = d.plusDays(1)
        }
        return w
    }

    /** Tarihe n iş günü ekler (negatifse çıkarır); ağırlığı sıfır olmayan her gün bir sayılır */
    fun addWorkdays(a: LocalDate, n: Int, off: Map<LocalDate, Double> = offDays): LocalDate {
        var cur = a
        var left = kotlin.math.abs(n)
        val step = if (n < 0) -1L else 1L
        while (left > 0) {
            cur = cur.plusDays(step)
            if (workWeight(cur, off) > 0) left--
        }
        return cur
    }

    /** Sonraki doğum günü (bugünse bugün); 29 Şubat artık olmayan yılda 28 Şubat */
    fun nextBirthday(birth: LocalDate, today: LocalDate): LocalDate {
        fun inYear(y: Int) = LocalDate.of(y, birth.monthValue, 1).let { it.withDayOfMonth(minOf(birth.dayOfMonth, it.lengthOfMonth())) }
        val thisYear = inYear(today.year)
        return if (!thisYear.isBefore(today)) thisYear else inYear(today.year + 1)
    }
}
