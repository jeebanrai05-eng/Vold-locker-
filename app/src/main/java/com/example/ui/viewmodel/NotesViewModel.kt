package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BlackVaultApplication
import com.example.data.repository.NotesRepository
import com.example.data.repository.VaultSessionManager
import com.example.domain.model.DecryptedNote
import com.example.domain.model.NoteAttachmentMeta
import com.example.domain.model.NoteCategory
import com.example.domain.model.NotesFilterTab
import com.example.domain.model.VaultStats
import com.example.domain.model.VaultType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class NotesUiState(
  val allNotes: List<DecryptedNote> = emptyList(),
  val filteredNotes: List<DecryptedNote> = emptyList(),
  val stats: VaultStats = VaultStats(),
  val searchQuery: String = "",
  val activeTab: NotesFilterTab = NotesFilterTab.ALL,
  val selectedFolder: String? = null,
  val selectedCategory: NoteCategory? = null,
  val selectedTag: String? = null,
  val corruptedRecordCount: Int = 0,
  val statusMessage: String? = null,
  val errorMessage: String? = null,
)

data class NoteEditorState(
  val noteId: String? = null,
  val title: String = "",
  val content: String = "",
  val category: NoteCategory = NoteCategory.GENERAL,
  val folder: String = "Default",
  val tags: List<String> = emptyList(),
  val attachments: List<NoteAttachmentMeta> = emptyList(),
  val isPinned: Boolean = false,
  val isFavorite: Boolean = false,
  val isArchived: Boolean = false,
  val isIndividuallyLocked: Boolean = false,
  val isInnerUnlocked: Boolean = true,
  val isLoading: Boolean = false,
  val isSaving: Boolean = false,
  val isAutoSaving: Boolean = false,
  val lastSavedTimestampMs: Long? = null,
  val errorMessage: String? = null,
  val savedSuccessfully: Boolean = false,
)

class NotesViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as BlackVaultApplication
  private val sessionManager: VaultSessionManager = app.sessionManager
  private val notesRepository: NotesRepository = app.notesRepository

  private val _searchQuery = MutableStateFlow("")
  private val _activeTab = MutableStateFlow(NotesFilterTab.ALL)
  private val _selectedFolder = MutableStateFlow<String?>(null)
  private val _selectedCategory = MutableStateFlow<NoteCategory?>(null)
  private val _selectedTag = MutableStateFlow<String?>(null)
  private val _transientMessage = MutableStateFlow<Pair<String?, String?>>(null to null)

  val availableFolders: StateFlow<List<String>> =
    combine(sessionManager.activeVaultType, sessionManager.preferences) { vaultType, prefs ->
        if (vaultType == VaultType.HIDDEN) prefs.hiddenCustomFolders else prefs.customFolders
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Default"))

  val uiState: StateFlow<NotesUiState> =
    combine(
        notesRepository.observeActiveVaultNotes(),
        _searchQuery,
        _activeTab,
        _selectedFolder,
        _selectedCategory,
        _selectedTag,
        availableFolders,
        _transientMessage,
      ) { values ->
        val batch = values[0] as NotesRepository.DecryptionBatchResult
        val query = values[1] as String
        val tab = values[2] as NotesFilterTab
        val folder = values[3] as String?
        val category = values[4] as NoteCategory?
        val tag = values[5] as String?
        @Suppress("UNCHECKED_CAST")
        val folders = values[6] as List<String>
        @Suppress("UNCHECKED_CAST")
        val msgPair = values[7] as Pair<String?, String?>

        val notes = batch.notes
        val activeNotes = notes.filter { !it.isTrashed && !it.isArchived }
        val derivedFolders = (folders + notes.map { it.folder }).distinct()
        val derivedTags = notes.flatMap { it.tags }.distinct().sorted()

        val filtered =
          filterInMemory(
            notes = notes,
            query = query,
            tab = tab,
            folder = folder,
            category = category,
            tag = tag,
          )

        val stats =
          VaultStats(
            activeCount = activeNotes.size,
            pinnedCount = activeNotes.count { it.isPinned },
            favoriteCount = activeNotes.count { it.isFavorite },
            archivedCount = notes.count { it.isArchived && !it.isTrashed },
            trashedCount = notes.count { it.isTrashed },
            lockedNotesCount = activeNotes.count { it.isIndividuallyLocked },
            folders = derivedFolders,
            tags = derivedTags,
          )

        NotesUiState(
          allNotes = notes,
          filteredNotes = filtered,
          stats = stats,
          searchQuery = query,
          activeTab = tab,
          selectedFolder = folder,
          selectedCategory = category,
          selectedTag = tag,
          corruptedRecordCount = batch.corruptedIds.size,
          statusMessage = msgPair.first,
          errorMessage = msgPair.second,
        )
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NotesUiState())

  private val _editorState = MutableStateFlow(NoteEditorState())
  val editorState: StateFlow<NoteEditorState> = _editorState.asStateFlow()

  private val _decryptedAttachmentPreviews = MutableStateFlow<Map<String, ByteArray>>(emptyMap())
  val decryptedAttachmentPreviews: StateFlow<Map<String, ByteArray>> =
    _decryptedAttachmentPreviews.asStateFlow()

  fun setSearchQuery(query: String) {
    sessionManager.recordUserActivity()
    _searchQuery.value = query
  }

  fun setFilterTab(tab: NotesFilterTab, folder: String? = null) {
    sessionManager.recordUserActivity()
    _activeTab.value = tab
    _selectedFolder.value = folder
    if (tab != NotesFilterTab.FOLDERS) {
      _selectedFolder.value = null
    }
  }

  fun setSelectedFolder(folder: String?) {
    sessionManager.recordUserActivity()
    _selectedFolder.value = folder
  }

  fun setSelectedCategory(category: NoteCategory?) {
    sessionManager.recordUserActivity()
    _selectedCategory.value = category
  }

  fun setSelectedTag(tag: String?) {
    sessionManager.recordUserActivity()
    _selectedTag.value = tag
  }

  fun clearMessages() {
    _transientMessage.value = null to null
  }

  fun addCustomFolder(folderName: String) {
    val clean = folderName.trim()
    if (clean.isEmpty()) return
    val isHidden = sessionManager.activeVaultType.value == VaultType.HIDDEN
    sessionManager.updatePreferences { prefs ->
      if (isHidden) {
        prefs.copy(hiddenCustomFolders = (prefs.hiddenCustomFolders + clean).distinct())
      } else {
        prefs.copy(customFolders = (prefs.customFolders + clean).distinct())
      }
    }
  }

  fun startNewNote() {
    clearAttachmentPreviewMemory()
    _editorState.value = NoteEditorState()
  }

  fun loadNoteForEdit(noteId: String) {
    clearAttachmentPreviewMemory()
    _editorState.update { it.copy(isLoading = true, errorMessage = null, savedSuccessfully = false) }
    viewModelScope.launch {
      val res = notesRepository.getNoteById(noteId)
      if (res.isSuccess) {
        val note = res.getOrThrow()
        _editorState.value =
          NoteEditorState(
            noteId = note.id,
            title = note.title,
            content = note.content,
            category = note.category,
            folder = note.folder,
            tags = note.tags,
            attachments = note.attachments,
            isPinned = note.isPinned,
            isFavorite = note.isFavorite,
            isArchived = note.isArchived,
            isIndividuallyLocked = note.isIndividuallyLocked,
            isInnerUnlocked = note.isInnerUnlocked,
            isLoading = false,
          )
      } else {
        _editorState.update {
          it.copy(
            isLoading = false,
            errorMessage = res.exceptionOrNull()?.message ?: "Failed to decrypt note.",
          )
        }
      }
    }
  }

  fun updateEditorDraft(transform: (NoteEditorState) -> NoteEditorState) {
    sessionManager.recordUserActivity()
    _editorState.update(transform)
  }

  fun saveEditorNote(newIndividualPassword: String? = null) {
    val state = _editorState.value
    if (state.title.isBlank() && state.content.isBlank()) {
      _editorState.update { it.copy(errorMessage = "Enter a title or note content before saving.") }
      return
    }
    if (newIndividualPassword != null && newIndividualPassword.length < 6) {
      _editorState.update {
        it.copy(errorMessage = "Individual note password must be at least 6 characters.")
      }
      return
    }

    viewModelScope.launch {
      _editorState.update { it.copy(isSaving = true, errorMessage = null) }
      val result =
        notesRepository.saveNote(
          existingId = state.noteId,
          title = state.title.trim().ifEmpty { "Untitled Note" },
          content = state.content,
          category = state.category,
          folder = state.folder,
          tags = state.tags,
          attachments = state.attachments,
          isPinned = state.isPinned,
          isFavorite = state.isFavorite,
          isArchived = state.isArchived,
          individualLockPassword = newIndividualPassword?.toCharArray(),
        )
      if (result.isSuccess) {
        val saved = result.getOrThrow()
        _editorState.update {
          it.copy(
            noteId = saved.id,
            isSaving = false,
            lastSavedTimestampMs = saved.updatedAt,
            savedSuccessfully = true,
            isIndividuallyLocked = saved.isIndividuallyLocked,
          )
        }
      } else {
        _editorState.update {
          it.copy(
            isSaving = false,
            errorMessage = result.exceptionOrNull()?.message ?: "Failed to encrypt and save note.",
          )
        }
      }
    }
  }

  fun autoSaveDraftIfEligible(optionalNewNotePassword: String? = null) {
    if (!sessionManager.preferences.value.autoSaveNotesEnabled) return
    val state = _editorState.value
    if (state.isLoading || state.isSaving || state.isAutoSaving || state.savedSuccessfully) return
    if (state.title.isBlank() && state.content.isBlank()) return
    if (state.isIndividuallyLocked && !state.isInnerUnlocked) return
    if (!sessionManager.isUnlocked()) return

    viewModelScope.launch {
      _editorState.update { it.copy(isAutoSaving = true) }
      val result =
        notesRepository.saveNote(
          existingId = state.noteId,
          title = state.title.trim().ifEmpty { "Untitled Note" },
          content = state.content,
          category = state.category,
          folder = state.folder,
          tags = state.tags,
          attachments = state.attachments,
          isPinned = state.isPinned,
          isFavorite = state.isFavorite,
          isArchived = state.isArchived,
          individualLockPassword =
            optionalNewNotePassword?.takeIf { it.length >= 6 }?.toCharArray(),
        )
      if (result.isSuccess) {
        val saved = result.getOrThrow()
        _editorState.update {
          it.copy(
            noteId = saved.id,
            isAutoSaving = false,
            lastSavedTimestampMs = saved.updatedAt,
          )
        }
      } else {
        _editorState.update { it.copy(isAutoSaving = false) }
      }
    }
  }

  fun attachFileFromUri(uri: Uri) {
    val currentId = _editorState.value.noteId ?: java.util.UUID.randomUUID().toString()
    viewModelScope.launch {
      _editorState.update { it.copy(noteId = currentId, isSaving = true, errorMessage = null) }
      val readRes =
        withContext(Dispatchers.IO) {
          runCatching {
            val resolver = app.contentResolver
            val mime = resolver.getType(uri) ?: "application/octet-stream"
            var name = "encrypted_attachment"
            resolver.query(uri, null, null, null, null)?.use { cursor ->
              val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (nameIdx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(nameIdx) ?: name
              }
            }
            val bytes =
              resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read attachment.")
            if (bytes.size > 10 * 1024 * 1024) {
              throw IllegalArgumentException("Attachment exceeds 10 MB safety limit.")
            }
            Triple(name, mime, bytes)
          }
        }

      if (readRes.isFailure) {
        _editorState.update {
          it.copy(
            isSaving = false,
            errorMessage = readRes.exceptionOrNull()?.message ?: "Could not read attachment.",
          )
        }
        return@launch
      }

      val (name, mime, rawBytes) = readRes.getOrThrow()
      val encryptRes =
        notesRepository.encryptAndSaveAttachment(
          noteId = currentId,
          fileName = name,
          mimeType = mime,
          rawBytes = rawBytes,
        )
      if (encryptRes.isSuccess) {
        val meta = encryptRes.getOrThrow()
        _editorState.update {
          it.copy(isSaving = false, attachments = it.attachments + meta)
        }
      } else {
        _editorState.update {
          it.copy(
            isSaving = false,
            errorMessage =
              encryptRes.exceptionOrNull()?.message ?: "Attachment encryption failed.",
          )
        }
      }
    }
  }

  fun removeAttachment(meta: NoteAttachmentMeta) {
    val vaultType = sessionManager.activeVaultType.value ?: return
    notesRepository.deleteEncryptedAttachmentFile(vaultType, meta.encryptedFileName)
    _decryptedAttachmentPreviews.update { map ->
      map[meta.id]?.fill(0)
      map - meta.id
    }
    _editorState.update { it.copy(attachments = it.attachments.filterNot { a -> a.id == meta.id }) }
  }

  fun loadAttachmentPreviewInMemory(noteId: String, meta: NoteAttachmentMeta) {
    viewModelScope.launch {
      val res = notesRepository.decryptAttachmentBytes(noteId, meta)
      if (res.isSuccess) {
        _decryptedAttachmentPreviews.update { it + (meta.id to res.getOrThrow()) }
      } else {
        _transientMessage.value =
          null to (res.exceptionOrNull()?.message ?: "Attachment decryption failed.")
      }
    }
  }

  fun clearAttachmentPreviewMemory() {
    _decryptedAttachmentPreviews.update { existing ->
      existing.values.forEach { it.fill(0) }
      emptyMap()
    }
  }

  fun unlockIndividualNote(noteId: String, password: String, onSuccess: () -> Unit) {
    viewModelScope.launch {
      val res = notesRepository.unlockIndividualNote(noteId, password.toCharArray())
      if (res.isSuccess) {
        loadNoteForEdit(noteId)
        onSuccess()
      } else {
        _transientMessage.value =
          null to (res.exceptionOrNull()?.message ?: "Incorrect note password.")
      }
    }
  }

  fun setOrUpdateIndividualLock(
    noteId: String,
    newNotePassword: String,
    confirmPassword: String,
    onDone: () -> Unit,
  ) {
    if (newNotePassword.length < 6) {
      _transientMessage.value = null to "Note password must be at least 6 characters."
      return
    }
    if (newNotePassword != confirmPassword) {
      _transientMessage.value = null to "Note passwords do not match."
      return
    }
    viewModelScope.launch {
      val noteRes = notesRepository.getNoteById(noteId)
      if (noteRes.isFailure) {
        _transientMessage.value = null to "Open/unlock the note first."
        return@launch
      }
      val note = noteRes.getOrThrow()
      if (!note.isInnerUnlocked) {
        _transientMessage.value = null to "Unlock this note before changing its password."
        return@launch
      }
      val saved =
        notesRepository.saveNote(
          existingId = note.id,
          title = note.title,
          content = note.content,
          category = note.category,
          folder = note.folder,
          tags = note.tags,
          attachments = note.attachments,
          isPinned = note.isPinned,
          isFavorite = note.isFavorite,
          isArchived = note.isArchived,
          individualLockPassword = newNotePassword.toCharArray(),
        )
      if (saved.isSuccess) {
        _transientMessage.value = "Individual note encryption enabled." to null
        onDone()
      } else {
        _transientMessage.value = null to "Failed to apply note lock."
      }
    }
  }

  fun removeIndividualLock(noteId: String, onDone: () -> Unit) {
    viewModelScope.launch {
      val noteRes = notesRepository.getNoteById(noteId)
      if (noteRes.isFailure) return@launch
      val note = noteRes.getOrThrow()
      if (!note.isInnerUnlocked) {
        _transientMessage.value = null to "Unlock this note before removing its password."
        return@launch
      }
      val res =
        notesRepository.saveNote(
          existingId = note.id,
          title = note.title,
          content = note.content,
          category = note.category,
          folder = note.folder,
          tags = note.tags,
          attachments = note.attachments,
          isPinned = note.isPinned,
          isFavorite = note.isFavorite,
          isArchived = note.isArchived,
          individualLockPassword = null,
          removeIndividualLock = true,
        )
      if (res.isSuccess) {
        _transientMessage.value = "Individual note lock removed." to null
        onDone()
      }
    }
  }

  fun relockIndividualNote(noteId: String) {
    viewModelScope.launch { notesRepository.lockIndividualNoteInMemory(noteId) }
  }

  fun togglePin(noteId: String) {
    viewModelScope.launch { notesRepository.togglePin(noteId) }
  }

  fun toggleFavorite(noteId: String) {
    viewModelScope.launch { notesRepository.toggleFavorite(noteId) }
  }

  fun archiveNote(noteId: String, archived: Boolean) {
    viewModelScope.launch {
      notesRepository.setArchived(noteId, archived)
      _transientMessage.value =
        (if (archived) "Note archived." else "Note unarchived.") to null
    }
  }

  fun moveToTrash(noteId: String) {
    viewModelScope.launch {
      notesRepository.moveToTrash(noteId)
      _transientMessage.value = "Note moved to Trash." to null
    }
  }

  fun restoreFromTrash(noteId: String) {
    viewModelScope.launch {
      notesRepository.restoreFromTrash(noteId)
      _transientMessage.value = "Note restored." to null
    }
  }

  fun deletePermanently(noteId: String) {
    viewModelScope.launch {
      notesRepository.deletePermanently(noteId)
      _transientMessage.value = "Encrypted record deleted." to null
    }
  }

  fun emptyTrash() {
    viewModelScope.launch {
      notesRepository.emptyTrash()
      _transientMessage.value = "Trash cleared." to null
    }
  }

  private fun filterInMemory(
    notes: List<DecryptedNote>,
    query: String,
    tab: NotesFilterTab,
    folder: String?,
    category: NoteCategory?,
    tag: String?,
  ): List<DecryptedNote> {
    val base =
      when (tab) {
        NotesFilterTab.ALL -> notes.filter { !it.isTrashed && !it.isArchived }
        NotesFilterTab.PINNED -> notes.filter { !it.isTrashed && !it.isArchived && it.isPinned }
        NotesFilterTab.FAVORITES ->
          notes.filter { !it.isTrashed && !it.isArchived && it.isFavorite }
        NotesFilterTab.FOLDERS ->
          notes.filter {
            !it.isTrashed && !it.isArchived && (folder == null || it.folder == folder)
          }
        NotesFilterTab.ARCHIVE -> notes.filter { !it.isTrashed && it.isArchived }
        NotesFilterTab.TRASH -> notes.filter { it.isTrashed }
      }

    val byCat = if (category == null) base else base.filter { it.category == category }
    val byTag = if (tag == null) byCat else byCat.filter { tag in it.tags }

    val q = query.trim().lowercase()
    if (q.isEmpty()) return byTag

    // In-memory search only; locked inner notes only match category/folder unless unlocked
    return byTag.filter { note ->
      note.title.lowercase().contains(q) ||
        (note.isInnerUnlocked && note.content.lowercase().contains(q)) ||
        note.folder.lowercase().contains(q) ||
        note.category.displayName.lowercase().contains(q) ||
        note.tags.any { it.lowercase().contains(q) }
    }
  }
}
