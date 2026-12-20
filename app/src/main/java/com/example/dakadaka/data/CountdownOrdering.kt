package com.example.dakadaka.data

import java.time.LocalDate

/** 倒数日统一排序：与倒数日页一致——未来（含今天）在前、越近越靠前；已过的在后、离今天越近越靠前。 */
object CountdownOrdering {

    fun sorted(
        countdowns: List<CountdownEvent>,
        today: LocalDate
    ): List<Pair<CountdownEvent, CountdownDisplay>> =
        countdowns
            .map { event -> event to CountdownMath.compute(event, today) }
            .sortedWith(
                compareBy<Pair<CountdownEvent, CountdownDisplay>> { it.second.primaryDays < 0 }
                    .thenBy {
                        if (it.second.primaryDays < 0) -it.second.primaryDays else it.second.primaryDays
                    }
                    .thenBy { it.first.sortOrder }
            )
}