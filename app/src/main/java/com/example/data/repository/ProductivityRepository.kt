package com.example.data.repository

import androidx.room.withTransaction
import com.example.core.calendar.CalendarSystem
import com.example.core.calendar.SolarHijriCalendar
import com.example.data.local.HamedNoteDatabase
import com.example.data.local.entity.*
import com.example.domain.model.RecurrenceFrequency
import com.example.domain.model.TaskStatus
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val checked: Boolean = false
)

data class SubtaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val done: Boolean = false
)

class ProductivityRepository(private val db: HamedNoteDatabase) {

    private val dao = db.productivityDao()

    val folders: Flow<List<NoteFolderEntity>> = dao.observeNoteFolders()
    val activeNotes: Flow<List<NoteEntity>> = dao.observeActiveNotes()
    val trashedNotes: Flow<List<NoteEntity>> = dao.observeTrashedNotes()
    val activeTasks: Flow<List<TaskEntity>> = dao.observeActiveTasks()
    val trashedTasks: Flow<List<TaskEntity>> = dao.observeTrashedTasks()
    val completionHistory: Flow<List<TaskCompletionHistoryEntity>> = dao.observeCompletionHistory()

    fun observeAttachments(ownerType: String, ownerId: String): Flow<List<AttachmentEntity>> =
        dao.observeAttachments(ownerType, ownerId)

    suspend fun ensureDefaultFolders() {
        val current = dao.getAllNoteFoldersOnce()
        if (current.isEmpty()) {
            dao.insertNoteFolder(NoteFolderEntity("folder_general", "یادداشت‌های عمومی", 0xFF0B4E61))
            dao.insertNoteFolder(NoteFolderEntity("folder_business", "امور مغازه و کار", 0xFF156B45))
            dao.insertNoteFolder(NoteFolderEntity("folder_personal", "زندگی شخصی", 0xFF8C4A1C))
        }
    }

    suspend fun createFolder(name: String, colorHex: Long = 0xFF0B4E61): String {
        val id = UUID.randomUUID().toString()
        dao.insertNoteFolder(NoteFolderEntity(id = id, name = name.trim(), colorHex = colorHex))
        return id
    }

    suspend fun saveNote(note: NoteEntity): String {
        val now = System.currentTimeMillis()
        val id = note.id.ifBlank { UUID.randomUUID().toString() }
        dao.insertNote(note.copy(id = id, updatedAt = now))
        return id
    }

    suspend fun duplicateNote(noteId: String): String? {
        val orig = dao.getNoteById(noteId) ?: return null
        val now = System.currentTimeMillis()
        val copyId = UUID.randomUUID().toString()
        dao.insertNote(
            orig.copy(
                id = copyId,
                title = "${orig.title} (کاپی)",
                isPinned = false,
                createdAt = now,
                updatedAt = now
            )
        )
        return copyId
    }

    suspend fun trashNote(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        dao.updateNote(note.copy(isTrashed = true, trashedAt = System.currentTimeMillis()))
    }

    suspend fun restoreNote(noteId: String) {
        val note = dao.getNoteById(noteId) ?: return
        dao.updateNote(note.copy(isTrashed = false, trashedAt = null))
    }

    suspend fun permanentlyDeleteNote(noteId: String) {
        dao.hardDeleteNote(noteId)
    }

    suspend fun convertChecklistItemToTask(
        noteId: String,
        checklistText: String,
        dueAt: Long? = null
    ): String {
        val taskId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.insertTask(
            TaskEntity(
                id = taskId,
                title = checklistText.trim(),
                category = "از یادداشت",
                dueAt = dueAt,
                linkedNoteId = noteId,
                createdAt = now,
                updatedAt = now
            )
        )
        return taskId
    }

    suspend fun saveTask(task: TaskEntity): String {
        val now = System.currentTimeMillis()
        val id = task.id.ifBlank { UUID.randomUUID().toString() }
        dao.insertTask(task.copy(id = id, updatedAt = now))
        return id
    }

