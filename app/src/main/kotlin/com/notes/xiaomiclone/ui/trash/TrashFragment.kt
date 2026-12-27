package com.notes.xiaomiclone.ui.trash

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.os.Bundle
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.StaggeredGridLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.notes.xiaomiclone.MainActivity
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.Note
import com.notes.xiaomiclone.databinding.FragmentTrashBinding
import com.notes.xiaomiclone.databinding.ItemTrashNoteBinding
import com.notes.xiaomiclone.viewmodel.NotesViewModel

class TrashFragment : Fragment() {

    private var _binding: FragmentTrashBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: NotesViewModel

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTrashBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: android.view.View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = (requireActivity() as MainActivity).viewModel

        val adapter = TrashAdapter(
            onRestore = { note ->
                viewModel.restore(note.id)
                Snackbar.make(binding.root, R.string.note_restored, Snackbar.LENGTH_SHORT).show()
            },
            onDelete = { note ->
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.confirm_delete)
                    .setPositiveButton(R.string.yes_delete) { _, _ ->
                        viewModel.permanentDelete(note.id)
                        Snackbar.make(binding.root, R.string.note_deleted_permanent, Snackbar.LENGTH_SHORT).show()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
            }
        )
        binding.recyclerTrash.layoutManager = StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL)
        binding.recyclerTrash.adapter = adapter

        // "Empty bin" menu item
        binding.toolbar.inflateMenu(R.menu.trash_menu)
        binding.toolbar.setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.action_empty_bin) {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.empty_bin)
                    .setMessage(R.string.confirm_empty_bin)
                    .setPositiveButton(R.string.yes_delete) { _, _ ->
                        viewModel.emptyTrash()
                        Snackbar.make(binding.root, R.string.bin_emptied, Snackbar.LENGTH_SHORT).show()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                true
            } else false
        }

        viewModel.trash.observe(viewLifecycleOwner) { notes ->
            adapter.submitList(notes)
            binding.emptyState.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
            binding.recyclerTrash.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}

class TrashAdapter(
    private val onRestore: (Note) -> Unit,
    private val onDelete: (Note) -> Unit,
) : ListAdapter<Note, TrashAdapter.TrashHolder>(DIFF) {

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Note>() {
            override fun areItemsTheSame(a: Note, b: Note) = a.id == b.id
            override fun areContentsTheSame(a: Note, b: Note) = a == b
        }
    }

    inner class TrashHolder(private val b: ItemTrashNoteBinding) : RecyclerView.ViewHolder(b.root) {
        fun bind(note: Note) {
            if (note.title.isNotBlank()) { b.tvTitle.visibility = View.VISIBLE; b.tvTitle.text = note.title }
            else b.tvTitle.visibility = View.GONE
            if (note.content.isNotBlank()) { b.tvBody.visibility = View.VISIBLE; b.tvBody.text = note.content }
            else b.tvBody.visibility = View.GONE
            b.btnRestore.setOnClickListener { onRestore(note) }
            b.btnDeletePerm.setOnClickListener { onDelete(note) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        TrashHolder(ItemTrashNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: TrashHolder, position: Int) = holder.bind(getItem(position))
}
