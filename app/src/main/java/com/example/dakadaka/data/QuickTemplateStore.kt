package com.example.dakadaka.data

import android.content.Context
import androidx.core.content.edit
import java.util.UUID

/**
 * 自定义快捷方式的本地持久化：SharedPreferences 里存一份 JSON 数组。
 * 内存对象只在打开新建面板时读取一次，改动后立即整体写回，逻辑简单不易脏。
 */
class QuickTemplateStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): List<QuickTemplate> =
        QuickTemplateCodec.decode(preferences.getString(KEY_TEMPLATES, null))

    fun saveAll(list: List<QuickTemplate>) {
        preferences.edit { putString(KEY_TEMPLATES, QuickTemplateCodec.encode(list)) }
    }

    /** 新增一条快捷方式，返回保存后的完整列表；超出上限时原样返回。 */
    fun add(name: String, emoji: String, colorIndex: Int): List<QuickTemplate> {
        val current = load()
        if (current.size >= QuickTemplateCodec.MAX_TEMPLATES) return current
        val template = QuickTemplateCodec.sanitize(
            QuickTemplate(
                id = UUID.randomUUID().toString(),
                name = name,
                emoji = emoji,
                colorIndex = colorIndex
            )
        ) ?: return current
        val next = QuickTemplateCodec.sanitizeAll(current + template)
        saveAll(next)
        return next
    }

    fun update(template: QuickTemplate): List<QuickTemplate> {
        val clean = QuickTemplateCodec.sanitize(template) ?: return load()
        val next = load().map { if (it.id == clean.id) clean else it }
        saveAll(next)
        return next
    }

    fun delete(id: String): List<QuickTemplate> {
        val next = load().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    companion object {
        const val PREFS_NAME = "daka_quick_templates"
        const val KEY_TEMPLATES = "templates"

        /** 备份恢复时整体替换（同时被「清空全部快捷方式」复用）。 */
        fun replaceAll(context: Context, templates: List<QuickTemplate>) {
            QuickTemplateStore(context).saveAll(templates)
        }
    }
}