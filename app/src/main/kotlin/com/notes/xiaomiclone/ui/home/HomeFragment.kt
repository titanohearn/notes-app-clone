package com.notes.xiaomiclone.ui.home

import android.os.Bundle
import android.view.*
import androidx.appcompat.widget.SearchView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.notes.xiaomiclone.MainActivity
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.Note
import com.notes.xiaomiclone.databinding.FragmentHomeBinding
import com.notes.xiaomiclone.viewmodel.NotesViewModel

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: NotesViewModel
    private lateinit var adapter: NoteAdapter
    private var allNotes: List<Note> = emptyList()
    private var searchQuery = ""
    private var filterFolderId: String? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = (requireActivity() as MainActivity).viewModel

        filterFolderId = arguments?.getString("folderId")?.ifBlank { null }
        val folderName = arguments?.getString("folderName")?.ifBlank { null }

        setupRecyclerView()
        setupToolbar(folderName)
        setupFab()
        observeNotes()
    }

    private fun setupRecyclerView() {
        adapter = NoteAdapter(
            onClick = { note -> openEditor(note.id) },
            onMenuClick = { note, anchor -> showNoteMenu(note, anchor) }
        )
        binding.recyclerNotes.itemAnimator = null
        setLayout(viewModel.layoutPref)
        setupDrag()
    }

    private fun setLayout(layout: String) {
        binding.recyclerNotes.layoutManager = if (layout == "grid") {
            StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)
        } else {
            LinearLayoutManager(requireContext())
        }
        if (binding.recyclerNotes.adapter == null) {
            binding.recyclerNotes.adapter = adapter
        }
    }

    private fun setupDrag() {
        var movedNoteId: String? = null
        val callback = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or
                    ItemTouchHelper.START or ItemTouchHelper.END, 0
        ) {
            override fun isLongPressDragEnabled() = false

            override fun onMove(
                rv: RecyclerView,
                from: RecyclerView.ViewHolder,
                to: RecyclerView.ViewHolder
            ): Boolean {
                val fromPos = from.adapterPosition
                val toPos = to.adapterPosition
                if (movedNoteId == null) movedNoteId = adapter.getCurrentList().getOrNull(fromPos)?.id
                adapter.onItemMove(fromPos, toPos)
                (rv.layoutManager as? StaggeredGridLayoutManager)?.invalidateSpanAssignments()
                return true
            }

            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}

            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                val moved = movedNoteId ?: return
                movedNoteId = null
                viewModel.commitReorder(adapter.getCurrentList().map { it.id }, moved)
            }
        }
        val helper = ItemTouchHelper(callback)
        helper.attachToRecyclerView(binding.recyclerNotes)
        adapter.touchHelper = helper
    }

    override fun onResume() {
        super.onResume()
        viewModel.syncAllNotes()
    }

    private fun setupToolbar(folderName: String? = null) {
        if (folderName != null) {
            binding.toolbar.title = folderName
            binding.toolbar.setNavigationIcon(R.drawable.ic_arrow_left)
            binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_search -> true
                R.id.action_toggle_layout -> {
                    val next = if (viewModel.layoutPref == "grid") "list" else "grid"
                    viewModel.layoutPref = next
                    item.setIcon(if (next == "grid") R.drawable.ic_grid else R.drawable.ic_list_view)
                    setLayout(next)
                    true
                }
                R.id.action_settings -> {
                    findNavController().navigate(R.id.settingsFragment)
                    true
                }
                else -> false
            }
        }

        val searchItem = binding.toolbar.menu.findItem(R.id.action_search)
        val searchView = searchItem?.actionView as? SearchView
        searchView?.apply {
            queryHint = getString(R.string.search_notes)
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(q: String?) = false
                override fun onQueryTextChange(q: String?): Boolean {
                    searchQuery = q.orEmpty()
                    filterAndDisplay()
                    return true
                }
            })
        }

        // Update layout toggle icon to match current state
        binding.toolbar.menu.findItem(R.id.action_toggle_layout)?.setIcon(
            if (viewModel.layoutPref == "grid") R.drawable.ic_grid else R.drawable.ic_list_view
        )
    }

    private fun setupFab() {
        binding.fabNewNote.setOnClickListener { openEditor(null) }
    }

    private fun observeNotes() {
        val liveData = if (filterFolderId != null) viewModel.folderNotes else viewModel.allNotes
        liveData.observe(viewLifecycleOwner) { notes ->
            allNotes = viewModel.sortNotes(notes)
            filterAndDisplay()
        }
        if (filterFolderId != null) viewModel.setCurrentFolder(filterFolderId)
    }

    private fun filterAndDisplay() {
        val filtered = if (searchQuery.isBlank()) allNotes
        else allNotes.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                    it.content.contains(searchQuery, ignoreCase = true)
        }
        adapter.updateList(filtered)
        binding.emptyState.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
        binding.recyclerNotes.visibility = if (filtered.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun openEditor(noteId: String?) {
        findNavController().navigate(R.id.editorFragment, bundleOf("noteId" to (noteId ?: "NEW")))
    }

    private fun showNoteMenu(note: Note, anchor: View) {
        val options = mutableListOf(if (note.isPinned) "Unpin" else "Pin", "Move to folder", "Delete")
        MaterialAlertDialogBuilder(requireContext())
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> viewModel.togglePin(note)
                    1 -> showFolderPicker(note)
                    2 -> {
                        viewModel.softDelete(note.id)
                        showSnackbar("Note moved to Recycle Bin")
                    }
                }
            }
            .show()
    }

    private fun showFolderPicker(note: Note) {
        val folders = viewModel.folders.value ?: emptyList()
        if (folders.isEmpty()) { showSnackbar("No folders. Create one in Folders tab."); return }
        val names = folders.map { it.name }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Move to folder")
            .setItems(names) { _, which ->
                viewModel.moveToFolder(note.id, folders[which].id)
                showSnackbar("Note moved")
            }
            .show()
    }

    private fun showSnackbar(msg: String) {
        com.google.android.material.snackbar.Snackbar
            .make(binding.root, msg, com.google.android.material.snackbar.Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
