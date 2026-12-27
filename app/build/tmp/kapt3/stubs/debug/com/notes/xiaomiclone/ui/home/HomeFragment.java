package com.notes.xiaomiclone.ui.home;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000T\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0014\u0018\u00002\u00020\u0001B\u0005\u00a2\u0006\u0002\u0010\u0002J\b\u0010\u0012\u001a\u00020\u0013H\u0002J\b\u0010\u0014\u001a\u00020\u0013H\u0002J$\u0010\u0015\u001a\u00020\u00162\u0006\u0010\u0017\u001a\u00020\u00182\b\u0010\u0019\u001a\u0004\u0018\u00010\u001a2\b\u0010\u001b\u001a\u0004\u0018\u00010\u001cH\u0016J\b\u0010\u001d\u001a\u00020\u0013H\u0016J\b\u0010\u001e\u001a\u00020\u0013H\u0016J\u001a\u0010\u001f\u001a\u00020\u00132\u0006\u0010 \u001a\u00020\u00162\b\u0010\u001b\u001a\u0004\u0018\u00010\u001cH\u0016J\u0012\u0010!\u001a\u00020\u00132\b\u0010\"\u001a\u0004\u0018\u00010\u000eH\u0002J\u0010\u0010#\u001a\u00020\u00132\u0006\u0010$\u001a\u00020\u000eH\u0002J\b\u0010%\u001a\u00020\u0013H\u0002J\b\u0010&\u001a\u00020\u0013H\u0002J\b\u0010\'\u001a\u00020\u0013H\u0002J\u0014\u0010(\u001a\u00020\u00132\n\b\u0002\u0010)\u001a\u0004\u0018\u00010\u000eH\u0002J\u0010\u0010*\u001a\u00020\u00132\u0006\u0010+\u001a\u00020\tH\u0002J\u0018\u0010,\u001a\u00020\u00132\u0006\u0010+\u001a\u00020\t2\u0006\u0010-\u001a\u00020\u0016H\u0002J\u0010\u0010.\u001a\u00020\u00132\u0006\u0010/\u001a\u00020\u000eH\u0002R\u0010\u0010\u0003\u001a\u0004\u0018\u00010\u0004X\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0005\u001a\u00020\u0006X\u0082.\u00a2\u0006\u0002\n\u0000R\u0014\u0010\u0007\u001a\b\u0012\u0004\u0012\u00020\t0\bX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u0014\u0010\n\u001a\u00020\u00048BX\u0082\u0004\u00a2\u0006\u0006\u001a\u0004\b\u000b\u0010\fR\u0010\u0010\r\u001a\u0004\u0018\u00010\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000f\u001a\u00020\u000eX\u0082\u000e\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u0010\u001a\u00020\u0011X\u0082.\u00a2\u0006\u0002\n\u0000\u00a8\u00060"}, d2 = {"Lcom/notes/xiaomiclone/ui/home/HomeFragment;", "Landroidx/fragment/app/Fragment;", "()V", "_binding", "Lcom/notes/xiaomiclone/databinding/FragmentHomeBinding;", "adapter", "Lcom/notes/xiaomiclone/ui/home/NoteAdapter;", "allNotes", "", "Lcom/notes/xiaomiclone/data/Note;", "binding", "getBinding", "()Lcom/notes/xiaomiclone/databinding/FragmentHomeBinding;", "filterFolderId", "", "searchQuery", "viewModel", "Lcom/notes/xiaomiclone/viewmodel/NotesViewModel;", "filterAndDisplay", "", "observeNotes", "onCreateView", "Landroid/view/View;", "inflater", "Landroid/view/LayoutInflater;", "container", "Landroid/view/ViewGroup;", "savedInstanceState", "Landroid/os/Bundle;", "onDestroyView", "onResume", "onViewCreated", "view", "openEditor", "noteId", "setLayout", "layout", "setupDrag", "setupFab", "setupRecyclerView", "setupToolbar", "folderName", "showFolderPicker", "note", "showNoteMenu", "anchor", "showSnackbar", "msg", "app_debug"})
public final class HomeFragment extends androidx.fragment.app.Fragment {
    @org.jetbrains.annotations.Nullable()
    private com.notes.xiaomiclone.databinding.FragmentHomeBinding _binding;
    private com.notes.xiaomiclone.viewmodel.NotesViewModel viewModel;
    private com.notes.xiaomiclone.ui.home.NoteAdapter adapter;
    @org.jetbrains.annotations.NotNull()
    private java.util.List<com.notes.xiaomiclone.data.Note> allNotes;
    @org.jetbrains.annotations.NotNull()
    private java.lang.String searchQuery = "";
    @org.jetbrains.annotations.Nullable()
    private java.lang.String filterFolderId;
    
    public HomeFragment() {
        super();
    }
    
    private final com.notes.xiaomiclone.databinding.FragmentHomeBinding getBinding() {
        return null;
    }
    
    @java.lang.Override()
    @org.jetbrains.annotations.NotNull()
    public android.view.View onCreateView(@org.jetbrains.annotations.NotNull()
    android.view.LayoutInflater inflater, @org.jetbrains.annotations.Nullable()
    android.view.ViewGroup container, @org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
        return null;
    }
    
    @java.lang.Override()
    public void onViewCreated(@org.jetbrains.annotations.NotNull()
    android.view.View view, @org.jetbrains.annotations.Nullable()
    android.os.Bundle savedInstanceState) {
    }
    
    private final void setupRecyclerView() {
    }
    
    private final void setLayout(java.lang.String layout) {
    }
    
    private final void setupDrag() {
    }
    
    @java.lang.Override()
    public void onResume() {
    }
    
    private final void setupToolbar(java.lang.String folderName) {
    }
    
    private final void setupFab() {
    }
    
    private final void observeNotes() {
    }
    
    private final void filterAndDisplay() {
    }
    
    private final void openEditor(java.lang.String noteId) {
    }
    
    private final void showNoteMenu(com.notes.xiaomiclone.data.Note note, android.view.View anchor) {
    }
    
    private final void showFolderPicker(com.notes.xiaomiclone.data.Note note) {
    }
    
    private final void showSnackbar(java.lang.String msg) {
    }
    
    @java.lang.Override()
    public void onDestroyView() {
    }
}