# AGENTS.md — Project File Structure

This document describes every source file in the project, grouped by the app feature it belongs to.
Use it to know exactly where to look (or what to change) when working on a specific part of the app.

---

## For AI Agents & Contributors — Read This First

### How to build

The system JDK (`java-21-openjdk-amd64`) is missing `jlink` and will fail at the `compileDebugJavaWithJavac` step. Always build using the JetBrains JDK that ships with the `.jdks` folder:

```bash
JAVA_HOME=/home/mike/.jdks/jbr-21.0.13.1 \
  /home/mike/.gradle/wrapper/dists/gradle-8.6-bin/afr5mpiioh2wthjmwnkmdsd5w/gradle-8.6/bin/gradle assembleDebug
```

The output APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

### Architecture in one sentence

One `Activity` → Navigation Component → `Fragment` screens → one shared `NotesViewModel` → Room DB + `FileSyncManager`. Every screen talks to the ViewModel; nothing talks to the DB directly.

### Adding a new screen

1. Create a `Fragment` class under `ui/<feature>/`.
2. Add its layout XML under `res/layout/`.
3. Register it in `res/navigation/nav_graph.xml`.
4. Add a nav action from whatever screen navigates to it.
5. If it needs data, add it to `NotesViewModel` — do not create a second ViewModel.

### Critical non-obvious decisions — do not change these without understanding why

| Decision | Why it must stay this way |
|----------|--------------------------|
| `NoteAdapter` is a plain `RecyclerView.Adapter`, **not** `ListAdapter` | `ListAdapter` doesn't expose `onItemMove()`, which is required for drag-to-reorder. Switching back to `ListAdapter` will silently break drag. |
| Note display order is stored in `SharedPreferences` (`note_order` key), not in the DB | Avoids a DB migration. `NotesViewModel.sortNotes()` reads this list first; if empty it falls back to the sort preference (modified / created / title). |
| Auto-save uses a **cancellable** `Job` (`autoSaveJob`) | The delete flow in `EditorFragment` cancels this job before calling `softDelete()`. If you remove the cancel, a 600 ms race will re-insert the note after deletion. |
| Drag is started via `setOnLongClickListener` → `touchHelper.startDrag()`, **not** `isLongPressDragEnabled = true` | `MaterialCardView`'s ripple consumes the long-press gesture before `ItemTouchHelper` can detect it. The manual start is reliable; the built-in one is not. |
| `FileSyncManager` keeps a `noteId → filename` index in SharedPreferences | When a note's title changes, the filename changes too. Without the index, the old file would be orphaned in the sync folder forever. |
| Checklist items are stored as a **JSON array** in `Note.content` | There is no separate checklist table. `ChecklistItem` is serialised/deserialised with Gson wherever the note is read or written. |

### Data flow for saving a note

```
User types in EditorFragment
  → scheduleAutoSave() debounces 600 ms
  → saveNote() → buildNote()
  → NotesViewModel.saveNote(note)
      → noteDao.insert(note)          ← persists to Room DB
      → fileSyncManager.syncNote(note) ← writes/renames .txt in sync folder (if set)
```

### Data flow for deleting a note

```
User taps Delete in EditorFragment
  → autoSaveJob?.cancel()             ← MUST happen first
  → NotesViewModel.softDelete(noteId)
      → fileSyncManager.deleteNote()  ← removes .txt from sync folder
      → noteDao.softDelete()          ← sets isDeleted=true in DB
  → navigateUp() back to home
```

### Note colours

Seven colour keys: `default yellow green blue pink purple orange`.
Light and dark hex values live in `NoteAdapter.companion` (`NOTE_COLORS_LIGHT` / `NOTE_COLORS_DARK`).
The editor background is updated via `EditorFragment.applyNoteColor()` using the same companion function.

---

## Core Infrastructure

These files wire the whole app together and are shared by all features.

| File | What it does |
|------|--------------|
| `app/src/main/kotlin/.../MainActivity.kt` | Single-activity host. Sets up the Navigation Component and bottom nav bar (Notes / Folders / Trash tabs). |
| `app/src/main/res/navigation/nav_graph.xml` | Defines the navigation graph — which screens exist and how they connect (Home → Editor, etc.). |
| `app/src/main/res/layout/activity_main.xml` | Root layout: `NavHostFragment` (the screen container) + bottom navigation bar. |
| `app/src/main/res/menu/bottom_nav_menu.xml` | The three bottom-nav tab icons: Notes, Folders, Trash. |
| `app/src/main/kotlin/.../data/Note.kt` | The `Note` data class — every field a note can have (id, type, title, content, color, folderId, isPinned, isDeleted, etc.). |
| `app/src/main/kotlin/.../data/Folder.kt` | The `Folder` data class (id, name). |
| `app/src/main/kotlin/.../data/ChecklistItem.kt` | A single checklist row (id, text, isChecked). Stored as a JSON array inside `Note.content`. |
| `app/src/main/kotlin/.../data/AppDatabase.kt` | Room database definition — ties `Note` and `Folder` entities together, version 1. |
| `app/src/main/kotlin/.../viewmodel/NotesViewModel.kt` | The single shared ViewModel. All UI fragments read from it and call its functions. Owns the Room DAOs and `FileSyncManager`. Handles saving, deleting, restoring, reordering, folder moves, pin toggling, and file sync. |
| `app/src/main/res/values/themes.xml` | Light theme (orange `#FF6900` accent, Material Design 3). |
| `app/src/main/res/values-night/themes.xml` | Dark theme override — same structure, dark background. |
| `app/src/main/res/values/colors.xml` | Named colour resources used across layouts and themes. |
| `app/src/main/res/values/strings.xml` | All user-visible text strings. |
| `app/src/main/res/values/dimens.xml` | Shared spacing/size values. |
| `app/src/main/AndroidManifest.xml` | Declares the app, its activity, permissions (SAF folder access), and adaptive icon. |

