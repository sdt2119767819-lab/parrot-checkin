package com.example.dakadaka.data

/**
 * 请假（skipped）状态机的纯决策，供仓库写入数据库与单元测试共用。
 * 规则：请假记录 count = 0、done = false，保留当天随笔；一旦产生有效打卡，请假标记自动清除。
 */
sealed interface CheckInSkipMutation {
    /** 写入 / 更新当天记录。 */
    data class Upsert(
        val count: Int,
        val done: Boolean,
        val skipped: Boolean,
        val note: String?
    ) : CheckInSkipMutation

    /** 删除当天整行记录。 */
    data object Delete : CheckInSkipMutation
}

object CheckInSkipRules {

    /** 设为请假：清空次数与达标状态，保留已有随笔。 */
    fun toSkipped(note: String?): CheckInSkipMutation =
        CheckInSkipMutation.Upsert(count = 0, done = false, skipped = true, note = note)

    /**
     * 取消请假：没有随笔且没有次数时直接删除整行；
     * 有随笔时保留随笔，把次数、达标与请假标记清空。
     */
    fun fromSkipped(count: Int, note: String?): CheckInSkipMutation =
        if (note == null && count <= 0) {
            CheckInSkipMutation.Delete
        } else {
            CheckInSkipMutation.Upsert(count = 0, done = false, skipped = false, note = note)
        }

    /**
     * 首页 / 详情页顶部圆圈单击：仅当当天「已请假且未达标」时接管为取消请假、回到待打卡；
     * 返回 null 表示不归请假状态机处理，走常规计次 / 重置逻辑。
     */
    fun cancelSkipOnAdvance(
        skipped: Boolean,
        done: Boolean,
        count: Int,
        note: String?
    ): CheckInSkipMutation? =
        if (skipped && !done) fromSkipped(count, note) else null

    /** toggle / mark / 有效计次（count > 0）写入打卡后，请假标记一律清除。 */
    fun skippedAfterCheckIn(): Boolean = false
}