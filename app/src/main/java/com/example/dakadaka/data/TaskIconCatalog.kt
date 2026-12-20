package com.example.dakadaka.data

/**
 * v0.9.0 统一手绘线条图标目录（24 个预设）。
 *
 * 方案 A（零破坏兼容）：
 * - 新版预设图标在数据库 / 备份 / 快捷方式里仍复用 `emoji: String` 字段，保存为 `"icon:<key>"`；
 * - 老版本已保存的 Emoji（如 `"💰"`）保持原值不改写，界面继续按 Emoji 渲染；
 * - 用户编辑老任务时可在图标网格里一键切换到新版线条图标。
 */
data class TaskIconDef(
    /** 语义化 key，例如 money_bag。 */
    val key: String,
    /** 中文无障碍名称。 */
    val label: String,
    /** 对应的旧版预设 Emoji（仅用于旧值识别与纯文本兜底，不会被写回老任务）。 */
    val legacyEmojis: List<String>
) {
    /** 存储用完整 ID：固定前缀 `"icon:"`。 */
    val id: String get() = "${TaskIconCatalog.PREFIX}$key"
}

object TaskIconCatalog {

    const val PREFIX = "icon:"
    const val COLUMNS = 6

    /** 新建任务的默认图标：破土小芽，寓意习惯慢慢生长。 */
    const val DEFAULT_ICON = "icon:sprout"

    val entries: List<TaskIconDef> = listOf(
        TaskIconDef("money_bag", "钱袋", listOf("💰")),
        TaskIconDef("coin", "金币", listOf("🪙")),
        TaskIconDef("banknote", "钞票", listOf("💵", "💴", "💶", "💷", "💸")),
        TaskIconDef("trend_up", "趋势", listOf("📈", "📉", "📊")),
        TaskIconDef("book", "阅读", listOf("📚", "📖", "📕", "📗", "📘", "📙")),
        TaskIconDef("pen", "写作", listOf("✍️", "✍", "✒️", "🖊️", "📝")),
        TaskIconDef("run", "跑步", listOf("🏃", "🏃‍♂️", "🏃‍♀️", "👟")),
        TaskIconDef("dumbbell", "健身", listOf("💪", "🏋️", "🏋", "🏋️‍♂️")),
        TaskIconDef("lotus", "冥想", listOf("🧘", "🧘‍♂️", "🧘‍♀️", "🪷")),
        TaskIconDef("droplet", "喝水", listOf("💧", "🚰")),
        TaskIconDef("bowl", "轻食", listOf("🥗", "🥣", "🍲")),
        TaskIconDef("moon", "早睡", listOf("🌙", "🌛", "🌜", "😴")),
        TaskIconDef("laptop", "编程办公", listOf("💻", "🖥️", "⌨️")),
        TaskIconDef("target", "专注目标", listOf("🎯")),
        TaskIconDef("palette", "画画", listOf("🎨", "🖌️", "🖍️")),
        TaskIconDef("broom", "整理", listOf("🧹", "🧼", "🧺")),
        TaskIconDef("apple", "水果", listOf("🍎", "🍏", "🍊", "🍌", "🍓")),
        TaskIconDef("cup", "喝茶咖啡", listOf("🍵", "☕", "🫖")),
        TaskIconDef("pill", "吃药补剂", listOf("💊", "🩹", "💉")),
        TaskIconDef("music", "音乐吉他", listOf("🎸", "🎵", "🎶", "🎹", "🎤")),
        TaskIconDef("camera", "摄影", listOf("📷", "📸", "🎥")),
        TaskIconDef("sprout", "成长绿植", listOf("🌱", "🌿", "🪴", "🌵")),
        TaskIconDef("bed", "睡眠午休", listOf("🛏️", "🛏", "💤")),
        TaskIconDef("brain", "学习思考", listOf("🧠", "📚‍♂️"))
    )

    private val byId: Map<String, TaskIconDef> = entries.associateBy { it.id }
    private val byKey: Map<String, TaskIconDef> = entries.associateBy { it.key }
    private val byLegacyEmoji: Map<String, TaskIconDef> =
        entries.flatMap { def -> def.legacyEmojis.map { it to def } }.toMap()

    /** 全部合法预设 ID，顺序与图标网格（4 行 × 6 列）一致。 */
    val allIds: List<String> = entries.map { it.id }

    /** 是否合法的新版预设 ID（精确带 `"icon:"` 前缀，未知 key 不认）。 */
    fun isPresetIcon(raw: String?): Boolean = raw != null && raw in byId

    /** 按 key 取预设（不带前缀）；不存在返回 null。 */
    fun byKeyOrNull(key: String): TaskIconDef? = byKey[key]

    /** 按存储值取预设；只有合法 `"icon:<key>"` 命中。 */
    fun defOf(raw: String?): TaskIconDef? = raw?.let { byId[it] }

    /** 任意以 `"icon:"` 开头的脏值：用于兜底绝不泄露前缀给用户。 */
    fun looksLikePreset(raw: String?): Boolean = raw?.startsWith(PREFIX) == true

    /** 旧版 Emoji 对应的新版预设 ID；非旧版预设返回 null。 */
    fun presetIdForLegacyEmoji(emoji: String?): String? {
        val trimmed = emoji?.trim() ?: return null
        return byLegacyEmoji[trimmed]?.id
    }

    /** 纯文本 / 通知 / 无障碍文案前缀：预设图标不拼任何前缀，自定义 Emoji 原样返回。 */
    fun plainPrefix(icon: String?): String {
        val raw = icon?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        // 合法预设与任何疑似 `icon:` 脏值都不外露；仅自定义 Emoji 拼前缀
        if (isPresetIcon(raw) || looksLikePreset(raw)) return ""
        return raw
    }

    /** 通知标题 / 纯文本拼接：预设只显示任务名，自定义 Emoji 显示「Emoji 任务名」。 */
    fun formatTaskTitle(icon: String?, name: String): String {
        val prefix = plainPrefix(icon)
        return if (prefix.isEmpty()) name else "$prefix $name"
    }

    /** 无障碍描述：预设返回中文名称，自定义 Emoji 返回自身。 */
    fun accessibilityLabel(icon: String?): String {
        val raw = icon?.trim().orEmpty()
        defOf(raw)?.let { return it.label }
        if (looksLikePreset(raw)) return "任务图标"
        return raw.ifEmpty { "任务图标" }
    }

    /** 清洗任意输入：合法预设原样放行；旧版 Emoji 保持原样（不强制迁移）；其余走 Emoji 清洗。 */
    fun sanitizeForStorage(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (isPresetIcon(trimmed)) return trimmed
        // 未知 `icon:` 脏值统一回退默认图标，避免截断成 "i" 或流入界面
        if (looksLikePreset(trimmed)) return DEFAULT_ICON
        return EmojiText.sanitize(trimmed)
    }
}