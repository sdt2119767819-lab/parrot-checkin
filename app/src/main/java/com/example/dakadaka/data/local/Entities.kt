package com.example.dakadaka.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/** 任务表。 */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val createdDate: String,
    val sortOrder: Int,
    val reminderTime: String? = null,
    val reminderMessage: String? = null,
    val paused: Boolean = false,
    /** 有效期最后一天（ISO yyyy-MM-dd）；null 表示永久。 */
    val endDate: String? = null,
    /** 到期处理方式：ARCHIVE 归档 / DELETE 删除。 */
    val expireAction: String = "ARCHIVE",
    /** 打卡频率：DAILY / DAYS_OF_WEEK / WEEKLY_QUOTA。 */
    val frequencyType: String = "DAILY",
    /** 指定星期掩码（1..127）或每周目标天数（1..6）；DAILY 固定 127。 */
    val frequencyValue: Int = 127,
    /** 每日目标次数（1..20）。 */
    val dailyTarget: Int = 1,
    /** 所属时段：ANYTIME 随时（默认）/ MORNING 晨间 / EVENING 晚间。 */
    val timeSlot: String = "ANYTIME",
    /** v0.9.2 回收站删除时间戳（毫秒）；null 表示正常任务，非空表示在回收站中。 */
    val deletedAt: Long? = null
)

/** 倒数日表：固定日期或每周/每月/每年重复。 */
@Entity(tableName = "countdowns")
data class CountdownEntity(
    @PrimaryKey val id: String,
    val title: String,
    val anchorDate: String,
    val repeat: String,
    val colorIndex: Int,
    val sortOrder: Int
)

/** 打卡记录表：一条记录 = 某个任务在某一天的打卡记录（可计次、可写随笔）。 */
@Entity(
    tableName = "check_ins",
    primaryKeys = ["taskId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId")]
)
data class CheckInEntity(
    val taskId: String,
    val date: String,
    /** 当日已完成次数（>= 1；仅写随笔时为 0）。 */
    val count: Int = 1,
    /** 当日是否已达标完成。 */
    val done: Boolean = true,
    /** 当日一句话打卡随笔（最多 80 字）。 */
    val note: String? = null,
    /** 当日是否请假（跳过今天）；与 done 互斥，请假不增加累计天数也不断签。 */
    val skipped: Boolean = false
)

/** 番茄钟专注记录表：自然完成一次专注写入一条。 */
@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("taskId"), Index("date")]
)
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val date: String,
    val minutes: Int,
    val completedAt: Long
)

/** 临时待办表：独立于打卡任务，不参与每日重置、统计、提醒与桌面小组件。 */
@Entity(tableName = "temp_todos")
data class TempTodoEntity(
    @PrimaryKey val id: String,
    val content: String,
    /** 创建日期（ISO yyyy-MM-dd），自动记录。 */
    val createdDate: String,
    /** 可选提醒时间（HH:mm），仅记录不通知。 */
    val reminderTime: String? = null,
    /** 可选备注。 */
    val note: String? = null,
    val done: Boolean = false,
    val sortOrder: Int = 0
)

/** 日程表（计划表）：可建多套，其中至多一套生效。 */
@Entity(tableName = "schedule_plans")
data class SchedulePlanEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sortOrder: Int,
    val isActive: Boolean
)

/** 日程条目：属于一张日程表，删除表时级联删除。 */
@Entity(
    tableName = "schedule_items",
    foreignKeys = [
        ForeignKey(
            entity = SchedulePlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("planId")]
)
data class ScheduleItemEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val title: String,
    val startTime: String,
    val endTime: String? = null,
    val note: String? = null,
    val colorIndex: Int = 0,
    val remindEnabled: Boolean = false
)

/** 查询结果：日程表 + 它包含的全部条目。 */
data class SchedulePlanWithItems(
    @Embedded val plan: SchedulePlanEntity,
    @Relation(parentColumn = "id", entityColumn = "planId")
    val items: List<ScheduleItemEntity>
)

/** 查询结果：任务 + 它的全部打卡记录。 */
data class TaskWithCheckIns(
    @Embedded val task: TaskEntity,
    @Relation(parentColumn = "id", entityColumn = "taskId")
    val checkIns: List<CheckInEntity>
)