---

## Main Interface — Notes List

The home screen displays all notes in a masonry grid (or list). The user can search, change layout, long-press to drag, and open the per-note context menu.

| File | What it does |
|------|--------------|
| `ui/home/HomeFragment.kt` | Main screen controller. Observes the notes LiveData, filters by search query or folder, feeds the list to `NoteAdapter`, handles drag-to-reorder with `ItemTouchHelper`, and triggers syncing on resume. |
| `ui/home/NoteAdapter.kt` | RecyclerView adapter for the notes grid. Renders each note card, handles click/long-click (drag start), and contains the colour map (7 note colours, light + dark variants). Uses `DiffUtil` for efficient list updates. |
| `res/layout/fragment_home.xml` | Home screen layout: `Toolbar` (search + layout toggle + settings) + `RecyclerView` (masonry grid) + FAB (new note) + empty-state view. |
| `res/layout/item_note.xml` | A single note card: title, body preview (or checklist preview), date, pin dot, and ⋮ menu button. |
| `res/menu/home_menu.xml` | Toolbar overflow menu items: search, toggle grid/list, settings. |
| `res/drawable/ic_search.xml` | Search icon. |
| `res/drawable/ic_grid.xml` | Grid-view toggle icon. |
| `res/drawable/ic_list_view.xml` | List-view toggle icon. |
| `res/drawable/ic_plus.xml` | FAB "new note" icon. |
| `res/drawable/ic_more_vert.xml` | Three-dot menu icon on each note card. |
| `res/drawable/ic_pin.xml` | Pin icon (shown as a dot on pinned note cards). |
| `res/drawable/ic_drag_handle.xml` | Drag handle icon (used internally, long-press on card starts drag). |
| `res/drawable/bg_note_card.xml` | Note card background shape (rounded rect). |

### Note manipulation (from the home screen)

Long-pressing a note lets the user drag it to a new position. Tapping ⋮ opens a dialog with three actions:

- **Pin / Unpin** — calls `NotesViewModel.togglePin()`.
- **Move to folder** — shows a folder picker dialog (built inline in `HomeFragment.showFolderPicker()`), then calls `NotesViewModel.moveToFolder()`. Only shows existing folders; no "No folder" clutter.
- **Delete** — calls `NotesViewModel.softDelete()`, which moves the note to the Recycle Bin and removes its `.txt` file from the sync folder.

---

## Folders Interface

| File | What it does |
|------|--------------|
| `ui/folders/FoldersFragment.kt` | Lists all folders. Tapping a folder re-opens `HomeFragment` scoped to that folder (passes `folderId` + `folderName` as arguments). Long-pressing a folder offers rename/delete. |
| `ui/folders/FolderAdapter.kt` | RecyclerView adapter for the folder list. |
| `res/layout/fragment_folders.xml` | Folders screen layout: toolbar + folder list + FAB (new folder). |
| `res/layout/item_folder.xml` | A single folder row: icon + name + chevron. |
| `res/drawable/ic_folder.xml` | Folder icon. |
| `res/drawable/bg_folder_icon.xml` | Rounded-rect background behind the folder icon in the list. |
| `res/drawable/ic_chevron_right.xml` | Right-arrow on folder rows. |
| `data/FolderDao.kt` | Room DAO for folders: insert, delete, rename, observe all folders as LiveData. |

---

## Note Editor Interface

Opens when tapping any note or the FAB. Supports two modes: plain text and checklist. Auto-saves 600 ms after the last keystroke.

