package com.example.dakadaka.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** 倒数日的重复方式。 */
enum class CountdownRepeat {
    NONE, WEEKLY, MONTHLY, YEARLY;

    companion object {
        fun fromStorage(raw: String?): CountdownRepeat =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/** 一个倒数日：固定日期，或按每周/每月/每年重复。 */
data class CountdownEvent(
    val id: String,
    val title: String,
    /** 基准日期（首次发生日期），ISO yyyy-MM-dd。 */
    val anchorDate: String,
    val repeat: CountdownRepeat = CountdownRepeat.NONE,
    val colorIndex: Int = 0,
    val sortOrder: Int = 0
)

/** 界面展示所需的计算结果。 */
data class CountdownDisplay(
    /** 主日期：固定日期就是基准日；重复事件是下一次（含今天）的发生日。 */
    val primaryDate: LocalDate,
    /** 主日期相对今天的天数：>0 未来（还有），<0 已过，=0 就是今天。对于重复事件恒 >= 0。 */
    val primaryDays: Long,
    /** 重复事件的上一次已过天数（上一次发生日到今天，恒 >= 0）；无上一次时为 null。 */
    val previousDays: Long?,
    /** 重复事件上一次发生日期。 */
    val previousDate: LocalDate?
)

/**
 * 倒数日计算（纯函数，方便单元测试）：
 * - 固定日期：未来「还有 N 天」、过去「已过 N 天」、当天「就是今天」；
 * - 每周 +7 天；每月遇到小月把 31 号截到月末且不漂移；每年 2 月 29 日在平年截到 2 月 28 日；
 * - 重复事件主显示最近一次（含今天）的「还有 N 天 / 就是今天」，并给上一次的「已过 N 天」。
 */
object CountdownMath {

    fun compute(event: CountdownEvent, today: LocalDate): CountdownDisplay {
        val anchor = DateText.parse(event.anchorDate) ?: today
        if (event.repeat == CountdownRepeat.NONE) {
            val days = ChronoUnit.DAYS.between(today, anchor)
            return CountdownDisplay(
                primaryDate = anchor,
                primaryDays = days,
                previousDays = null,
                previousDate = null
            )
        }
        val next = nextOccurrence(anchor, event.repeat, today)
        val previous = previousOccurrence(anchor, event.repeat, next)
        return CountdownDisplay(
            primaryDate = next,
            primaryDays = ChronoUnit.DAYS.between(today, next),
            previousDays = previous?.let { ChronoUnit.DAYS.between(it, today) },
            previousDate = previous
        )
    }

    /** 重复事件在 today 当天或之后最近的一次发生日（today 是发生日时返回 today）。 */
    fun nextOccurrence(anchor: LocalDate, repeat: CountdownRepeat, today: LocalDate): LocalDate {
        if (repeat == CountdownRepeat.NONE) return anchor
        if (!today.isAfter(anchor) && isOccurrence(anchor, repeat, today)) {
            // today 在 anchor 之前时，第一次发生就是 anchor
            return anchor
        }
        return when (repeat) {
            CountdownRepeat.WEEKLY -> {
                if (!today.isAfter(anchor)) {
                    anchor
                } else {
                    val days = ChronoUnit.DAYS.between(anchor, today)
                    val steps = (days + 6) / 7
                    anchor.plusWeeks(steps)
                }
            }
            CountdownRepeat.MONTHLY -> {
                val anchorMonth = YearMonth.from(anchor)
                val todayMonth = YearMonth.from(today)
                var month = if (todayMonth.isBefore(anchorMonth)) anchorMonth else todayMonth
                var candidate = monthlyOccurrence(anchor, month)
                if (candidate.isBefore(anchor) || candidate.isBefore(today)) {
                    month = month.plusMonths(1)
                    candidate = monthlyOccurrence(anchor, month)
                }
                candidate
            }
            CountdownRepeat.YEARLY -> {
                var year = maxOf(anchor.year, today.year)
                var candidate = yearlyOccurrence(anchor, year)
                if (candidate.isBefore(anchor) || candidate.isBefore(today)) {
                    year += 1
                    candidate = yearlyOccurrence(anchor, year)
                }
                candidate
            }
            CountdownRepeat.NONE -> anchor
        }
    }

    /** next 那次发生之前的最接近的一次发生日；不存在（锚点之前）时返回 null。 */
    fun previousOccurrence(anchor: LocalDate, repeat: CountdownRepeat, next: LocalDate): LocalDate? {
        if (repeat == CountdownRepeat.NONE) return null
        val prev = when (repeat) {
            CountdownRepeat.WEEKLY -> next.minusWeeks(1)
            CountdownRepeat.MONTHLY -> monthlyOccurrence(anchor, YearMonth.from(next).minusMonths(1))
            CountdownRepeat.YEARLY -> yearlyOccurrence(anchor, next.year - 1)
            CountdownRepeat.NONE -> return null
        }
        return if (prev.isBefore(anchor)) null else prev
    }

    private fun isOccurrence(anchor: LocalDate, repeat: CountdownRepeat, date: LocalDate): Boolean = when (repeat) {
        CountdownRepeat.NONE -> date == anchor
        CountdownRepeat.WEEKLY -> ChronoUnit.DAYS.between(anchor, date) % 7L == 0L
        CountdownRepeat.MONTHLY ->
            !date.isBefore(anchor) &&
                date.dayOfMonth == minOf(anchor.dayOfMonth, date.lengthOfMonth())
        CountdownRepeat.YEARLY ->
            !date.isBefore(anchor) &&
                date.monthValue == anchor.monthValue &&
                date.dayOfMonth == minOf(anchor.dayOfMonth, date.lengthOfMonth())
    }

    /** 某个月的「几号」：超过当月天数时截到当月最后一天，锚点日本身不变。 */
    private fun monthlyOccurrence(anchor: LocalDate, month: YearMonth): LocalDate {
        val day = minOf(anchor.dayOfMonth, month.lengthOfMonth())
        return month.atDay(day)
    }

    /** 某年的「几月几号」：2 月 29 日在平年截到 2 月 28 日，锚点日本身不变。 */
    private fun yearlyOccurrence(anchor: LocalDate, year: Int): LocalDate {
        val month = YearMonth.of(year, anchor.monthValue)
        val day = minOf(anchor.dayOfMonth, month.lengthOfMonth())
        return month.atDay(day)
    }
}