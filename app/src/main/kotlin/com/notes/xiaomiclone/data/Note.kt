package com.notes.xiaomiclone.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val type: String = TYPE_TEXT,       // "text" or "checklist"
    val title: String = "",
    val content: String = "",           // text body OR JSON checklist items
    val color: String = COLOR_DEFAULT,
    val folderId: String? = null,
    val isPinned: Boolean = false,
    val isDeleted: Boolean = false,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_TEXT = "text"
        const val TYPE_CHECKLIST = "checklist"

        const val COLOR_DEFAULT = "default"
        const val COLOR_YELLOW  = "yellow"
        const val COLOR_GREEN   = "green"
        const val COLOR_BLUE    = "blue"
        const val COLOR_PINK    = "pink"
        const val COLOR_PURPLE  = "purple"
        const val COLOR_ORANGE  = "orange"

        val ALL_COLORS = listOf(
            COLOR_DEFAULT, COLOR_YELLOW, COLOR_GREEN,
            COLOR_BLUE, COLOR_PINK, COLOR_PURPLE, COLOR_ORANGE
        )
    }

    fun isBlank() = title.isBlank() && content.isBlank()
}
