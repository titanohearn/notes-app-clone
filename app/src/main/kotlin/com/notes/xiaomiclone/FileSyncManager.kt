package com.notes.xiaomiclone

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.notes.xiaomiclone.data.ChecklistItem
import com.notes.xiaomiclone.data.Note
import java.text.SimpleDateFormat
import java.util.*

class FileSyncManager(private val context: Context) {

    companion object {
        private const val PREFS_NAME = "notes_prefs"
        private const val KEY_FOLDER_URI = "sync_folder_uri"
        private const val KEY_FILE_INDEX = "sync_file_index"
    }

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    fun getFolderUri(): Uri? {
        val s = prefs.getString(KEY_FOLDER_URI, null) ?: return null
        return Uri.parse(s)
    }

    fun setFolderUri(uri: Uri) {
        prefs.edit().putString(KEY_FOLDER_URI, uri.toString()).apply()
    }

    fun clearFolderUri() {
        prefs.edit().remove(KEY_FOLDER_URI).apply()
    }

    fun getFolderDisplayName(): String? {
        val uri = getFolderUri() ?: return null
        return try { DocumentFile.fromTreeUri(context, uri)?.name } catch (e: Exception) { null }
    }

    fun syncNote(note: Note) {
        val folderUri = getFolderUri() ?: return
        val folder = try { DocumentFile.fromTreeUri(context, folderUri) } catch (e: Exception) { null } ?: return
        if (!folder.canWrite()) return

        val newFilename = buildFilename(note)
        val oldFilename = getIndexed(note.id)

        if (oldFilename != null && oldFilename != newFilename) {
            try { folder.findFile(oldFilename)?.delete() } catch (e: Exception) { /* ignore */ }
        }

        val content = buildContent(note)
        val target = folder.findFile(newFilename) ?: folder.createFile("text/plain", newFilename)
        target?.uri?.let { uri ->
            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(content.toByteArray()) }
            } catch (e: Exception) { /* ignore write failure */ }
        }

        setIndexed(note.id, newFilename)
    }

    fun deleteNote(noteId: String) {
        val folderUri = getFolderUri() ?: return
        val folder = try { DocumentFile.fromTreeUri(context, folderUri) } catch (e: Exception) { null } ?: return
        val filename = getIndexed(noteId) ?: return
        try { folder.findFile(filename)?.delete() } catch (e: Exception) { /* ignore */ }
        removeIndexed(noteId)
    }

    private fun buildFilename(note: Note): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.getDefault())
        val date = sdf.format(Date(note.updatedAt))
        val safe = note.title.ifBlank { "Untitled" }
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .take(100)
        return "$safe $date.txt"
    }

    private fun buildContent(note: Note): String {
        return if (note.type == Note.TYPE_CHECKLIST) {
            val type = object : TypeToken<List<ChecklistItem>>() {}.type
            val items: List<ChecklistItem> = try { gson.fromJson(note.content, type) ?: emptyList() } catch (e: Exception) { emptyList() }
            (if (note.title.isNotBlank()) note.title + "\n\n" else "") +
                items.joinToString("\n") { "- [${if (it.isChecked) "X" else " "}] ${it.text}" }
        } else {
            (if (note.title.isNotBlank()) note.title + "\n\n" else "") + note.content
        }
    }

    private fun getIndex(): MutableMap<String, String> {
        val json = prefs.getString(KEY_FILE_INDEX, "{}") ?: "{}"
        return try {
            val type = object : TypeToken<MutableMap<String, String>>() {}.type
            gson.fromJson(json, type) ?: mutableMapOf()
        } catch (e: Exception) { mutableMapOf() }
    }

    private fun getIndexed(noteId: String) = getIndex()[noteId]

    private fun setIndexed(noteId: String, filename: String) {
        val idx = getIndex()
        idx[noteId] = filename
        prefs.edit().putString(KEY_FILE_INDEX, gson.toJson(idx)).apply()
    }

    private fun removeIndexed(noteId: String) {
        val idx = getIndex()
        idx.remove(noteId)
        prefs.edit().putString(KEY_FILE_INDEX, gson.toJson(idx)).apply()
    }
}
