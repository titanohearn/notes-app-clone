package com.notes.xiaomiclone.viewmodel

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.*
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.notes.xiaomiclone.FileSyncManager
import com.notes.xiaomiclone.data.*
import kotlinx.coroutines.launch

class NotesViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.getInstance(app)
    private val noteDao = db.noteDao()
    private val folderDao = db.folderDao()
    private val prefs: SharedPreferences =
        app.getSharedPreferences("notes_prefs", android.content.Context.MODE_PRIVATE)
    val fileSyncManager = FileSyncManager(app)
    private val gson = Gson()

    // ── LiveData ───────────────────────────────────────
    val allNotes: LiveData<List<Note>> = noteDao.getAllActive()
    val trash: LiveData<List<Note>> = noteDao.getTrash()
    val folders: LiveData<List<Folder>> = folderDao.getAll()

    private val _currentFolderId = MutableLiveData<String?>(null)
    val folderNotes: LiveData<List<Note>> = _currentFolderId.switchMap { id ->
        if (id != null) noteDao.getByFolder(id) else MutableLiveData(emptyList())
    }

    // ── Preferences ───────────────────────────────────
    var layoutPref: String
        get() = prefs.getString("layout", "grid") ?: "grid"
        set(v) { prefs.edit().putString("layout", v).apply() }

    var sortPref: String
        get() = prefs.getString("sort", "updatedAt") ?: "updatedAt"
        set(v) { prefs.edit().putString("sort", v).apply() }

    var themePref: String
        get() = prefs.getString("theme", "system") ?: "system"
        set(v) { prefs.edit().putString("theme", v).apply() }

    // Manual note order (empty = use sortPref)
    private var noteOrder: List<String>
        get() {
            val json = prefs.getString("note_order", null) ?: return emptyList()
            return try {
                val type = object : TypeToken<List<String>>() {}.type
                gson.fromJson(json, type) ?: emptyList()
            } catch (e: Exception) { emptyList() }
        }
        set(v) { prefs.edit().putString("note_order", gson.toJson(v)).apply() }

    // ── Note operations ────────────────────────────────
    fun saveNote(note: Note) = viewModelScope.launch {
        noteDao.insert(note)
        fileSyncManager.syncNote(note)
    }

    fun updateNote(note: Note) = viewModelScope.launch {
        noteDao.update(note)
        fileSyncManager.syncNote(note)
    }

    fun softDelete(id: String) = viewModelScope.launch {
        fileSyncManager.deleteNote(id)
        noteDao.softDelete(id)
    }

    fun restore(id: String) = viewModelScope.launch {
        noteDao.restore(id)
        val note = noteDao.getById(id) ?: return@launch
        fileSyncManager.syncNote(note)
    }

    fun permanentDelete(id: String) = viewModelScope.launch {
        fileSyncManager.deleteNote(id)
        noteDao.deleteById(id)
    }

    fun emptyTrash() = viewModelScope.launch {
        val trashNotes = noteDao.getTrashOnce()
        trashNotes.forEach { fileSyncManager.deleteNote(it.id) }
        noteDao.emptyTrash()
    }

    suspend fun getNoteById(id: String): Note? = noteDao.getById(id)

    fun moveToFolder(noteId: String, folderId: String?) = viewModelScope.launch {
        val note = noteDao.getById(noteId) ?: return@launch
        val updated = note.copy(folderId = folderId, updatedAt = System.currentTimeMillis())
        noteDao.update(updated)
        fileSyncManager.syncNote(updated)
    }

    fun syncAllNotes() = viewModelScope.launch {
        if (fileSyncManager.getFolderUri() == null) return@launch
        noteDao.getAllActiveOnce().forEach { fileSyncManager.syncNote(it) }
    }

    fun togglePin(note: Note) = viewModelScope.launch {
        noteDao.update(note.copy(isPinned = !note.isPinned, updatedAt = System.currentTimeMillis()))
    }

    fun commitReorder(orderedIds: List<String>, movedNoteId: String) {
        noteOrder = orderedIds
        viewModelScope.launch {
            val note = noteDao.getById(movedNoteId) ?: return@launch
            val updated = note.copy(updatedAt = System.currentTimeMillis())
            noteDao.update(updated)
            fileSyncManager.syncNote(updated)
        }
    }

    // ── Folder operations ──────────────────────────────
    fun createFolder(name: String) = viewModelScope.launch {
        folderDao.insert(Folder(name = name))
    }

    fun deleteFolder(folderId: String) = viewModelScope.launch {
        noteDao.removeFolderFromNotes(folderId)
        folderDao.deleteById(folderId)
    }

    fun setCurrentFolder(id: String?) {
        _currentFolderId.value = id
    }

    // ── Sort helper ────────────────────────────────────
    fun sortNotes(notes: List<Note>): List<Note> {
        val order = noteOrder
        if (order.isNotEmpty()) {
            val pinned = notes.filter { it.isPinned }
            val unpinned = notes.filter { !it.isPinned }
            val indexed = order.withIndex().associate { (i, id) -> id to i }
            val sortedUnpinned = unpinned.sortedBy { indexed[it.id] ?: Int.MAX_VALUE }
            return pinned + sortedUnpinned
        }
        val pinned = notes.filter { it.isPinned }
        val rest = notes.filter { !it.isPinned }
        val sorted = when (sortPref) {
            "createdAt" -> rest.sortedByDescending { it.createdAt }
            "title"     -> rest.sortedBy { it.title.lowercase() }
            else        -> rest.sortedByDescending { it.updatedAt }
        }
        return pinned + sorted
    }

    fun clearNoteOrder() {
        noteOrder = emptyList()
    }
}
