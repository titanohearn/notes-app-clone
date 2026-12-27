package com.notes.xiaomiclone.ui.folders

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.notes.xiaomiclone.data.Folder
import com.notes.xiaomiclone.databinding.ItemFolderBinding

class FolderAdapter(
    private val noteCounts: Map<String, Int>,
    private val onClick: (Folder) -> Unit,
    private val onLongClick: (Folder) -> Unit,
) : ListAdapter<Folder, FolderAdapter.FolderHolder>(DIFF) {

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Folder>() {
            override fun areItemsTheSame(a: Folder, b: Folder) = a.id == b.id
            override fun areContentsTheSame(a: Folder, b: Folder) = a == b
        }
    }

    private var counts = noteCounts.toMutableMap()

    fun updateCounts(newCounts: Map<String, Int>) {
        counts = newCounts.toMutableMap()
        notifyDataSetChanged()
    }

    inner class FolderHolder(private val b: ItemFolderBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(folder: Folder) {
            b.tvFolderName.text = folder.name
            val count = counts[folder.id] ?: 0
            b.tvNoteCount.text = when (count) {
                0 -> "No notes"
                1 -> "1 note"
                else -> "$count notes"
            }
            b.root.setOnClickListener { onClick(folder) }
            b.root.setOnLongClickListener { onLongClick(folder); true }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        FolderHolder(ItemFolderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: FolderHolder, position: Int) =
        holder.bind(getItem(position))
}
