package com.notes.xiaomiclone.ui.folders

import android.os.Bundle
import android.view.*
import android.widget.EditText
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.notes.xiaomiclone.MainActivity
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.Folder
import com.notes.xiaomiclone.databinding.FragmentFoldersBinding
import com.notes.xiaomiclone.viewmodel.NotesViewModel

class FoldersFragment : Fragment() {

    private var _binding: FragmentFoldersBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: NotesViewModel
    private lateinit var adapter: FolderAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentFoldersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = (requireActivity() as MainActivity).viewModel

        setupRecyclerView()
        setupFab()
        observeData()
    }

    private fun setupRecyclerView() {
        adapter = FolderAdapter(
            noteCounts = emptyMap(),
            onClick = { folder -> openFolder(folder) },
            onLongClick = { folder -> confirmDeleteFolder(folder) }
        )
        binding.recyclerFolders.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerFolders.adapter = adapter
    }

    private fun setupFab() {
        binding.fabNewFolder.setOnClickListener { showNewFolderDialog() }
    }

    private fun observeData() {
        viewModel.folders.observe(viewLifecycleOwner) { folders ->
            adapter.submitList(folders)
            binding.emptyState.visibility = if (folders.isEmpty()) View.VISIBLE else View.GONE
            binding.recyclerFolders.visibility = if (folders.isEmpty()) View.GONE else View.VISIBLE
        }
        viewModel.allNotes.observe(viewLifecycleOwner) { notes ->
            val counts = notes.groupBy { it.folderId }.mapValues { it.value.size }
                .filterKeys { it != null }.mapKeys { it.key!! }
            adapter.updateCounts(counts)
        }
    }

    private fun openFolder(folder: Folder) {
        findNavController().navigate(
            R.id.action_folders_to_home,
            bundleOf("folderId" to folder.id, "folderName" to folder.name)
        )
    }

    private fun confirmDeleteFolder(folder: Folder) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.delete_folder)
            .setMessage(getString(R.string.delete_folder_confirm, folder.name))
            .setPositiveButton(R.string.yes_delete) { _, _ ->
                viewModel.deleteFolder(folder.id)
                Snackbar.make(binding.root, R.string.folder_deleted, Snackbar.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showNewFolderDialog() {
        val input = EditText(requireContext()).apply {
            hint = getString(R.string.folder_name_hint)
            setPadding(48, 32, 48, 8)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.new_folder)
            .setView(input)
            .setPositiveButton(R.string.create) { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotBlank()) {
                    viewModel.createFolder(name)
                    Snackbar.make(binding.root, R.string.folder_created, Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
