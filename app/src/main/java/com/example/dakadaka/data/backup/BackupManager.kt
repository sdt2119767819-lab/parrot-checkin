package com.example.dakadaka.data.backup

import android.content.Context
import android.net.Uri
import com.example.dakadaka.data.CheckInRepository
import com.example.dakadaka.data.QuickTemplateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class BackupSummary(
    val taskCount: Int,
    val checkInCount: Int,
    val countdownCount: Int = 0,
    val focusSessionCount: Int = 0,
    val quickTemplateCount: Int = 0,
    val tempTodoCount: Int = 0,
    val schedulePlanCount: Int = 0,
    val trashedTaskCount: Int = 0
)

/** 负责备份文件的读、写，以及覆盖恢复前的自动回滚快照。 */
class BackupManager(
    private val context: Context,
    private val repository: CheckInRepository
) {
    private val appVersion: String by lazy {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0.0"
    }

    suspend fun exportTo(uri: Uri): BackupSummary = withContext(Dispatchers.IO) {
        val tasks = repository.snapshotTasks()
        val trashedTasks = repository.snapshotTrashedTasks()
        val countdowns = repository.snapshotCountdowns()
        val focusSessions = repository.snapshotFocusSessions()
        val tempTodos = repository.snapshotTempTodos()
        val schedulePlans = repository.snapshotSchedulePlans()
        val quickTemplates = QuickTemplateStore(context).load()
        val json = BackupCodec.encode(
            tasks = tasks,
            countdowns = countdowns,
            focusSessions = focusSessions,
            appVersion = appVersion,
            quickTemplates = quickTemplates,
            tempTodos = tempTodos,
            schedulePlans = schedulePlans,
            trashedTasks = trashedTasks
        )
        val stream = context.contentResolver.openOutputStream(uri, "wt")
            ?: throw IOException("无法写入所选文件")
        stream.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
            out.flush()
        }
        BackupSummary(
            taskCount = tasks.size,
            checkInCount = tasks.sumOf { it.checkIns.size } + trashedTasks.sumOf { it.checkIns.size },
            countdownCount = countdowns.size,
            focusSessionCount = focusSessions.size,
            quickTemplateCount = quickTemplates.size,
            tempTodoCount = tempTodos.size,
            schedulePlanCount = schedulePlans.size,
            trashedTaskCount = trashedTasks.size
        )
    }

    suspend fun readFrom(uri: Uri): BackupPayload = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).use { reader ->
                val builder = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    builder.append(buffer, 0, count)
                    if (builder.length > BackupCodec.MAX_BACKUP_CHARS) {
                        throw BackupFormatException("备份文件过大，无法识别")
                    }
                }
                builder.toString()
            }
        } ?: throw BackupFormatException("无法读取所选文件")
        BackupCodec.decode(text)
    }

    /** 用备份内容整体覆盖当前手机数据；覆盖前先把当前数据写入应用内部回滚文件。 */
    suspend fun restore(payload: BackupPayload): BackupSummary = withContext(Dispatchers.IO) {
        val currentTasks = repository.snapshotTasks()
        val currentTrashedTasks = repository.snapshotTrashedTasks()
        val currentCountdowns = repository.snapshotCountdowns()
        val currentFocusSessions = repository.snapshotFocusSessions()
        val currentTempTodos = repository.snapshotTempTodos()
        val currentSchedulePlans = repository.snapshotSchedulePlans()
        val currentQuickTemplates = QuickTemplateStore(context).load()
        val rollback = BackupCodec.encode(
            tasks = currentTasks,
            countdowns = currentCountdowns,
            focusSessions = currentFocusSessions,
            appVersion = appVersion,
            quickTemplates = currentQuickTemplates,
            tempTodos = currentTempTodos,
            schedulePlans = currentSchedulePlans,
            trashedTasks = currentTrashedTasks
        )
        File(context.filesDir, ROLLBACK_FILE).writeText(rollback, Charsets.UTF_8)
        repository.restoreAll(
            tasks = payload.tasks,
            countdowns = payload.countdowns,
            focusSessions = payload.focusSessions,
            tempTodos = payload.tempTodos,
            schedulePlans = payload.schedulePlans,
            trashedTasks = payload.trashedTasks
        )
        // 旧备份没有快捷方式字段（null）时保留手机上现有的，避免「恢复一次就清空」
        payload.quickTemplates?.let { QuickTemplateStore.replaceAll(context, it) }
        BackupSummary(
            taskCount = payload.tasks.size,
            checkInCount = payload.checkInCount,
            countdownCount = payload.countdownCount,
            focusSessionCount = payload.focusSessionCount,
            quickTemplateCount = payload.quickTemplateCount,
            tempTodoCount = payload.tempTodoCount,
            schedulePlanCount = payload.schedulePlanCount,
            trashedTaskCount = payload.trashedTaskCount
        )
    }

    fun hasRollback(): Boolean = File(context.filesDir, ROLLBACK_FILE).isFile

    /** 把手机数据恢复成最近一次「覆盖恢复」之前的状态。 */
    suspend fun restoreRollback(): BackupSummary = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, ROLLBACK_FILE)
        if (!file.isFile) throw BackupFormatException("没有可用的回滚快照")
        val payload = BackupCodec.decode(file.readText(Charsets.UTF_8))
        repository.restoreAll(
            tasks = payload.tasks,
            countdowns = payload.countdowns,
            focusSessions = payload.focusSessions,
            tempTodos = payload.tempTodos,
            schedulePlans = payload.schedulePlans,
            trashedTasks = payload.trashedTasks
        )
        payload.quickTemplates?.let { QuickTemplateStore.replaceAll(context, it) }
        file.delete()
        BackupSummary(
            taskCount = payload.tasks.size,
            checkInCount = payload.checkInCount,
            countdownCount = payload.countdownCount,
            focusSessionCount = payload.focusSessionCount,
            quickTemplateCount = payload.quickTemplateCount,
            tempTodoCount = payload.tempTodoCount,
            schedulePlanCount = payload.schedulePlanCount,
            trashedTaskCount = payload.trashedTaskCount
        )
    }

    companion object {
        const val ROLLBACK_FILE = "before_restore_backup.json"
    }
}