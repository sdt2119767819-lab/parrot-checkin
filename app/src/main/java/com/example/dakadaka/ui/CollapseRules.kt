package com.example.dakadaka.ui

/** v0.9.3：设置页 5 大主分组的折叠纯逻辑（默认全折叠，独立开关可同时展开多个）。 */
object SettingsSectionRules {
    const val APPEARANCE = "appearance"
    const val REMINDERS = "reminders"
    const val KEEP_ALIVE = "keep_alive"
    const val TASKS = "tasks"
    const val DATA = "data"

    val ALL_SECTIONS: List<String> = listOf(APPEARANCE, REMINDERS, KEEP_ALIVE, TASKS, DATA)

    /** 默认全部折叠。 */
    val DEFAULT_EXPANDED: Set<String> = emptySet()

    fun isExpanded(expandedSections: Set<String>, sectionId: String): Boolean =
        sectionId in expandedSections

    /** 点击标题行：已展开则收起，未展开则展开；不影响其他分组。 */
    fun toggle(expandedSections: Set<String>, sectionId: String): Set<String> =
        if (sectionId in expandedSections) expandedSections - sectionId else expandedSections + sectionId
}

/** v0.9.3：首页临时待办折叠纯逻辑（默认展开）。 */
object TempTodoCollapseRules {
    const val DEFAULT_EXPANDED = true

    fun toggle(expanded: Boolean): Boolean = !expanded
}