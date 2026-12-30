package com.notes.xiaomiclone.ui.editor

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.notes.xiaomiclone.MainActivity
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.ChecklistItem
import com.notes.xiaomiclone.data.Note
import com.notes.xiaomiclone.databinding.FragmentEditorBinding
import com.notes.xiaomiclone.ui.home.NoteAdapter
import com.notes.xiaomiclone.viewmodel.NotesViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class EditorFragment : Fragment() {

    private var _binding: FragmentEditorBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: NotesViewModel
    private lateinit var checklistAdapter: ChecklistAdapter
    private val gson = Gson()

    private var currentNote: Note? = null
    private var noteId: String = "NEW"
    private var currentType = Note.TYPE_TEXT
    private var currentColor = Note.COLOR_DEFAULT
    private var isPinned = false
    private var currentFolderId: String? = null
    private var autoSaveJob: Job? = null
    private lateinit var bodyWatcher: TextWatcher

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentEditorBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = (requireActivity() as MainActivity).viewModel

        noteId = arguments?.getString("noteId") ?: "NEW"
        if (noteId == "NEW") currentFolderId = arguments?.getString("folderId")?.ifBlank { null }
        setupToolbar()
        setupChecklist()
        setupToolbarActions()

        if (noteId != "NEW") {
            lifecycleScope.launch { loadNote() }
        } else {
            updateDateInfo()
        }
    }

    private suspend fun loadNote() {
        val note = viewModel.getNoteById(noteId) ?: return
        currentNote = note
        currentType = note.type
        currentColor = note.color
        isPinned = note.isPinned
        currentFolderId = note.folderId

        applyNoteColor()
        binding.etTitle.setText(note.title)
        updatePinIcon()
        updateDateInfo()

        if (note.type == Note.TYPE_CHECKLIST) {
            showChecklist()
            val items: List<ChecklistItem> = try {
                val type = object : TypeToken<List<ChecklistItem>>() {}.type
                gson.fromJson(note.content, type) ?: emptyList()
            } catch (e: Exception) { emptyList() }
            checklistAdapter.setItems(items)
        } else {
            showText()
            binding.etBody.setText(note.content)
        }
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener {
            saveNote()
            findNavController().navigateUp()
        }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_pin -> { togglePin(); true }
                R.id.action_move_folder -> { showFolderPicker(); true }
                else -> false
            }
        }
    }

    private fun setupChecklist() {
        checklistAdapter = ChecklistAdapter(
            onChanged = { scheduleAutoSave() },
            onEnterPressed = { pos ->
                val newItem = ChecklistItem()
                checklistAdapter.addItem(newItem, pos + 1)
                binding.recyclerChecklist.scrollToPosition(pos + 1)
                scheduleAutoSave()
            },
            onDeleteItem = { pos ->
                checklistAdapter.items.removeAt(pos)
                checklistAdapter.notifyItemRemoved(pos)
                scheduleAutoSave()
            }
        )
        binding.recyclerChecklist.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerChecklist.adapter = checklistAdapter
        binding.recyclerChecklist.itemAnimator = null

        binding.etTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { scheduleAutoSave() }
        })
        var prevBodyText = ""
        bodyWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                prevBodyText = s?.toString() ?: ""
            }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                handleSmartList(s, prevBodyText)
                scheduleAutoSave()
            }
        }
        binding.etBody.addTextChangedListener(bodyWatcher)
    }

    private fun setupToolbarActions() {
        binding.btnToggleType.setOnClickListener { toggleType() }
        binding.btnColor.setOnClickListener { showColorPicker() }
        binding.btnBullet.setOnClickListener { toggleBulletList() }
        binding.btnNumbered.setOnClickListener { toggleNumberedList() }
        binding.btnDelete.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete note?")
                .setMessage("This note will be moved to the Recycle Bin.")
                .setPositiveButton("Delete") { _, _ ->
                    autoSaveJob?.cancel()
                    if (noteId != "NEW") viewModel.softDelete(noteId)
                    findNavController().navigateUp()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        binding.btnAddItem.setOnClickListener {
            val newItem = ChecklistItem()
            checklistAdapter.addItem(newItem)
            scheduleAutoSave()
        }
    }

    private fun toggleType() {
        if (currentType == Note.TYPE_TEXT) {
            val lines = binding.etBody.text.toString().split("\n").filter { it.isNotBlank() }
            currentType = Note.TYPE_CHECKLIST
            showChecklist()
            checklistAdapter.setItems(if (lines.isEmpty()) listOf(ChecklistItem()) else lines.map { ChecklistItem(text = it) })
        } else {
            val text = checklistAdapter.items.map { it.text }.filter { it.isNotBlank() }.joinToString("\n")
            currentType = Note.TYPE_TEXT
            showText()
            binding.etBody.setText(text)
        }
        scheduleAutoSave()
    }

    private fun toggleBulletList() {
        if (currentType != Note.TYPE_TEXT) return
        val text = binding.etBody.text.toString()
        val ss = binding.etBody.selectionStart.coerceAtLeast(0)
        val se = binding.etBody.selectionEnd.coerceAtLeast(ss)
        val from = text.lastIndexOf('\n', ss - 1) + 1
        val to = if (se == text.length) se else text.indexOf('\n', se).let { if (it < 0) text.length else it }
        val scope = text.substring(from, to)
        val lines = scope.split("\n")
        val hasBullets = lines.any { it.startsWith("- ") }
        val newScope = if (hasBullets) {
            lines.joinToString("\n") { if (it.startsWith("- ")) it.drop(2) else it }
        } else {
            lines.joinToString("\n") { if (it.isNotBlank()) "- $it" else it }
        }
        val newText = text.substring(0, from) + newScope + text.substring(to)
        binding.etBody.removeTextChangedListener(bodyWatcher)
        binding.etBody.setText(newText)
        binding.etBody.setSelection(from + newScope.length)
        binding.etBody.addTextChangedListener(bodyWatcher)
        scheduleAutoSave()
    }

    private fun toggleNumberedList() {
        if (currentType != Note.TYPE_TEXT) return
        val text = binding.etBody.text.toString()
        val ss = binding.etBody.selectionStart.coerceAtLeast(0)
        val se = binding.etBody.selectionEnd.coerceAtLeast(ss)
        val from = text.lastIndexOf('\n', ss - 1) + 1
        val to = if (se == text.length) se else text.indexOf('\n', se).let { if (it < 0) text.length else it }
        val scope = text.substring(from, to)
        val lines = scope.split("\n")
        val numRe = Regex("^\\d+\\.\\s+")
        val hasNumbers = lines.any { numRe.containsMatchIn(it) }
        var n = 1
        val newScope = if (hasNumbers) {
            lines.joinToString("\n") { numRe.replace(it, "") }
        } else {
            lines.joinToString("\n") { if (it.isNotBlank()) "${n++}. $it" else it }
        }
        val newText = text.substring(0, from) + newScope + text.substring(to)
        binding.etBody.removeTextChangedListener(bodyWatcher)
        binding.etBody.setText(newText)
        binding.etBody.setSelection(from + newScope.length)
        binding.etBody.addTextChangedListener(bodyWatcher)
        scheduleAutoSave()
    }

    private fun handleSmartList(s: Editable?, prevText: String) {
        if (currentType != Note.TYPE_TEXT || s == null) return
        val newText = s.toString()
        val cursor = binding.etBody.selectionEnd
        if (newText.length != prevText.length + 1 || cursor < 1 || s[cursor - 1] != '\n') return

        val prevLineEnd = cursor - 1
        val prevLineStart = newText.lastIndexOf('\n', prevLineEnd - 1) + 1
        val prevLine = newText.substring(prevLineStart, prevLineEnd)

        val numRe = Regex("^(\\d+)\\.\\s+(.*)")
        val numMatch = numRe.matchEntire(prevLine)

        binding.etBody.removeTextChangedListener(bodyWatcher)
        when {
            prevLine == "- " -> {
                // empty bullet: break out of list
                binding.etBody.setText(newText.substring(0, prevLineStart) + newText.substring(cursor))
                binding.etBody.setSelection(prevLineStart)
            }
            prevLine.startsWith("- ") -> {
                // continue bullet
                s.insert(cursor, "- ")
                binding.etBody.setSelection(cursor + 2)
            }
            numMatch != null && numMatch.groupValues[2].isBlank() -> {
                // empty numbered item: break out, renumber rest
                val num = numMatch.groupValues[1].toInt()
                val fixed = newText.substring(0, prevLineStart) + renumberFrom(newText.substring(cursor), num)
                binding.etBody.setText(fixed)
                binding.etBody.setSelection(prevLineStart)
            }
            numMatch != null -> {
                // continue numbered list
                val num = numMatch.groupValues[1].toInt()
                val prefix = "${num + 1}. "
                val fixed = newText.substring(0, cursor) + prefix + renumberFrom(newText.substring(cursor), num + 2)
                binding.etBody.setText(fixed)
                binding.etBody.setSelection(cursor + prefix.length)
            }
        }
        binding.etBody.addTextChangedListener(bodyWatcher)
    }

    private fun renumberFrom(text: String, startNum: Int): String {
        val re = Regex("^\\d+\\.\\s+")
        var n = startNum
        return text.split("\n").joinToString("\n") { line ->
            if (re.containsMatchIn(line)) "${n++}. ${re.replace(line, "")}" else line
        }
    }

    private fun showText() {
        binding.etBody.visibility = View.VISIBLE
        binding.recyclerChecklist.visibility = View.GONE
        binding.btnAddItem.visibility = View.GONE
    }

    private fun showChecklist() {
        binding.etBody.visibility = View.GONE
        binding.recyclerChecklist.visibility = View.VISIBLE
        binding.btnAddItem.visibility = View.VISIBLE
    }

    private fun togglePin() {
        isPinned = !isPinned
        updatePinIcon()
        scheduleAutoSave()
    }

    private fun updatePinIcon() {
        binding.toolbar.menu.findItem(R.id.action_pin)?.setTitle(
            if (isPinned) R.string.unpin_note else R.string.pin_note
        )
    }

    private fun showColorPicker() {
        val sheet = BottomSheetDialog(requireContext(), R.style.Theme_Notes_BottomSheetDialog)
        val sheetView = layoutInflater.inflate(R.layout.bottom_sheet_colors, null)
        sheet.setContentView(sheetView)

        val colorMap = mapOf(
            R.id.swatch_default to Note.COLOR_DEFAULT,
            R.id.swatch_yellow  to Note.COLOR_YELLOW,
            R.id.swatch_green   to Note.COLOR_GREEN,
            R.id.swatch_blue    to Note.COLOR_BLUE,
            R.id.swatch_pink    to Note.COLOR_PINK,
            R.id.swatch_purple  to Note.COLOR_PURPLE,
            R.id.swatch_orange  to Note.COLOR_ORANGE,
        )
        colorMap.forEach { (viewId, colorKey) ->
            sheetView.findViewById<View>(viewId)?.setOnClickListener {
                currentColor = colorKey
                applyNoteColor()
                scheduleAutoSave()
                sheet.dismiss()
            }
        }
        sheet.show()
    }

    private fun applyNoteColor() {
        val color = NoteAdapter.noteColor(requireContext(), currentColor)
        binding.editorRoot.setBackgroundColor(color)
        binding.toolbar.setBackgroundColor(color)
        binding.editorToolbar.setBackgroundColor(color)
    }

    private fun showFolderPicker() {
        val folders = viewModel.folders.value ?: emptyList()
        if (folders.isEmpty()) {
            Snackbar.make(binding.root, "No folders. Create one in Folders tab.", Snackbar.LENGTH_SHORT).show()
            return
        }
        val names = folders.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.move_to_folder)
            .setItems(names) { _, which ->
                currentFolderId = folders[which].id
                scheduleAutoSave()
            }
            .show()
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = lifecycleScope.launch {
            delay(600)
            saveNote()
        }
    }

    private fun saveNote() {
        val note = buildNote()
        if (note.isBlank()) return
        viewModel.saveNote(note)
        currentNote = note
    }

    private fun buildNote(): Note {
        val content = if (currentType == Note.TYPE_CHECKLIST) {
            gson.toJson(checklistAdapter.items)
        } else {
            binding.etBody.text.toString()
        }
        val existing = currentNote
        return Note(
            id = if (noteId == "NEW") existing?.id ?: UUID.randomUUID().toString() else noteId,
            type = currentType,
            title = binding.etTitle.text.toString(),
            content = content,
            color = currentColor,
            folderId = currentFolderId,
            isPinned = isPinned,
            isDeleted = false,
            deletedAt = null,
            createdAt = existing?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        ).also { noteId = it.id }
    }

    private fun updateDateInfo() {
        val note = currentNote
        val fmt = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
        binding.tvDateInfo.text = if (note != null) {
            "Edited ${fmt.format(Date(note.updatedAt))} · Created ${fmt.format(Date(note.createdAt))}"
        } else {
            "Created ${fmt.format(Date())}"
        }
    }

    override fun onPause() {
        super.onPause()
        autoSaveJob?.cancel()
        saveNote()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
