package com.example.dakadaka.data

import org.json.JSONArray
import org.json.JSONObject

/** 用户自定义的任务快捷方式：一键把名称 / 图标 / 颜色填进新建任务表单。 */
data class QuickTemplate(
    val id: String,
    val name: String,
    val emoji: String,
    val colorIndex: Int
)

/** 快捷方式的 JSON 编解码与清洗（纯逻辑，方便单元测试与备份复用）。 */
object QuickTemplateCodec {

    const val MAX_NAME_LENGTH = 20
    const val MAX_TEMPLATES = 12
    /** 与主题配色数量保持一致：0..11 共 12 套。 */
    const val MAX_COLOR_INDEX = 11

    fun sanitize(template: QuickTemplate): QuickTemplate? {
        val id = template.id.trim()
        val name = template.name.trim().take(MAX_NAME_LENGTH)
        if (id.isEmpty() || name.isEmpty()) return null
        // v0.9.0：合法 `icon:<key>` 原样保留，避免被 Emoji 清洗截断；非法脏值回退默认线条图标
        val emoji = when {
            TaskIconCatalog.isPresetIcon(template.emoji) -> template.emoji.trim()
            TaskIconCatalog.looksLikePreset(template.emoji) -> TaskIconCatalog.DEFAULT_ICON
            else -> EmojiText.sanitize(template.emoji) ?: "✅"
        }
        val color = if (template.colorIndex in 0..MAX_COLOR_INDEX) {
            template.colorIndex
        } else {
            ((template.colorIndex % (MAX_COLOR_INDEX + 1)) + (MAX_COLOR_INDEX + 1)) % (MAX_COLOR_INDEX + 1)
        }
        return QuickTemplate(id = id, name = name, emoji = emoji, colorIndex = color)
    }

    /** 依次清洗、去重（按 id）并限制总数。 */
    fun sanitizeAll(list: List<QuickTemplate>): List<QuickTemplate> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<QuickTemplate>()
        list.forEach { template ->
            val clean = sanitize(template) ?: return@forEach
            if (!seen.add(clean.id)) return@forEach
            if (result.size >= MAX_TEMPLATES) return@forEach
            result += clean
        }
        return result
    }

    fun encode(list: List<QuickTemplate>): String {
        val array = JSONArray()
        sanitizeAll(list).forEach { template ->
            val obj = JSONObject()
            obj.put("id", template.id)
            obj.put("name", template.name)
            obj.put("emoji", template.emoji)
            obj.put("colorIndex", template.colorIndex)
            array.put(obj)
        }
        return array.toString()
    }

    /** 解析失败或内容为空时返回空列表，永不抛出。 */
    fun decode(raw: String?): List<QuickTemplate> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val result = mutableListOf<QuickTemplate>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty()) continue
            result += QuickTemplate(
                id = id,
                name = name,
                emoji = obj.optString("emoji"),
                colorIndex = obj.optInt("colorIndex", 0)
            )
        }
        return sanitizeAll(result)
    }

    /** 从备份的 JSONArray 解析（缺失字段按默认值处理）。 */
    fun decodeArray(array: JSONArray?): List<QuickTemplate> {
        if (array == null) return emptyList()
        val result = mutableListOf<QuickTemplate>()
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val id = obj.optString("id").trim()
            val name = obj.optString("name").trim()
            if (id.isEmpty() || name.isEmpty()) continue
            result += QuickTemplate(
                id = id,
                name = name,
                emoji = obj.optString("emoji"),
                colorIndex = obj.optInt("colorIndex", 0)
            )
        }
        return sanitizeAll(result)
    }
}