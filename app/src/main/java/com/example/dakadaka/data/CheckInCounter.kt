package com.example.dakadaka.data

/**
 * 单日计次的纯状态转换（次数与达标状态），供仓库与单元测试共用。
 * reset = true 表示本次操作把当天进度归零：无随笔时删行，有随笔时保留随笔并置 count=0 / done=false。
 */
data class CheckInStep(
    val count: Int,
    val done: Boolean,
    val reset: Boolean = false
)

object CheckInCounter {

    private fun safeTarget(target: Int): Int =
        target.coerceIn(1, TaskFrequency.MAX_DAILY_TARGET)

    /** 首页/详情页顶部圆圈：未满 +1，刚好打满 done=true；已达标的再次点击重置归零。 */
    fun advance(currentCount: Int, currentDone: Boolean, target: Int): CheckInStep {
        val safeTarget = safeTarget(target)
        if (currentDone) return CheckInStep(count = 0, done = false, reset = true)
        val next = (currentCount.coerceAtLeast(0) + 1).coerceAtMost(safeTarget)
        return CheckInStep(count = next, done = next >= safeTarget)
    }

    /** 月历单击：未达标直接记为打满；已达标取消（保留随笔由仓库处理）。 */
    fun toggle(currentDone: Boolean, target: Int): CheckInStep {
        val safeTarget = safeTarget(target)
        return if (currentDone) {
            CheckInStep(count = 0, done = false, reset = true)
        } else {
            CheckInStep(count = safeTarget, done = true)
        }
    }

    /** 通知栏/小组件幂等打卡：已达标保持原样；未达标只 +1。 */
    fun mark(currentCount: Int, currentDone: Boolean, target: Int): CheckInStep {
        val safeTarget = safeTarget(target)
        if (currentDone) {
            return CheckInStep(count = currentCount.coerceIn(0, safeTarget), done = true)
        }
        val next = (currentCount.coerceAtLeast(0) + 1).coerceAtMost(safeTarget)
        return CheckInStep(count = next, done = next >= safeTarget)
    }

    /** 手动微调次数：限制在 0..target，count >= 1 且达到目标才算达标。 */
    fun set(count: Int, target: Int): CheckInStep {
        val safeTarget = safeTarget(target)
        val safeCount = count.coerceIn(0, safeTarget)
        return CheckInStep(count = safeCount, done = safeCount > 0 && safeCount >= safeTarget)
    }

    /** 编辑任务修改每日目标后，只重算「今天」已有次数记录的 done 状态。 */
    fun recalculateDone(count: Int, newTarget: Int): Boolean {
        val safeTarget = safeTarget(newTarget)
        return count > 0 && count >= safeTarget
    }
}