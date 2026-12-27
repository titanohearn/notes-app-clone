package com.notes.xiaomiclone.ui.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.notes.xiaomiclone.MainActivity
import com.notes.xiaomiclone.R
import com.notes.xiaomiclone.databinding.FragmentSettingsBinding
import com.notes.xiaomiclone.viewmodel.NotesViewModel

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: NotesViewModel

    private val folderPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data ?: return@registerForActivityResult
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            viewModel.fileSyncManager.setFolderUri(uri)
            updateSaveLocationValue()
            Snackbar.make(binding.root, getString(R.string.save_location_set), Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewModel = (requireActivity() as MainActivity).viewModel

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        updateValues()
        setupClickListeners()
    }

    private fun updateValues() {
        binding.tvThemeValue.text = when (viewModel.themePref) {
            "light"  -> getString(R.string.theme_light)
            "dark"   -> getString(R.string.theme_dark)
            else     -> getString(R.string.theme_system)
        }
        binding.tvLayoutValue.text = when (viewModel.layoutPref) {
            "grid" -> getString(R.string.note_view_grid)
            else   -> getString(R.string.note_view_list)
        }
        binding.tvSortValue.text = when (viewModel.sortPref) {
            "createdAt" -> getString(R.string.sort_created)
            "title"     -> getString(R.string.sort_title)
            else        -> getString(R.string.sort_modified)
        }
        updateSaveLocationValue()
    }

    private fun updateSaveLocationValue() {
        val name = viewModel.fileSyncManager.getFolderDisplayName()
        binding.tvSaveLocationValue.text = name ?: getString(R.string.save_location_none)
    }

    private fun setupClickListeners() {
        binding.rowTheme.setOnClickListener {
            val options = arrayOf(getString(R.string.theme_light), getString(R.string.theme_dark), getString(R.string.theme_system))
            val keys = arrayOf("light", "dark", "system")
            val current = keys.indexOf(viewModel.themePref).coerceAtLeast(0)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme)
                .setSingleChoiceItems(options, current) { dialog, which ->
                    viewModel.themePref = keys[which]
                    when (keys[which]) {
                        "light"  -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
                        "dark"   -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
                        else     -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
                    }
                    updateValues()
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowLayout.setOnClickListener {
            val options = arrayOf(getString(R.string.note_view_grid), getString(R.string.note_view_list))
            val keys = arrayOf("grid", "list")
            val current = keys.indexOf(viewModel.layoutPref).coerceAtLeast(0)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.note_view)
                .setSingleChoiceItems(options, current) { dialog, which ->
                    viewModel.layoutPref = keys[which]
                    updateValues()
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowSort.setOnClickListener {
            val options = arrayOf(getString(R.string.sort_modified), getString(R.string.sort_created), getString(R.string.sort_title))
            val keys = arrayOf("updatedAt", "createdAt", "title")
            val current = keys.indexOf(viewModel.sortPref).coerceAtLeast(0)
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sort_by)
                .setSingleChoiceItems(options, current) { dialog, which ->
                    viewModel.sortPref = keys[which]
                    viewModel.clearNoteOrder()
                    updateValues()
                    dialog.dismiss()
                }
                .show()
        }

        binding.rowSaveLocation.setOnClickListener {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            folderPickerLauncher.launch(intent)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
