package com.mizan.budget.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

data class CycleWeek(
    val weekNumber: Int,
    val start: LocalDate,
    val endInclusive: LocalDate
) {
    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(endInclusive)

    fun startMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        start.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endExclusiveMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        endInclusive.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun formatShortRange(): String =
        "${start.format(WEEK_SHORT_FMT)} – ${endInclusive.format(WEEK_SHORT_FMT)}"

    companion object {
        private val WEEK_SHORT_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    }
}

data class BudgetCycle(
    val start: LocalDate,
    val endInclusive: LocalDate
) {
    val key: String get() = "${start}_${endInclusive}"
    val totalDays: Int get() = (ChronoUnit.DAYS.between(start, endInclusive) + 1).toInt().coerceAtLeast(1)

    /**
     * Splits the cycle into 4 weeks aligned to weekly Telda top-up cadence
     * (for a Day 26 cycle: Days 26–2, 3–10, 11–18, 19–25).
     */
    fun weeks(): List<CycleWeek> {
        val w1End = start.plusDays(6).coerceAtMost(endInclusive)
        val w2Start = w1End.plusDays(1).coerceAtMost(endInclusive)
        val w2End = w2Start.plusDays(7).coerceAtMost(endInclusive)
        val w3Start = w2End.plusDays(1).coerceAtMost(endInclusive)
        val w3End = w3Start.plusDays(7).coerceAtMost(endInclusive)
        val w4Start = w3End.plusDays(1).coerceAtMost(endInclusive)
        return listOf(
            CycleWeek(1, start, w1End),
            CycleWeek(2, w2Start, w2End),
            CycleWeek(3, w3Start, w3End),
            CycleWeek(4, w4Start, endInclusive)
        )
    }

    fun weekNumberFor(date: LocalDate): Int {
        val list = weeks()
        return list.firstOrNull { it.contains(date) }?.weekNumber
            ?: if (date.isBefore(start)) 1 else 4
    }

    fun startMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        start.atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endExclusiveMillis(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        endInclusive.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun contains(date: LocalDate): Boolean = !date.isBefore(start) && !date.isAfter(endInclusive)

    fun formatLabel(referenceYear: Int = LocalDate.now().year): String {
        return if (start.dayOfMonth == 1 && endInclusive.dayOfMonth == start.lengthOfMonth() && start.month == endInclusive.month) {
            start.format(MONTH_YEAR_FMT)
        } else if (start.year != endInclusive.year || start.year != referenceYear) {
            "${start.format(SHORT_DAY_YEAR_FMT)} – ${endInclusive.format(SHORT_DAY_YEAR_FMT)}"
        } else {
            "${start.format(SHORT_DAY_FMT)} – ${endInclusive.format(SHORT_DAY_FMT)}"
        }
    }

    fun shift(deltaMonths: Long, startDay: Int): BudgetCycle {
        val safeStart = startDay.coerceIn(1, 28)
        val newStart = start.plusMonths(deltaMonths).withDayOfMonth(safeStart)
        return forCycleStart(newStart, safeStart)
    }

    companion object {
        private val SHORT_DAY_FMT = DateTimeFormatter.ofPattern("MMM d", Locale.US)
        private val SHORT_DAY_YEAR_FMT = DateTimeFormatter.ofPattern("MMM d ''yy", Locale.US)
        private val MONTH_YEAR_FMT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US)

        fun forDate(date: LocalDate, startDay: Int): BudgetCycle {
            val safeStart = startDay.coerceIn(1, 28)
            if (safeStart == 1) {
                val s = date.withDayOfMonth(1)
                return BudgetCycle(s, date.withDayOfMonth(date.lengthOfMonth()))
            }
            val start = if (date.dayOfMonth >= safeStart) {
                date.withDayOfMonth(safeStart)
            } else {
                date.minusMonths(1).withDayOfMonth(safeStart)
            }
            return forCycleStart(start, safeStart)
        }

        private fun forCycleStart(start: LocalDate, safeStart: Int): BudgetCycle {
            if (safeStart == 1) {
                return BudgetCycle(start.withDayOfMonth(1), start.withDayOfMonth(start.lengthOfMonth()))
            }
            val nextStart = start.plusMonths(1).withDayOfMonth(safeStart)
            return BudgetCycle(start, nextStart.minusDays(1))
        }
    }
}