    /**
     * Toggles task completion. If the task is recurring and marked completed, records completion
     * history AND advances to the next occurrence without duplicating tasks!
     */
    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean) {
        db.withTransaction {
            val task = dao.getTaskById(taskId) ?: return@withTransaction
            val now = System.currentTimeMillis()
            if (completed) {
                dao.insertCompletionHistory(
                    TaskCompletionHistoryEntity(
                        id = UUID.randomUUID().toString(),
                        taskId = task.id,
                        completedAt = now,
                        occurrenceDate = task.dueAt ?: now
                    )
                )
                val recurrence = runCatching { RecurrenceFrequency.valueOf(task.recurrenceRule) }
                    .getOrDefault(RecurrenceFrequency.NONE)
                if (recurrence != RecurrenceFrequency.NONE && task.dueAt != null) {
                    val nextDue = when (recurrence) {
                        RecurrenceFrequency.DAILY -> SolarHijriCalendar.addDays(task.dueAt, 1)
                        RecurrenceFrequency.WEEKLY -> SolarHijriCalendar.addDays(task.dueAt, 7)
                        RecurrenceFrequency.MONTHLY -> SolarHijriCalendar.addMonths(task.dueAt, 1, CalendarSystem.AFGHAN_SOLAR_HIJRI)
                        RecurrenceFrequency.YEARLY -> SolarHijriCalendar.addYears(task.dueAt, 1, CalendarSystem.AFGHAN_SOLAR_HIJRI)
                        else -> SolarHijriCalendar.addDays(task.dueAt, 1)
                    }
                    dao.updateTask(
                        task.copy(
                            status = TaskStatus.NOT_STARTED.name,
                            dueAt = nextDue,
                            completedAt = null,
                            updatedAt = now
                        )
                    )
                } else {
                    dao.updateTask(
                        task.copy(
                            status = TaskStatus.COMPLETED.name,
                            completedAt = now,
                            updatedAt = now
                        )
                    )
                }
            } else {
                dao.updateTask(
                    task.copy(
                        status = TaskStatus.NOT_STARTED.name,
                        completedAt = null,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun postponeTask(taskId: String, newDueAt: Long) {
        val task = dao.getTaskById(taskId) ?: return
        dao.updateTask(
            task.copy(
                dueAt = newDueAt,
                status = TaskStatus.POSTPONED.name,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun duplicateTask(taskId: String): String? {
        val task = dao.getTaskById(taskId) ?: return null
        val now = System.currentTimeMillis()
        val copyId = UUID.randomUUID().toString()
        dao.insertTask(
            task.copy(
                id = copyId,
                title = "${task.title} (کاپی)",
                status = TaskStatus.NOT_STARTED.name,
                completedAt = null,
                createdAt = now,
                updatedAt = now
            )
        )
        return copyId
    }

    suspend fun trashTask(taskId: String) {
        val task = dao.getTaskById(taskId) ?: return
        dao.updateTask(task.copy(isTrashed = true, trashedAt = System.currentTimeMillis()))
    }

    suspend fun restoreTask(taskId: String) {
        val task = dao.getTaskById(taskId) ?: return
        dao.updateTask(task.copy(isTrashed = false, trashedAt = null))
    }

    suspend fun permanentlyDeleteTask(taskId: String) {
        dao.hardDeleteTask(taskId)
    }

    suspend fun saveAttachment(attachment: AttachmentEntity) {
        dao.insertAttachment(attachment)
    }

    suspend fun deleteAttachment(attachment: AttachmentEntity) {
        dao.deleteAttachment(attachment)
    }

    companion object {
        fun parseChecklist(json: String): List<ChecklistItem> {
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    ChecklistItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        text = o.optString("text", ""),
                        checked = o.optBoolean("checked", false)
                    )
                }
            }.getOrDefault(emptyList())
        }

        fun serializeChecklist(items: List<ChecklistItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                })
            }
            return arr.toString()
        }

        fun parseSubtasks(json: String): List<SubtaskItem> {
            return runCatching {
                val arr = JSONArray(json)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    SubtaskItem(
                        id = o.optString("id", UUID.randomUUID().toString()),
                        title = o.optString("title", ""),
                        done = o.optBoolean("done", false)
                    )
                }
            }.getOrDefault(emptyList())
        }

        fun serializeSubtasks(items: List<SubtaskItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("done", item.done)
                })
            }
            return arr.toString()
        }
    }
}
