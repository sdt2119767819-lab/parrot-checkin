package com.example.dakadaka.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TaskEntity::class,
        CheckInEntity::class,
        CountdownEntity::class,
        FocusSessionEntity::class,
        TempTodoEntity::class,
        SchedulePlanEntity::class,
        ScheduleItemEntity::class
    ],
    version = 9,
    exportSchema = true
)
abstract class DakaDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    abstract fun countdownDao(): CountdownDao

    abstract fun focusDao(): FocusDao

    abstract fun tempTodoDao(): TempTodoDao

    abstract fun scheduleDao(): ScheduleDao

    companion object {
        private const val DB_NAME = "daka.db"

        /** v1 → v2：任务表新增每日提醒时间（可为空）。 */
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN reminderTime TEXT")
            }
        }

        /** v2 → v3：新增自定义提醒文案与暂停/归档标记（旧任务默认未暂停）。 */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN reminderMessage TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN paused INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 → v4：任务新增有效期与到期处理方式（旧任务默认永久、归档）；新增倒数日表。 */
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN endDate TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN expireAction TEXT NOT NULL DEFAULT 'ARCHIVE'")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `countdowns` (" +
                        "`id` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`anchorDate` TEXT NOT NULL, " +
                        "`repeat` TEXT NOT NULL, " +
                        "`colorIndex` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v4 → v5：新增打卡频率、每日目标、单日计次与随笔字段，以及番茄钟专注记录表。 */
        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `frequencyType` TEXT NOT NULL DEFAULT 'DAILY'")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `frequencyValue` INTEGER NOT NULL DEFAULT 127")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `dailyTarget` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `check_ins` ADD COLUMN `count` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `check_ins` ADD COLUMN `done` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `check_ins` ADD COLUMN `note` TEXT")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `focus_sessions` (" +
                        "`id` TEXT NOT NULL, " +
                        "`taskId` TEXT NOT NULL, " +
                        "`date` TEXT NOT NULL, " +
                        "`minutes` INTEGER NOT NULL, " +
                        "`completedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`taskId`) REFERENCES `tasks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_taskId` ON `focus_sessions` (`taskId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_sessions_date` ON `focus_sessions` (`date`)")
            }
        }

        /** v5 → v6：任务新增所属时段 timeSlot（默认 ANYTIME）；打卡记录新增请假标记 skipped（默认 0）。 */
        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN timeSlot TEXT NOT NULL DEFAULT 'ANYTIME'")
                db.execSQL("ALTER TABLE check_ins ADD COLUMN skipped INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v6 → v7：新增独立临时待办表（不参与打卡统计、每日重置与提醒）。 */
        internal val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `temp_todos` (" +
                        "`id` TEXT NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`createdDate` TEXT NOT NULL, " +
                        "`reminderTime` TEXT, " +
                        "`note` TEXT, " +
                        "`done` INTEGER NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v7 → v8：新增日程表 / 日程条目两张表（多表切换与时间轴）。 */
        internal val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `schedule_plans` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`isActive` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `schedule_items` (" +
                        "`id` TEXT NOT NULL, " +
                        "`planId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`startTime` TEXT NOT NULL, " +
                        "`endTime` TEXT, " +
                        "`note` TEXT, " +
                        "`colorIndex` INTEGER NOT NULL, " +
                        "`remindEnabled` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`planId`) REFERENCES `schedule_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_schedule_items_planId` ON `schedule_items` (`planId`)")
            }
        }

        /** v8 → v9：任务表新增可空 deletedAt（回收站时间戳）；老任务默认 NULL（正常任务）。 */
        internal val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN deletedAt INTEGER")
            }
        }

        /** 从任意旧版本迁到当前版本的完整迁移列表，也供迁移校验测试使用。 */
        internal fun migrations(): Array<Migration> =
            arrayOf(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9
            )

        @Volatile
        private var instance: DakaDatabase? = null

        fun getInstance(context: Context): DakaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    DakaDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*migrations())
                    .build()
                    .also { instance = it }
            }
    }
}