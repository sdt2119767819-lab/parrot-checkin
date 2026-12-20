package com.example.dakadaka.data

/**
 * 图标（Emoji）输入的清洗规则：
 * - 允许用户用系统输入法输入任意 1 个 Emoji；
 * - 只取首个完整字素簇（含变体选择符、肤色修饰、键帽、ZWJ 组合），避免把「👨‍👩‍👧」拆成半个；
 * - 兜底限制最多 8 个 UTF-16 字符，防止极端输入撑坏数据库与界面。
 */
object EmojiText {

    const val MAX_LENGTH = 8

    /** 把用户输入清洗成可保存的图标；空白返回 null。 */
    fun sanitize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        // v0.9.0：合法的 `"icon:<key>"` 预设线条图标绝不能按字素截断成 "i"，必须原样放行
        if (TaskIconCatalog.isPresetIcon(trimmed)) return trimmed
        val first = firstGrapheme(trimmed) ?: return null
        if (first.isBlank()) return null
        return first.take(MAX_LENGTH)
    }

    /** 取字符串的第一个完整字素簇（Emoji 场景的简化实现，不依赖 ICU）。 */
    fun firstGrapheme(raw: String): String? {
        if (raw.isEmpty()) return null
        val firstCodePoint = raw.codePointAt(0)
        var end = Character.charCount(firstCodePoint)
        while (end < raw.length) {
            val codePoint = raw.codePointAt(end)
            val isExtender = codePoint == 0xFE0F || // 变体选择符-16（彩色）
                codePoint == 0xFE0E ||              // 变体选择符-15（文字）
                codePoint == 0x20E3 ||              // 键帽组合
                codePoint in 0x1F3FB..0x1F3FF ||    // 肤色修饰
                codePoint in 0x0300..0x036F         // 组合附加符号
            if (isExtender) {
                end += Character.charCount(codePoint)
                continue
            }
            if (codePoint == 0x200D && end + 1 < raw.length) {
                // 零宽连接符：把后一个字符一起并进来，例如 👨‍👩‍👧
                val next = raw.codePointAt(end + 1)
                end += Character.charCount(codePoint) + Character.charCount(next)
                continue
            }
            break
        }
        return raw.substring(0, end)
    }
}