| File | What it does |
|------|--------------|
| `ui/editor/EditorFragment.kt` | The editor screen. Handles: loading an existing note or starting a new one; auto-save with a debounce job; switching between text and checklist modes; bullet/numbered list toggling (selection-aware); colour picker; pin toggle; folder assignment; soft-delete with auto-save cancellation. |
| `ui/editor/ChecklistAdapter.kt` | RecyclerView adapter for the checklist rows inside the editor. Each row has a checkbox, a text field, and a delete button. Supports drag-to-reorder rows. |
| `res/layout/fragment_editor.xml` | Editor layout: toolbar (back + pin + move-to-folder) + title field + body `EditText` (text mode) + `RecyclerView` (checklist mode) + bottom toolbar (type toggle, colour, bullet, numbered, delete). |
| `res/layout/item_checklist_edit.xml` | A single editable checklist row: circle checkbox + text input + delete button. |
| `res/layout/bottom_sheet_colors.xml` | Colour picker bottom sheet: 7 colour swatches. |
| `res/menu/editor_menu.xml` | Toolbar menu: pin, move to folder. |
| `res/drawable/ic_arrow_left.xml` | Back arrow in the editor toolbar. |
| `res/drawable/ic_tasks.xml` | "Switch to checklist" toggle button icon. |
| `res/drawable/ic_palette.xml` | Colour picker button icon. |
| `res/drawable/ic_bullet_list.xml` | Bullet list button icon. |
| `res/drawable/ic_numbered_list.xml` | Numbered list button icon. |
| `res/drawable/ic_trash.xml` | Delete button icon in the editor toolbar. |
| `res/drawable/bg_check_circle.xml` | Unchecked checkbox background (outlined circle). |
| `res/drawable/bg_check_circle_checked.xml` | Checked checkbox background (filled orange circle). |
| `res/drawable/bg_swatch_default.xml` | Background shape for the "default" colour swatch. |

### Text formatting in the editor

- **Bullet list** — tapping the bullet button adds `- ` to the start of each selected line (or all lines if nothing is selected). Tapping again removes the prefix. Pressing Enter on a bullet line auto-adds `- ` to the next line; pressing Enter on an empty bullet line exits the list.
- **Numbered list** — same logic but with `1. 2. 3.` prefixes. Pressing Enter auto-increments the number and renumbers all subsequent lines. Empty line exits the list.
- **Checklist mode** — switches the body from a plain `EditText` to a `RecyclerView` of `ChecklistItem` rows (rendered by `ChecklistAdapter`). The items are stored as a JSON array in `Note.content`.

---

## Trash / Recycle Bin Interface

| File | What it does |
|------|--------------|
| `ui/trash/TrashFragment.kt` | Lists soft-deleted notes. Provides "Restore" (puts note back, re-syncs the `.txt` file) and "Delete permanently" (removes from DB and sync folder). "Empty trash" button wipes everything. |
| `ui/trash/TrashAdapter.kt` | RecyclerView adapter for the trash list. Each row shows the note title + deleted date + restore/delete buttons. |
| `res/layout/fragment_trash.xml` | Trash screen layout: toolbar + "Empty trash" action + note list. |
| `res/layout/item_trash_note.xml` | A single trash row: title, date, restore icon, delete icon. |
| `res/menu/trash_menu.xml` | Toolbar menu for the trash screen (empty trash action). |
| `res/drawable/ic_restore.xml` | Restore icon on trash rows. |

---

## Settings Interface

| File | What it does |
|------|--------------|
| `ui/settings/SettingsFragment.kt` | Settings screen. Handles: sort order (modified / created / title), layout (grid / list), theme (follows system automatically), and sync folder picker (uses Android's Storage Access Framework folder picker). Displays the currently chosen folder name. |
| `res/layout/fragment_settings.xml` | Settings layout: rows for sort, layout, and save-location. Each row is a tappable `LinearLayout` with a label + current value. |
| `res/drawable/ic_settings.xml` | Settings gear icon (used in the home toolbar). |

---

## File Sync — Save Folder

When the user picks a folder in Settings, notes are automatically synced to it as plain `.txt` files. This is managed entirely by `FileSyncManager.kt`.

### How it works

```
FileSyncManager.kt
└── SharedPreferences ("notes_prefs")
    ├── sync_folder_uri   — the SAF URI of the chosen folder (persists across restarts)
    └── sync_file_index   — a JSON map of { noteId → filename } so the manager
                            knows which file belongs to which note
```

### File naming

Every note is saved as:

```
{title} {yyyy-MM-dd HH-mm}.txt
```

Example: `Shopping list 2026-12-30 14-35.txt`

- If the note has no title, `Untitled` is used.
- Characters illegal in filenames (`/ \ : * ? " < > |`) are replaced with `_`.
- The title is capped at 100 characters.

### File contents

**Text note:**
```
Shopping list

- Milk
- Eggs
- 1. First item    ← bullet/numbered lists stored as plain text
```

**Checklist note:**
```
Shopping list

- [ ] Milk
- [X] Eggs         ← [X] = checked, [ ] = unchecked
```

### When files update

| Event | What happens to the `.txt` file |
|-------|---------------------------------|
| Note created or edited | `syncNote()` is called → file is written (or overwritten) |
| Note title or content changes | Old file is deleted, new file with the updated name is created |
| Note moved to a folder | File is re-synced (content unchanged, same filename) |
| Note soft-deleted (sent to trash) | File is **deleted** from the sync folder immediately |
| Note restored from trash | File is re-created in the sync folder |
| Note permanently deleted | File is deleted (if not already gone) |
| App returns to home screen | All active notes are re-synced in the background (`syncAllNotes()`) |
| Sync folder changed in Settings | New folder is stored; old files are **not** moved automatically |

### File index

The `sync_file_index` map tracks `noteId → filename`. This allows the manager to find and delete the old file when a note's title changes (which changes the filename). Without the index, renaming a note would leave orphaned files in the folder.
