package com.example.dakadaka.data

import java.time.LocalDate

/**
 * 首页任务排序的纯逻辑：
 * 排序只在「首页当前可见的活跃任务」之间交换相邻位置，暂停/归档任务留在原处，不阻塞移动。
 */
internal object TaskOrdering {

    /** 与 [TaskExpiry.isActive] 等价的轻量判断，供只持有数据库实体字段的仓库层使用。 */
    fun isActive(paused: Boolean, endDate: String?, today: LocalDate): Boolean {
        if (paused) return false
        val end = endDate?.let { DateText.parse(it) } ?: return true
        return !today.isAfter(end)
    }

    /**
     * 到期自动删除判定：手动暂停中的任务即使过了原截止日也不删；
     * 只有未暂停、选择了「到期删除」且今天已超过 endDate 的任务才清理。
     */
    fun shouldAutoDelete(
        paused: Boolean,
        expireAction: ExpireAction,
        endDate: String?,
        today: LocalDate
    ): Boolean {
        if (paused) return false
        if (expireAction != ExpireAction.DELETE) return false
        val end = endDate?.let { DateText.parse(it) } ?: return false
        return today.isAfter(end)
    }

    /**
     * 把 [id] 在活跃任务中上移（-1）或下移（+1）一位，返回重排后的完整 id 顺序。
     * 找不到活跃任务、目标已是边界或方向为 0 时返回 null（无需改动）。
     */
    fun move(
        orderedIds: List<String>,
        activeIds: List<String>,
        id: String,
        direction: Int
    ): List<String>? {
        if (direction == 0) return null
        val activeIndex = activeIds.indexOf(id)
        if (activeIndex < 0) return null
        val targetId = activeIds.getOrNull(activeIndex + direction) ?: return null

        val current = orderedIds.toMutableList()
        val from = current.indexOf(id)
        val to = current.indexOf(targetId)
        if (from < 0 || to < 0) return null

        val moved = current.removeAt(from)
        current.add(to, moved)
        return current
    }
}