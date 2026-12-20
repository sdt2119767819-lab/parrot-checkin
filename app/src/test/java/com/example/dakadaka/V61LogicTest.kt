package com.example.dakadaka

import com.example.dakadaka.data.CheckInRecord
import com.example.dakadaka.data.CheckInStats
import com.example.dakadaka.data.CountdownEvent
import com.example.dakadaka.data.CountdownRepeat
import com.example.dakadaka.data.EmojiText
import com.example.dakadaka.data.FrequencyType
import com.example.dakadaka.data.HabitTask
import com.example.dakadaka.data.QuickTemplate
import com.example.dakadaka.data.QuickTemplateCodec
import com.example.dakadaka.data.TaskFrequency
import com.example.dakadaka.data.backup.BackupCodec
import com.example.dakadaka.ui.components.TaskEmojis
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class V61LogicTest {

    private fun task(
        id: String = "t1",
        createdDate: String = "2026-12-07",
        checkIns: Set<String> = emptySet(),
        endDate: String? = null,
        frequencyType: FrequencyType = FrequencyType.DAILY,
        frequencyValue: Int = TaskFrequency.ALL_DAYS_MASK,
        colorIndex: Int = 0,
        emoji: String = "✅"
    ): HabitTask = HabitTask(
        id = id,
        name = "测试任务",
        emoji = emoji,
        colorIndex = colorIndex,
        createdDate = createdDate,
        checkIns = checkIns,
        endDate = endDate,
        frequencyType = frequencyType,
        frequencyValue = frequencyValue
    )

    // ---------- 24 个图标与 12 套配色 ----------

    @Test
    fun taskEmojis_has24IconsWithMoneyFirst() {
        assertEquals(24, TaskEmojis.size)
        assertEquals(24, TaskEmojis.distinct().size)
        assertEquals(listOf("💰", "🪙", "💵"), TaskEmojis.take(3))
        // 4 行 × 6 列刚好铺满，不产生半行
        assertEquals(0, TaskEmojis.size % 6)
    }

    @Test
    fun backupCodec_keepsColorsUpTo11() {
        assertEquals(11, BackupCodec.MAX_COLOR_INDEX)
        val palette = (0..11).map { index ->
            task(id = "t$index", colorIndex = index)
        }
        val countdowns = (0..11).map { index ->
            CountdownEvent(
                id = "c$index",
                title = "事件 $index",
                anchorDate = "2026-12-21",
                repeat = CountdownRepeat.NONE,
                colorIndex = index,
                sortOrder = index
            )
        }
        val json = BackupCodec.encode(
            tasks = palette,
            countdowns = countdowns,
            focusSessions = emptyList(),
            appVersion = "0.6.1",
            exportedAt = Instant.parse("2026-12-18T02:00:00Z")
        )
        val decoded = BackupCodec.decode(json)
        assertEquals((0..11).toList(), decoded.tasks.map { it.colorIndex })
        assertEquals((0..11).toList(), decoded.countdowns.map { it.colorIndex })

        // 越界颜色按上限收敛，不会还原成负数或超范围
        val clamped = BackupCodec.decode(
            """{"schemaVersion":4,"tasks":[{"id":"x","name":"越界","colorIndex":99,"createdDate":"2026-12-01"}]}"""
        )
        assertEquals(11, clamped.tasks.single().colorIndex)
    }

    @Test
    fun emojiText_keepsWholeGraphemeAndTrims() {
        assertEquals("💰", EmojiText.sanitize("  💰  "))
        assertNull(EmojiText.sanitize("   "))
        assertNull(EmojiText.sanitize(null))
        assertEquals("👨‍👩‍👧", EmojiText.sanitize("👨‍👩‍👧 全家"))
        assertEquals("👍🏽", EmojiText.sanitize("👍🏽"))
        assertEquals("❤️", EmojiText.sanitize("❤️ 喜欢"))
        // 普通文字只取第一个字符，避免把整句话塞进图标位
        assertEquals("a", EmojiText.sanitize("abc"))
        assertTrue((EmojiText.sanitize("🏃".repeat(10)) ?: "").length <= EmojiText.MAX_LENGTH)
    }

    // ---------- 自定义快捷方式 ----------

    @Test
    fun quickTemplateCodec_sanitizeAndRoundTrip() {
        val raw = listOf(
            QuickTemplate(id = " a ", name = "  每天存 10 块  ", emoji = " 💰 ", colorIndex = 4),
            QuickTemplate(id = "b", name = "早睡", emoji = "🌙", colorIndex = 99),
            QuickTemplate(id = "a", name = "重复 id 应被丢弃", emoji = "🪙", colorIndex = 0),
            QuickTemplate(id = "c", name = "   ", emoji = "🪙", colorIndex = 0)
        )
        val cleaned = QuickTemplateCodec.sanitizeAll(raw)
        assertEquals(2, cleaned.size)
        assertEquals("a", cleaned[0].id)
        assertEquals("每天存 10 块", cleaned[0].name)
        assertEquals("💰", cleaned[0].emoji)
        assertEquals(4, cleaned[0].colorIndex)
        // 越界颜色按 12 套循环收敛
        assertEquals(3, cleaned[1].colorIndex)

        val restored = QuickTemplateCodec.decode(QuickTemplateCodec.encode(cleaned))
        assertEquals(cleaned, restored)
    }

    @Test
    fun quickTemplateCodec_handlesBrokenJsonAndLimits() {
        assertTrue(QuickTemplateCodec.decode(null).isEmpty())
        assertTrue(QuickTemplateCodec.decode("").isEmpty())
        assertTrue(QuickTemplateCodec.decode("not json").isEmpty())
        assertTrue(QuickTemplateCodec.decode("{}").isEmpty())
        assertTrue(QuickTemplateCodec.decode("""[{"id":"","name":"空 id"}]""").isEmpty())

        val tooMany = (1..20).map {
            QuickTemplate(id = "id$it", name = "快捷 $it", emoji = "✅", colorIndex = it)
        }
        assertEquals(QuickTemplateCodec.MAX_TEMPLATES, QuickTemplateCodec.sanitizeAll(tooMany).size)

        val longName = QuickTemplate(id = "x", name = "字".repeat(40), emoji = "✅", colorIndex = 0)
        assertEquals(
            QuickTemplateCodec.MAX_NAME_LENGTH,
            QuickTemplateCodec.sanitize(longName)!!.name.length
        )
        // 图标为空时退回默认对勾，不产生空图标任务
        assertEquals("✅", QuickTemplateCodec.sanitize(longName.copy(emoji = "  "))!!.emoji)
    }

    @Test
    fun backupCodec_quickTemplatesRoundTripAndLegacyCompat() {
        val templates = listOf(
            QuickTemplate(id = "q1", name = "攒钱", emoji = "💰", colorIndex = 4),
            QuickTemplate(id = "q2", name = "背单词", emoji = "📚", colorIndex = 1)
        )
        val json = BackupCodec.encode(
            tasks = listOf(task()),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.6.1",
            exportedAt = Instant.parse("2026-12-18T02:00:00Z")
        )
        // 不传快捷方式时也会写出空数组，保证格式稳定
        assertEquals(0, JSONObject(json).getJSONArray("quickTemplates").length())
        assertTrue(BackupCodec.decode(json).quickTemplates!!.isEmpty())

        val withTemplates = BackupCodec.encode(
            tasks = listOf(task()),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.6.1",
            quickTemplates = templates
        )
        val decoded = BackupCodec.decode(withTemplates)
        assertEquals(templates, decoded.quickTemplates)
        assertEquals(2, decoded.quickTemplateCount)

        // 旧备份没有该字段：quickTemplates 为 null，恢复时保持手机现有快捷方式
        val legacy = BackupCodec.decode(
            """{"schemaVersion":3,"tasks":[{"id":"a","name":"喝水","createdDate":"2026-12-01"}]}"""
        )
        assertNull(legacy.quickTemplates)
        assertEquals(0, legacy.quickTemplateCount)
        assertEquals(8, BackupCodec.SCHEMA_VERSION)
    }

    @Test
    fun backupCodec_writesCheckInRecordsFromAllRecords() {
        // 只有 checkIns（没有 checkInRecords map）的任务也要写出记录，避免恢复后丢次数信息
        val legacyTask = HabitTask(
            id = "legacy",
            name = "旧任务",
            emoji = "💧",
            colorIndex = 2,
            createdDate = "2026-12-01",
            checkIns = setOf("2026-12-01", "2026-12-02")
        )
        val json = BackupCodec.encode(
            tasks = listOf(legacyTask),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.6.1"
        )
        val records = JSONObject(json).getJSONArray("tasks").getJSONObject(0)
            .getJSONArray("checkInRecords")
        assertEquals(2, records.length())
        val decoded = BackupCodec.decode(json)
        assertEquals(1, decoded.tasks.single().countOn("2026-12-01"))
        assertTrue(decoded.tasks.single().doneOn("2026-12-02"))

        // 有随笔的记录也要一起写出
        val noted = legacyTask.copy(
            checkInRecords = mapOf(
                "2026-12-02" to CheckInRecord("2026-12-02", count = 2, done = true, note = "今天很稳")
            )
        )
        val notedJson = BackupCodec.encode(
            tasks = listOf(noted),
            countdowns = emptyList(),
            focusSessions = emptyList(),
            appVersion = "0.6.1"
        )
        assertEquals("今天很稳", BackupCodec.decode(notedJson).tasks.single().noteOn("2026-12-02"))
    }

    // ---------- 每周 N 次 + 归档连续天数边界 ----------

    @Test
    fun weeklyQuota_archivedWeekValidatesQuotaBeforeCounting() {
        // 12-07 周一创建，12-12 周六到期；配额 3 次，只完成 2 天 -> 归档后当前连续应为 0
        val unmet = task(
            createdDate = "2026-12-07",
            endDate = "2026-12-12",
            checkIns = setOf("2026-12-08", "2026-12-09"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 3
        )
        val anchor = LocalDate.of(2026, 12, 12)
        assertEquals(0, CheckInStats.currentStreak(unmet, anchor))
        val unmetLongest = CheckInStats.longestStreak(unmet, LocalDate.of(2026, 12, 18))
        assertEquals(0, unmetLongest)
        assertTrue(CheckInStats.currentStreak(unmet, anchor) <= unmetLongest)

        // 配额 2 次，完成 2 天 -> 归档后连续 = 2
        val met = unmet.copy(frequencyValue = 2)
        assertEquals(2, CheckInStats.currentStreak(met, anchor))
        assertEquals(2, CheckInStats.longestStreak(met, LocalDate.of(2026, 12, 18)))

        // 截止日所在周未达标，但前一周达标：当前连续必须中断为 0
        val previousWeekOk = task(
            createdDate = "2026-12-01",
            endDate = "2026-12-12",
            checkIns = setOf(
                "2026-12-01", "2026-12-02", // 11-30 那周（12-01 属于 11-30 周）完成 2 次
                "2026-12-08"                // 截止周只完成 1 次
            ),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 2
        )
        assertEquals(0, CheckInStats.currentStreak(previousWeekOk, anchor))
        val historicalLongest = CheckInStats.longestStreak(previousWeekOk, LocalDate.of(2026, 12, 18))
        assertEquals(2, historicalLongest)
        assertTrue(CheckInStats.currentStreak(previousWeekOk, anchor) <= historicalLongest)
    }

    @Test
    fun weeklyQuota_archivedTaskStreakNeverExceedsLongest() {
        val cases = listOf(
            // 截止周刚好达标
            task(
                createdDate = "2026-12-07",
                endDate = "2026-12-13",
                checkIns = setOf("2026-12-08", "2026-12-10", "2026-12-12"),
                frequencyType = FrequencyType.WEEKLY_QUOTA,
                frequencyValue = 3
            ),
            // 截止周超额完成（4 天 > 配额 3）
            task(
                createdDate = "2026-12-07",
                endDate = "2026-12-13",
                checkIns = setOf("2026-12-08", "2026-12-09", "2026-12-11", "2026-12-12"),
                frequencyType = FrequencyType.WEEKLY_QUOTA,
                frequencyValue = 3
            ),
            // 截止周一天没打
            task(
                createdDate = "2026-12-07",
                endDate = "2026-12-13",
                frequencyType = FrequencyType.WEEKLY_QUOTA,
                frequencyValue = 2
            ),
            // 当天到期（周三）且当周只完成 1 次
            task(
                createdDate = "2026-12-09",
                endDate = "2026-12-09",
                checkIns = setOf("2026-12-09"),
                frequencyType = FrequencyType.WEEKLY_QUOTA,
                frequencyValue = 1
            )
        )
        cases.forEach { task ->
            val endDate = LocalDate.parse(task.endDate!!)
            val current = CheckInStats.currentStreak(task, endDate)
            val longest = CheckInStats.longestStreak(task, LocalDate.of(2026, 12, 18))
            assertTrue("当前连续 $current 不应大于最长连续 $longest", current <= longest)
        }
    }

    @Test
    fun weeklyQuota_openWeekStillCountsProgressWithoutQuotaCheck() {
        // 未归档（永久有效）任务：当前周未打满也先把已完成天数计入连续
        val open = task(
            createdDate = "2026-12-07",
            checkIns = setOf("2026-12-08", "2026-12-10"),
            frequencyType = FrequencyType.WEEKLY_QUOTA,
            frequencyValue = 3
        )
        assertEquals(2, CheckInStats.currentStreak(open, LocalDate.of(2026, 12, 11)))
        assertFalse(CheckInStats.currentStreak(open, LocalDate.of(2026, 12, 11)) < 0)
    }
}