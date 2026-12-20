package com.example.dakadaka.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * v0.9.2 回收站纯逻辑：排序、删除时间格式化、多选集合辅助与过期任务恢复防回弹。
 * 仓库、回收站页面与单元测试共用这一套规则，避免各处行为分叉。
 */
object TrashRules {

    private val deletedAtFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA)

    /** 按删除时间降序（最近删除的最前），时间相同按 id 稳定排序。 */
    fun sortByDeletedAtDesc(tasks: List<HabitTask>): List<HabitTask> =
        tasks.sortedWith(
            compareByDescending<HabitTask> { it.deletedAt ?: Long.MIN_VALUE }
                .thenBy { it.id }
        )

    /** 例如「删除于 12月19日 14:50」。 */
    fun formatDeletedAt(
        deletedAt: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val time = Instant.ofEpochMilli(deletedAt).atZone(zoneId).toLocalDateTime()
        return "删除于 ${deletedAtFormatter.format(time)}"
    }

    /** 回收站卡片副标题：删除于 12月19日 14:50 · 累计 X 天。 */
    fun statusLine(
        task: HabitTask,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val deleted = task.deletedAt?.let { formatDeletedAt(it, zoneId) } ?: "已删除"
        return "$deleted · 累计 ${task.checkIns.size} 天"
    }

    /** 多选：切换单个 id 的选中状态。 */
    fun toggleSelection(selected: Set<String>, id: String): Set<String> =
        if (id in selected) selected - id else selected + id

    /** 多选：全选当前列表里的有效 id。 */
    fun selectAll(ids: Collection<String>): Set<String> =
        ids.filter { it.isNotBlank() }.toSet()

    /** 多选：取消全选。 */
    fun deselectAll(): Set<String> = emptySet()

    /** 当前列表是否已全部选中（空列表不算全选）。 */
    fun isAllSelected(selected: Set<String>, ids: Collection<String>): Boolean =
        ids.isNotEmpty() && ids.all { it in selected }

    /** 清理已经不在回收站列表里的失效选中 id（恢复、永久删除或备份恢复之后调用）。 */
    fun sanitizeSelection(selected: Set<String>, validIds: Collection<String>): Set<String> {
        val valid = validIds.toSet()
        return selected.filter { it in valid }.toSet()
    }

    /**
     * 过期 DELETE 任务恢复防回弹：
     * 如果任务设置了有效期 + ExpireAction.DELETE 且 endDate 已经早于今天，
     * 恢复时清空 endDate 并把 expireAction 改成 ARCHIVE，避免下一次 cleanupExpired 又把它扫回回收站。
     * 同时统一清空 deletedAt，让任务回到正常列表。
     */
    fun prepareForRestore(task: HabitTask, today: LocalDate): HabitTask {
        val end = task.endDate?.let { DateText.parse(it) }
        val expiredDelete = task.expireAction == ExpireAction.DELETE &&
            end != null &&
            end.isBefore(today)
        val adjusted = if (expiredDelete) {
            task.copy(
                endDate = null,
                expireAction = ExpireAction.ARCHIVE
            )
        } else {
            task
        }
        return adjusted.copy(deletedAt = null)
    }
}