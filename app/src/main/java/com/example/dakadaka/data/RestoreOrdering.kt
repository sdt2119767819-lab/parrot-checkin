package com.example.dakadaka.data

/** 备份恢复时的排序规则：优先保留备份里的自定义 sortOrder，其次按日期与 id 稳定排序。 */
internal object RestoreOrdering {

    fun sortTasks(tasks: List<HabitTask>): List<HabitTask> =
        tasks.sortedWith(
            compareBy<HabitTask> { it.sortOrder }
                .thenBy { it.createdDate }
                .thenBy { it.id }
        )

    fun sortCountdowns(countdowns: List<CountdownEvent>): List<CountdownEvent> =
        countdowns.sortedWith(
            compareBy<CountdownEvent> { it.sortOrder }
                .thenBy { it.anchorDate }
                .thenBy { it.id }
        )

    /** 临时待办内部按 sortOrder 升序保存，界面按倒序展示（新待办在最上方）。 */
    fun sortTempTodos(tempTodos: List<TempTodo>): List<TempTodo> =
        tempTodos.sortedWith(
            compareBy<TempTodo> { it.sortOrder }
                .thenBy { it.createdDate }
                .thenBy { it.id }
        )
}