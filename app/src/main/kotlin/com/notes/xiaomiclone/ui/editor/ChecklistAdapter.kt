package com.notes.xiaomiclone.ui.editor

import android.graphics.Paint
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.data.ChecklistItem
import com.notes.xiaomiclone.databinding.ItemChecklistEditBinding

class ChecklistAdapter(
    private val onChanged: () -> Unit,
    private val onEnterPressed: (Int) -> Unit,
    private val onDeleteItem: (Int) -> Unit,
) : RecyclerView.Adapter<ChecklistAdapter.ItemHolder>() {

    val items = mutableListOf<ChecklistItem>()

    fun setItems(list: List<ChecklistItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    fun addItem(item: ChecklistItem, position: Int = items.size) {
        items.add(position, item)
        notifyItemInserted(position)
    }

    inner class ItemHolder(private val b: ItemChecklistEditBinding) :
        RecyclerView.ViewHolder(b.root) {

        private var watcher: TextWatcher? = null

        fun bind(item: ChecklistItem, position: Int) {
            // Checkbox state
            updateCheckState(item.isChecked)
            b.btnCheck.setOnClickListener {
                items[position] = items[position].copy(isChecked = !items[position].isChecked)
                updateCheckState(items[position].isChecked)
                onChanged()
            }

            // Text
            watcher?.let { b.etItem.removeTextChangedListener(it) }
            b.etItem.setText(item.text)
            watcher = object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    if (adapterPosition != RecyclerView.NO_ID.toInt()) {
                        items[adapterPosition] = items[adapterPosition].copy(text = s.toString())
                        onChanged()
                    }
                }
            }
            b.etItem.addTextChangedListener(watcher)

            // Enter key → new item below
            b.etItem.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_NEXT) {
                    onEnterPressed(adapterPosition)
                    true
                } else false
            }

            // Delete item
            b.btnDeleteItem.setOnClickListener {
                onDeleteItem(adapterPosition)
            }

            // Strike-through if checked
            b.etItem.paintFlags = if (item.isChecked)
                b.etItem.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            else
                b.etItem.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }

        private fun updateCheckState(checked: Boolean) {
            if (checked) {
                b.btnCheck.setBackgroundResource(R.drawable.bg_check_circle_checked)
                b.btnCheck.setImageResource(android.R.drawable.checkbox_on_background)
                b.btnCheck.imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
            } else {
                b.btnCheck.setBackgroundResource(R.drawable.bg_check_circle)
                b.btnCheck.setImageDrawable(null)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ItemHolder(ItemChecklistEditBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ItemHolder, position: Int) =
        holder.bind(items[position], position)

    override fun getItemCount() = items.size
}
