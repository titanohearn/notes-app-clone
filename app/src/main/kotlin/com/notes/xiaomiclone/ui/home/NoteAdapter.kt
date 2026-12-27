package com.notes.xiaomiclone.ui.home

import android.content.Context
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.ChecklistItem
import com.notes.xiaomiclone.data.Note
import com.notes.xiaomiclone.databinding.ItemNoteBinding
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.min

class NoteAdapter(
    private val onClick: (Note) -> Unit,
    private val onMenuClick: (Note, View) -> Unit,
) : RecyclerView.Adapter<NoteAdapter.NoteViewHolder>() {

    var touchHelper: ItemTouchHelper? = null

    private val items = mutableListOf<Note>()
    private val gson = Gson()

    fun updateList(newList: List<Note>) {
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = items.size
            override fun getNewListSize() = newList.size
            override fun areItemsTheSame(o: Int, n: Int) = items[o].id == newList[n].id
            override fun areContentsTheSame(o: Int, n: Int) = items[o] == newList[n]
        })
        items.clear()
        items.addAll(newList)
        diff.dispatchUpdatesTo(this)
    }

    fun onItemMove(from: Int, to: Int) {
        val item = items.removeAt(from)
        items.add(to, item)
        notifyItemMoved(from, to)
    }

    fun getCurrentList(): List<Note> = items.toList()

    override fun getItemCount() = items.size

    companion object {
        private val NOTE_COLORS_LIGHT = mapOf(
            "default" to 0xFFFFFFFF.toInt(),
            "yellow"  to 0xFFFFF9C4.toInt(),
            "green"   to 0xFFE8F5E9.toInt(),
            "blue"    to 0xFFE3F2FD.toInt(),
            "pink"    to 0xFFFCE4EC.toInt(),
            "purple"  to 0xFFF3E5F5.toInt(),
            "orange"  to 0xFFFFF3E0.toInt(),
        )
        private val NOTE_COLORS_DARK = mapOf(
            "default" to 0xFF1C1C1E.toInt(),
            "yellow"  to 0xFF3A3000.toInt(),
            "green"   to 0xFF1A3320.toInt(),
            "blue"    to 0xFF0D2744.toInt(),
            "pink"    to 0xFF3D0017.toInt(),
            "purple"  to 0xFF2D0040.toInt(),
            "orange"  to 0xFF3D1D00.toInt(),
        )

        fun noteColor(context: Context, colorKey: String): Int {
            val isDark = (context.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
            return if (isDark) NOTE_COLORS_DARK[colorKey] ?: NOTE_COLORS_DARK["default"]!!
            else NOTE_COLORS_LIGHT[colorKey] ?: NOTE_COLORS_LIGHT["default"]!!
        }
    }

    inner class NoteViewHolder(private val b: ItemNoteBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(note: Note) {
            b.cardView.setCardBackgroundColor(noteColor(b.root.context, note.color))
            b.pinDot.visibility = if (note.isPinned) View.VISIBLE else View.GONE

            if (note.title.isNotBlank()) {
                b.tvTitle.visibility = View.VISIBLE
                b.tvTitle.text = note.title
            } else {
                b.tvTitle.visibility = View.GONE
            }

            if (note.type == Note.TYPE_CHECKLIST) {
                b.tvBody.visibility = View.GONE
                bindChecklist(note)
            } else {
                b.checklistPreview.visibility = View.GONE
                b.tvChecklistMore.visibility = View.GONE
                if (note.content.isNotBlank()) {
                    b.tvBody.visibility = View.VISIBLE
                    b.tvBody.text = note.content
                } else {
                    b.tvBody.visibility = View.GONE
                }
            }

            b.tvDate.text = formatDate(note.updatedAt)
            b.root.setOnClickListener { onClick(note) }
            b.root.setOnLongClickListener { touchHelper?.startDrag(this@NoteViewHolder); true }
            b.btnMenu.setOnClickListener { onMenuClick(note, it) }
        }

        private fun bindChecklist(note: Note) {
            val items: List<ChecklistItem> = try {
                val type = object : TypeToken<List<ChecklistItem>>() {}.type
                gson.fromJson(note.content, type) ?: emptyList()
            } catch (e: Exception) { emptyList() }

            b.checklistPreview.visibility = View.VISIBLE
            b.checklistPreview.removeAllViews()

            val showCount = min(items.size, 5)
            items.take(showCount).forEach { item ->
                val row = LinearLayout(b.root.context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, 2, 0, 2)
                }
                val dot = TextView(b.root.context).apply {
                    text = if (item.isChecked) "●" else "○"
                    textSize = 10f
                    setPadding(0, 0, 8, 0)
                    setTextColor(b.tvDate.currentTextColor)
                }
                val label = TextView(b.root.context).apply {
                    text = item.text
                    textSize = 13f
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setTextColor(b.tvBody.currentTextColor)
                    if (item.isChecked) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                row.addView(dot)
                row.addView(label)
                b.checklistPreview.addView(row)
            }

            if (items.size > showCount) {
                b.tvChecklistMore.visibility = View.VISIBLE
                b.tvChecklistMore.text = "+${items.size - showCount} more"
            } else {
                b.tvChecklistMore.visibility = View.GONE
            }
        }

        private fun formatDate(ts: Long): String {
            val now = System.currentTimeMillis()
            val diff = now - ts
            return when {
                diff < 60_000       -> "Just now"
                diff < 3_600_000   -> "${diff / 60_000}m ago"
                diff < 86_400_000  -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts))
                diff < 7 * 86_400_000 -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ts))
                else               -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(ts))
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder =
        NoteViewHolder(ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) =
        holder.bind(items[position])
}
