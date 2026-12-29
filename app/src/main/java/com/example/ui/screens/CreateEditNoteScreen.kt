package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.material3.VerticalDivider
import com.example.R
import com.example.domain.model.NoteAttachmentMeta
import com.example.domain.model.NoteCategory
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.PremiumDialog
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.SecurePasswordField
import com.example.ui.components.SecurityBadgeChip
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCardBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultElevatedSurface
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultSecondaryBackground
import com.example.ui.theme.VaultSuccess
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.theme.VaultWarning
import com.example.ui.viewmodel.NoteEditorState
import kotlinx.coroutines.delay

/**
 * Screens 7 & 8: Distraction-free Create & Edit Note experience with live encrypted autosave,
 * rich markdown toolbar, tags, zero-permission Photo Picker & SAF encrypted attachments.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun CreateEditNoteScreen(
  isCreateMode: Boolean,
  activeVaultType: VaultType,
  editorState: NoteEditorState,
  folders: List<String>,
  decryptedAttachments: Map<String, ByteArray>,
  panicShortcutMode: PanicShortcutMode,
  autoSaveEnabled: Boolean = true,
  onSetExternalPromptActive: (Boolean) -> Unit,
  onUpdateDraft: ((NoteEditorState) -> NoteEditorState) -> Unit,
  onAutoSaveDraft: (optionalNoteLockPassword: String?) -> Unit = {},
  onSave: (optionalNoteLockPassword: String?) -> Unit,
  onAttachUri: (Uri) -> Unit,
  onRemoveAttachment: (NoteAttachmentMeta) -> Unit,
  onPreviewAttachment: (NoteAttachmentMeta) -> Unit,
  onOpenIndividualLockConfig: (String) -> Unit,
  onPanicLock: () -> Unit,
  onBack: () -> Unit,
) {
  val focusManager = LocalFocusManager.current
  val textToolbar = LocalTextToolbar.current
  val clipboardManager = LocalClipboardManager.current
  val density = LocalDensity.current
  val editorScrollState = rememberScrollState()
  val bringIntoViewRequester = remember { BringIntoViewRequester() }
  val imeBottomPx = WindowInsets.ime.getBottom(density)
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet

  var isPreviewMode by remember { mutableStateOf(false) }
  var isContentFocused by remember { mutableStateOf(false) }
  var contentTextLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
  var contentFieldValue by remember(editorState.noteId) {
    mutableStateOf(
      TextFieldValue(
        text = editorState.content,
        selection = TextRange(editorState.content.length),
      )
    )
  }
  var clipboardFeedback by remember { mutableStateOf<String?>(null) }
  var newTagInput by remember { mutableStateOf("") }
  var folderDropdownExpanded by remember { mutableStateOf(false) }
  var categoryDropdownExpanded by remember { mutableStateOf(false) }
  var moreOptionsExpanded by remember { mutableStateOf(false) }
  var showCreateLockPasswordDialog by remember { mutableStateOf(false) }
  var createModeNotePassword by remember { mutableStateOf("") }
  var viewingAttachmentMeta by remember { mutableStateOf<NoteAttachmentMeta?>(null) }

  // Keep TextFieldValue synced when content changes externally (load, preview checklist toggle).
  LaunchedEffect(editorState.content) {
    if (contentFieldValue.text != editorState.content) {
      val clampedStart = contentFieldValue.selection.start.coerceIn(0, editorState.content.length)
      val clampedEnd = contentFieldValue.selection.end.coerceIn(0, editorState.content.length)
      contentFieldValue =
        contentFieldValue.copy(
          text = editorState.content,
          selection = TextRange(clampedStart, clampedEnd),
        )
    }
  }

  // Auto-dismiss transient clipboard toast chip
  LaunchedEffect(clipboardFeedback) {
    if (clipboardFeedback != null) {
      delay(2200L)
      clipboardFeedback = null
    }
  }

  // Automatically scroll cursor into comfortable view above the keyboard while typing or pasting.
  LaunchedEffect(
    isContentFocused,
    contentFieldValue.text,
    contentFieldValue.selection,
    contentTextLayout,
    imeBottomPx,
  ) {
    if (!isContentFocused || isPreviewMode) return@LaunchedEffect
    val layout = contentTextLayout ?: return@LaunchedEffect
    val safeOffset = contentFieldValue.selection.end.coerceIn(0, layout.layoutInput.text.length)
    val cursorRect = layout.getCursorRect(safeOffset)
    val topMarginPx = with(density) { 24.dp.toPx() }
    val bottomMarginPx = with(density) { 96.dp.toPx() }
    val targetRect =
      Rect(
        left = cursorRect.left,
        top = (cursorRect.top - topMarginPx).coerceAtLeast(0f),
        right = cursorRect.right,
        bottom = cursorRect.bottom + bottomMarginPx,
      )
    runCatching { bringIntoViewRequester.bringIntoView(targetRect) }
  }

  fun updateContentValue(next: TextFieldValue) {
    contentFieldValue = next
    if (next.text != editorState.content) {
      onUpdateDraft { it.copy(content = next.text) }
    }
  }

  fun insertAtCursor(snippet: String, cursorOffsetFromStart: Int = snippet.length) {
    val current = contentFieldValue
    val start = current.selection.min.coerceIn(0, current.text.length)
    val end = current.selection.max.coerceIn(0, current.text.length)
    val updatedText = current.text.replaceRange(start, end, snippet)
    val cursorPos = (start + cursorOffsetFromStart).coerceIn(0, updatedText.length)
    updateContentValue(
      TextFieldValue(
        text = updatedText,
        selection = TextRange(cursorPos),
      )
    )
  }

  fun copySelectionOrAll() {
    textToolbar.hide()
    val current = contentFieldValue
    val hasSelection = current.selection.start != current.selection.end
    val textToCopy =
      if (hasSelection) {
        current.text.substring(
          current.selection.min.coerceIn(0, current.text.length),
          current.selection.max.coerceIn(0, current.text.length),
        )
      } else {
        current.text
      }
    if (textToCopy.isEmpty()) {
      clipboardFeedback = "Nothing to copy"
    } else {
      clipboardManager.setText(AnnotatedString(textToCopy))
      clipboardFeedback = if (hasSelection) "Copied selection" else "Copied note"
    }
  }

  fun cutSelection() {
    textToolbar.hide()
    val current = contentFieldValue
    val start = current.selection.min.coerceIn(0, current.text.length)
    val end = current.selection.max.coerceIn(0, current.text.length)
    if (start == end) {
      copySelectionOrAll()
      return
    }
    val selected = current.text.substring(start, end)
    clipboardManager.setText(AnnotatedString(selected))
    val updatedText = current.text.removeRange(start, end)
    updateContentValue(TextFieldValue(text = updatedText, selection = TextRange(start)))
    clipboardFeedback = "Cut selection"
  }

  fun pasteAtCursor() {
    textToolbar.hide()
    val clipText = clipboardManager.getText()?.text
    if (clipText.isNullOrEmpty()) {
      clipboardFeedback = "Clipboard is empty"
      return
    }
    insertAtCursor(clipText)
    clipboardFeedback = "Pasted from clipboard"
  }

  fun selectAllContent() {
    textToolbar.hide()
    val current = contentFieldValue
    if (current.text.isEmpty()) {
      clipboardFeedback = "Note is empty"
      return
    }
    contentFieldValue =
      current.copy(selection = TextRange(0, current.text.length))
    clipboardFeedback = "Selected all (${current.text.length} chars)"
  }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      onSetExternalPromptActive(false)
      if (uri != null) onAttachUri(uri)
    }

  val documentPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      onSetExternalPromptActive(false)
      if (uri != null) onAttachUri(uri)
    }

  LaunchedEffect(editorState.savedSuccessfully) {
    if (editorState.savedSuccessfully) {
      textToolbar.hide()
      focusManager.clearFocus(force = true)
      onBack()
    }
  }

  // Real debounced encrypted autosave when editing/writing
  LaunchedEffect(
    autoSaveEnabled,
    editorState.title,
    editorState.content,
    editorState.category,
    editorState.folder,
    editorState.tags,
    editorState.isPinned,
    editorState.isFavorite,
  ) {
    if (!autoSaveEnabled) return@LaunchedEffect
    if (editorState.title.isBlank() && editorState.content.isBlank()) return@LaunchedEffect
    delay(1600L)
    onAutoSaveDraft(createModeNotePassword.takeIf { it.isNotEmpty() })
  }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = if (isCreateMode) "New Encrypted Note" else "Encrypted Note",
        onBack = {
          textToolbar.hide()
          focusManager.clearFocus(force = true)
          onBack()
        },
        onPanicLock = {
          textToolbar.hide()
          focusManager.clearFocus(force = true)
          onPanicLock()
        },
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
        extraActions = {
          IconButton(
            onClick = { onUpdateDraft { it.copy(isFavorite = !it.isFavorite) } },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_favorite_icon"),
          ) {
            Icon(
              imageVector = VaultIcons.Star,
              contentDescription = stringResource(R.string.cd_favorite_note),
              tint = if (editorState.isFavorite) VaultWarning else VaultTextMuted,
              modifier = Modifier.size(20.dp),
            )
          }
          IconButton(
            onClick = {
              textToolbar.hide()
              focusManager.clearFocus(force = true)
              onSave(createModeNotePassword.takeIf { it.isNotEmpty() })
            },
            enabled = !editorState.isSaving,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("note_save_icon_button"),
          ) {
            Icon(
              imageVector = VaultIcons.CheckCircle,
              contentDescription = "Save Note",
              tint = accent,
              modifier = Modifier.size(21.dp),
            )
          }
          Box {
            IconButton(
              onClick = { moreOptionsExpanded = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_more_options"),
            ) {
              Icon(
                imageVector = VaultIcons.MoreVertical,
                contentDescription = stringResource(R.string.cd_more_options),
                tint = VaultTextSecondary,
                modifier = Modifier.size(20.dp),
              )
            }
            DropdownMenu(
              expanded = moreOptionsExpanded,
              onDismissRequest = { moreOptionsExpanded = false },
              containerColor = VaultElevatedSurface,
            ) {
              DropdownMenuItem(
                text = {
                  Text(if (isPreviewMode) "Switch to Editor" else "Markdown Preview", color = VaultTextPrimary)
                },
                leadingIcon = { Icon(Icons.Default.Preview, contentDescription = null, tint = accent) },
                onClick = {
                  moreOptionsExpanded = false
                  isPreviewMode = !isPreviewMode
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (editorState.isPinned) "Unpin Note" else "Pin Note",
                    color = VaultTextPrimary,
                  )
                },
                leadingIcon = { Icon(VaultIcons.Pin, contentDescription = null, tint = accent) },
                onClick = {
                  moreOptionsExpanded = false
                  onUpdateDraft { it.copy(isPinned = !it.isPinned) }
                },
              )
              DropdownMenuItem(
                text = { Text("Copy Full Note", color = VaultTextPrimary) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accent) },
                onClick = {
                  moreOptionsExpanded = false
                  val full =
                    if (editorState.title.isNotBlank()) "${editorState.title}\n\n${contentFieldValue.text}"
                    else contentFieldValue.text
                  if (full.isNotEmpty()) {
                    clipboardManager.setText(AnnotatedString(full))
                    clipboardFeedback = "Copied full note"
                  } else {
                    clipboardFeedback = "Nothing to copy"
                  }
                },
              )
              DropdownMenuItem(
                text = { Text("Paste from Clipboard", color = VaultTextPrimary) },
                leadingIcon = { Icon(Icons.Default.ContentPaste, contentDescription = null, tint = accent) },
                onClick = {
                  moreOptionsExpanded = false
                  pasteAtCursor()
                },
              )
              DropdownMenuItem(
                text = { Text("Note Lock Protection", color = VaultTextPrimary) },
                leadingIcon = { Icon(VaultIcons.Lock, contentDescription = null, tint = VaultWarning) },
                onClick = {
                  moreOptionsExpanded = false
                  if (editorState.noteId != null && !isCreateMode) {
                    onOpenIndividualLockConfig(editorState.noteId)
                  } else {
                    showCreateLockPasswordDialog = true
                  }
                },
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (editorState.isLoading) {
      Box(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = accent)
      }
      return@Scaffold
    }

    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier =
          Modifier.widthIn(max = 720.dp)
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(editorScrollState)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Real Encryption & Auto-Save Status Strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = VaultIcons.Lock,
              contentDescription = null,
              tint = if (editorState.isAutoSaving) VaultCyan else VaultSuccess,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text =
                when {
                  clipboardFeedback != null -> clipboardFeedback!!
                  editorState.isSaving -> "Encrypting & sealing..."
                  editorState.isAutoSaving -> "Auto-saving encrypted draft..."
                  editorState.lastSavedTimestampMs != null -> "Encrypted & saved locally"
                  else -> "AES-256-GCM memory buffer"
                },
              style = MaterialTheme.typography.bodySmall,
              color =
                when {
                  clipboardFeedback != null -> accent
                  editorState.isAutoSaving -> VaultCyan
                  else -> VaultTextSecondary
                },
            )
          }
          SecurityBadgeChip(
            text = if (isPreviewMode) "PREVIEW" else "MARKDOWN",
            accentColor = accent,
            onClick = { isPreviewMode = !isPreviewMode },
            modifier = Modifier.testTag("note_preview_toggle"),
          )
        }

        if (editorState.errorMessage != null) {
          StatusBanner(message = editorState.errorMessage, isError = true)
        }

        // Quick Metadata Chips
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilterChip(
            selected = editorState.isPinned,
            onClick = { onUpdateDraft { it.copy(isPinned = !it.isPinned) } },
            leadingIcon = {
              Icon(VaultIcons.Pin, contentDescription = null, modifier = Modifier.size(15.dp))
            },
            label = { Text("Pin") },
            modifier = Modifier.testTag("editor_pin_chip"),
          )
          FilterChip(
            selected = editorState.isFavorite,
            onClick = { onUpdateDraft { it.copy(isFavorite = !it.isFavorite) } },
            leadingIcon = {
              Icon(VaultIcons.Star, contentDescription = null, modifier = Modifier.size(15.dp))
            },
            label = { Text("Favorite") },
            modifier = Modifier.testTag("editor_favorite_chip"),
          )
          FilterChip(
            selected = editorState.isIndividuallyLocked || createModeNotePassword.isNotEmpty(),
            onClick = {
              if (editorState.noteId != null && !isCreateMode) {
                onOpenIndividualLockConfig(editorState.noteId)
              } else {
                showCreateLockPasswordDialog = true
              }
            },
            leadingIcon = {
              Icon(
                if (editorState.isIndividuallyLocked || createModeNotePassword.isNotEmpty())
                  VaultIcons.Lock
                else VaultIcons.Unlock,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
            },
            label = {
              Text(
                if (editorState.isIndividuallyLocked || createModeNotePassword.isNotEmpty())
                  "Note Locked"
                else "Lock Note"
              )
            },
            modifier = Modifier.testTag("editor_lock_note_chip"),
          )
        }

        // Distraction-Free Title Input
        TextField(
          value = editorState.title,
          onValueChange = { newTitle -> onUpdateDraft { it.copy(title = newTitle) } },
          placeholder = {
            Text(
              text = "Untitled Encrypted Note",
              style = MaterialTheme.typography.headlineMedium,
              color = VaultTextMuted,
            )
          },
          singleLine = true,
          textStyle = MaterialTheme.typography.headlineMedium.copy(color = VaultTextPrimary),
          colors =
            TextFieldDefaults.colors(
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              focusedIndicatorColor = accent.copy(alpha = 0.5f),
              unfocusedIndicatorColor = VaultGlassBorder,
              cursorColor = VaultCyan,
            ),
          modifier = Modifier.fillMaxWidth().testTag("note_title_input"),
        )

        // Folder & Category Selectors
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ExposedDropdownMenuBox(
            expanded = folderDropdownExpanded,
            onExpandedChange = { folderDropdownExpanded = it },
            modifier = Modifier.weight(1f),
          ) {
            OutlinedTextField(
              value = editorState.folder,
              onValueChange = {},
              readOnly = true,
              label = { Text("Folder") },
              trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = folderDropdownExpanded)
              },
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = accent,
                  unfocusedBorderColor = VaultGlassBorder,
                  focusedContainerColor = VaultCardBackground,
                  unfocusedContainerColor = VaultCardBackground,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(
              expanded = folderDropdownExpanded,
              onDismissRequest = { folderDropdownExpanded = false },
            ) {
              folders.forEach { folder ->
                DropdownMenuItem(
                  text = { Text(folder) },
                  onClick = {
                    onUpdateDraft { it.copy(folder = folder) }
                    folderDropdownExpanded = false
                  },
                )
              }
            }
          }

          ExposedDropdownMenuBox(
            expanded = categoryDropdownExpanded,
            onExpandedChange = { categoryDropdownExpanded = it },
            modifier = Modifier.weight(1f),
          ) {
            OutlinedTextField(
              value = editorState.category.displayName,
              onValueChange = {},
              readOnly = true,
              label = { Text("Category") },
              trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryDropdownExpanded)
              },
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = accent,
                  unfocusedBorderColor = VaultGlassBorder,
                  focusedContainerColor = VaultCardBackground,
                  unfocusedContainerColor = VaultCardBackground,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            )
            ExposedDropdownMenu(
              expanded = categoryDropdownExpanded,
              onDismissRequest = { categoryDropdownExpanded = false },
            ) {
              NoteCategory.entries.forEach { cat ->
                DropdownMenuItem(
                  text = { Text(cat.displayName) },
                  onClick = {
                    onUpdateDraft { it.copy(category = cat) }
                    categoryDropdownExpanded = false
                  },
                )
              }
            }
          }
        }

        // Rich Text & Clipboard Toolbar + Auto-Scrolling Writing Surface
        if (!isPreviewMode) {
          PremiumVaultCard(
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              // Dedicated one-tap clipboard controls (Copy / Paste / Cut / Select All)
              IconButton(
                onClick = { copySelectionOrAll() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_copy_button"),
              ) {
                Icon(
                  Icons.Default.ContentCopy,
                  contentDescription = stringResource(R.string.cd_copy_text),
                  tint = VaultCyan,
                )
              }
              IconButton(
                onClick = { pasteAtCursor() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_paste_button"),
              ) {
                Icon(
                  Icons.Default.ContentPaste,
                  contentDescription = stringResource(R.string.cd_paste_text),
                  tint = VaultCyan,
                )
              }
              IconButton(
                onClick = { cutSelection() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_cut_button"),
              ) {
                Icon(
                  Icons.Default.ContentCut,
                  contentDescription = stringResource(R.string.cd_cut_text),
                  tint = VaultTextSecondary,
                )
              }
              IconButton(
                onClick = { selectAllContent() },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("editor_select_all_button"),
              ) {
                Icon(
                  Icons.Default.SelectAll,
                  contentDescription = stringResource(R.string.cd_select_all),
                  tint = VaultTextSecondary,
                )
              }

              VerticalDivider(
                modifier = Modifier.height(22.dp).padding(horizontal = 4.dp),
                color = VaultGlassBorder,
              )

              // Cursor-aware markdown formatting actions
              IconButton(
                onClick = { insertAtCursor("**bold**", cursorOffsetFromStart = 2) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.FormatBold, contentDescription = "Insert Bold", tint = VaultTextSecondary)
              }
              IconButton(
                onClick = { insertAtCursor("*italic*", cursorOffsetFromStart = 1) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.FormatItalic, contentDescription = "Insert Italic", tint = VaultTextSecondary)
              }
              IconButton(
                onClick = {
                  val pos = contentFieldValue.selection.min.coerceIn(0, contentFieldValue.text.length)
                  val before = contentFieldValue.text.substring(0, pos)
                  val prefix = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
                  insertAtCursor("${prefix}# Heading\n")
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.Title, contentDescription = "Insert Heading", tint = VaultTextSecondary)
              }
              IconButton(
                onClick = {
                  val pos = contentFieldValue.selection.min.coerceIn(0, contentFieldValue.text.length)
                  val before = contentFieldValue.text.substring(0, pos)
                  val prefix = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
                  insertAtCursor("${prefix}- List item")
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.FormatListBulleted, contentDescription = "Insert Bullet", tint = VaultTextSecondary)
              }
              IconButton(
                onClick = {
                  val pos = contentFieldValue.selection.min.coerceIn(0, contentFieldValue.text.length)
                  val before = contentFieldValue.text.substring(0, pos)
                  val prefix = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
                  insertAtCursor("${prefix}- [ ] Checklist item")
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.CheckBox, contentDescription = "Insert Checklist", tint = VaultTextSecondary)
              }
              IconButton(
                onClick = { insertAtCursor("`code`", cursorOffsetFromStart = 1) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(Icons.Default.Code, contentDescription = "Insert Monospace Code", tint = VaultTextSecondary)
              }
            }
          }

          Surface(
            color = VaultCardBackground,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(if (isContentFocused) 1.5.dp else 1.dp, if (isContentFocused) accent else VaultGlassBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            BasicTextField(
              value = contentFieldValue,
              onValueChange = { next -> updateContentValue(next) },
              onTextLayout = { layout -> contentTextLayout = layout },
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = VaultTextPrimary),
              cursorBrush = SolidColor(VaultCyan),
              minLines = 9,
              decorationBox = { innerTextField ->
                Box(
                  modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                  if (contentFieldValue.text.isEmpty()) {
                    Text(
                      text = "Begin writing private notes...\nEncrypted in memory and sealed with AES-256-GCM.",
                      style = MaterialTheme.typography.bodyLarge,
                      color = VaultTextMuted,
                    )
                  }
                  innerTextField()
                }
              },
              modifier =
                Modifier.fillMaxWidth()
                  .bringIntoViewRequester(bringIntoViewRequester)
                  .onFocusChanged { isContentFocused = it.isFocused }
                  .testTag("note_content_input"),
            )
          }
        } else {
          PremiumVaultCard(
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            RichTextNoteRenderer(
              content = editorState.content,
              accent = accent,
              onToggleChecklistLine = { lineIndex ->
                val lines = editorState.content.lines().toMutableList()
                val line = lines.getOrNull(lineIndex) ?: return@RichTextNoteRenderer
                lines[lineIndex] =
                  when {
                    line.startsWith("- [ ] ") -> "- [x] " + line.removePrefix("- [ ] ")
                    line.startsWith("- [x] ") -> "- [ ] " + line.removePrefix("- [x] ")
                    else -> line
                  }
                onUpdateDraft { it.copy(content = lines.joinToString("\n")) }
              },
              modifier = Modifier.padding(18.dp),
            )
          }
        }

        // Tags
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newTagInput,
            onValueChange = { newTagInput = it },
            label = { Text("Add Tag") },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = VaultGlassBorder,
                focusedContainerColor = VaultCardBackground,
                unfocusedContainerColor = VaultCardBackground,
              ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("note_tag_input"),
          )
          OutlinedButton(
            onClick = {
              val clean = newTagInput.trim().removePrefix("#")
              if (clean.isNotEmpty() && clean !in editorState.tags) {
                onUpdateDraft { it.copy(tags = it.tags + clean) }
                newTagInput = ""
              }
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, VaultGlassBorder),
            modifier = Modifier.height(54.dp).testTag("note_add_tag_button"),
          ) {
            Text("Add", color = VaultTextPrimary)
          }
        }

        if (editorState.tags.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            editorState.tags.forEach { tag ->
              InputChip(
                selected = true,
                onClick = { onUpdateDraft { it.copy(tags = it.tags - tag) } },
                label = { Text("#$tag") },
                trailingIcon = {
                  Icon(
                    imageVector = VaultIcons.Close,
                    contentDescription = "Remove tag",
                    modifier = Modifier.size(14.dp),
                  )
                },
              )
            }
          }
        }

        // Encrypted Attachments (Zero-permission Photo Picker + SAF)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedButton(
            onClick = {
              onSetExternalPromptActive(true)
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            border = BorderStroke(1.dp, VaultGlassBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("attach_image_button"),
          ) {
            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp), tint = accent)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Encrypt Image", color = VaultTextPrimary)
          }
          OutlinedButton(
            onClick = {
              onSetExternalPromptActive(true)
              documentPickerLauncher.launch(arrayOf("*/*"))
            },
            border = BorderStroke(1.dp, VaultGlassBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("attach_file_button"),
          ) {
            Icon(
              imageVector = VaultIcons.Backup,
              contentDescription = stringResource(R.string.cd_attach_file),
              tint = accent,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Encrypt File", color = VaultTextPrimary)
          }
        }

        editorState.attachments.forEach { meta ->
          PremiumVaultCard(
            shape = RoundedCornerShape(14.dp),
            onClick = {
              viewingAttachmentMeta = meta
              onPreviewAttachment(meta)
            },
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = VaultIcons.Lock,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                  Text(meta.fileName, style = MaterialTheme.typography.titleSmall, color = VaultTextPrimary)
                  Text(
                    text = "${meta.sizeBytes / 1024 + 1} KB • AES-256-GCM encrypted",
                    style = MaterialTheme.typography.bodySmall,
                    color = VaultTextSecondary,
                  )
                }
              }
              IconButton(
                onClick = { onRemoveAttachment(meta) },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = VaultIcons.Close,
                  contentDescription = "Remove attachment",
                  tint = VaultDanger,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
          onClick = {
            textToolbar.hide()
            focusManager.clearFocus(force = true)
            onSave(createModeNotePassword.takeIf { it.isNotEmpty() })
          },
          enabled = !editorState.isSaving,
          colors = ButtonDefaults.buttonColors(containerColor = accent),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().height(56.dp).testTag("note_save_button"),
        ) {
          if (editorState.isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              color = VaultBackground,
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Encrypting...", color = VaultBackground)
          } else {
            Text(
              text = "Encrypt & Save Note",
              style = MaterialTheme.typography.titleMedium,
              color = VaultBackground,
            )
          }
        }
      }
    }
  }

  if (showCreateLockPasswordDialog) {
    var tempPwd by remember { mutableStateOf(createModeNotePassword) }
    PremiumDialog(
      onDismissRequest = { showCreateLockPasswordDialog = false },
      title = "Protect This Note",
      accentColor = accent,
      content = {
        Text(
          text =
            "Applies an extra AES-256-GCM encryption layer with an independent note password (min 6 chars).",
          style = MaterialTheme.typography.bodySmall,
          color = VaultTextSecondary,
        )
        Spacer(modifier = Modifier.height(10.dp))
        SecurePasswordField(
          value = tempPwd,
          onValueChange = { tempPwd = it },
          label = "Note Password",
          testTag = "create_note_lock_password_input",
        )
      },
      actions = {
        TextButton(
          onClick = {
            createModeNotePassword = ""
            showCreateLockPasswordDialog = false
          }
        ) {
          Text("Clear")
        }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
          onClick = {
            if (tempPwd.length >= 6) {
              createModeNotePassword = tempPwd
              showCreateLockPasswordDialog = false
            }
          }
        ) {
          Text("Apply", color = accent)
        }
      },
    )
  }

  viewingAttachmentMeta?.let { meta ->
    val decryptedBytes = decryptedAttachments[meta.id]
    PremiumDialog(
      onDismissRequest = { viewingAttachmentMeta = null },
      title = meta.fileName,
      accentColor = accent,
      content = {
        if (decryptedBytes == null) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = accent)
            Spacer(modifier = Modifier.width(12.dp))
            Text("Decrypting attachment in memory...", color = VaultTextSecondary)
          }
        } else if (meta.mimeType.startsWith("image/")) {
          val bitmap = remember(decryptedBytes) {
            BitmapFactory.decodeByteArray(decryptedBytes, 0, decryptedBytes.size)
          }
          if (bitmap != null) {
            Image(
              bitmap = bitmap.asImageBitmap(),
              contentDescription = meta.fileName,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxWidth().height(260.dp),
            )
          } else {
            Text("Image decoding failed.", color = VaultDanger)
          }
        } else {
          Text(
            text =
              "Decrypted in RAM (${decryptedBytes.size} bytes, ${meta.mimeType}). Zero plaintext temporary files written to disk.",
            style = MaterialTheme.typography.bodyMedium,
            color = VaultTextSecondary,
          )
        }
      },
      actions = {
        TextButton(onClick = { viewingAttachmentMeta = null }) {
          Text("Close", color = accent)
        }
      },
    )
  }
}

@Composable
private fun RichTextNoteRenderer(
  content: String,
  accent: Color,
  onToggleChecklistLine: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val lines = remember(content) { content.lines() }
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    if (content.isBlank()) {
      Text(
        text = "Nothing to preview.",
        style = MaterialTheme.typography.bodyMedium,
        color = VaultTextSecondary,
      )
    } else {
      lines.forEachIndexed { idx, line ->
        when {
          line.startsWith("# ") -> {
            Text(
              text = line.removePrefix("# "),
              style = MaterialTheme.typography.headlineSmall,
              color = VaultTextPrimary,
            )
          }
          line.startsWith("- [ ] ") || line.startsWith("- [x] ") -> {
            val checked = line.startsWith("- [x] ")
            val text = line.removePrefix("- [ ] ").removePrefix("- [x] ")
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { onToggleChecklistLine(idx) },
            ) {
              Icon(
                imageVector =
                  if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (checked) accent else VaultTextSecondary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = parseInlineFormatting(text),
                style = MaterialTheme.typography.bodyLarge,
                color = VaultTextPrimary,
              )
            }
          }
          line.startsWith("- ") -> {
            Row(modifier = Modifier.fillMaxWidth()) {
              Text("•  ", color = accent, style = MaterialTheme.typography.bodyLarge)
              Text(
                text = parseInlineFormatting(line.removePrefix("- ")),
                style = MaterialTheme.typography.bodyLarge,
                color = VaultTextPrimary,
              )
            }
          }
          else -> {
            Text(
              text = parseInlineFormatting(line),
              style = MaterialTheme.typography.bodyLarge,
              color = VaultTextPrimary,
            )
          }
        }
      }
    }
  }
}

private fun parseInlineFormatting(raw: String) = buildAnnotatedString {
  var i = 0
  while (i < raw.length) {
    when {
      raw.startsWith("**", i) -> {
        val end = raw.indexOf("**", i + 2)
        if (end != -1) {
          withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(raw.substring(i + 2, end)) }
          i = end + 2
        } else {
          append(raw[i])
          i++
        }
      }
      raw.startsWith("*", i) -> {
        val end = raw.indexOf("*", i + 1)
        if (end != -1) {
          withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(raw.substring(i + 1, end)) }
          i = end + 1
        } else {
          append(raw[i])
          i++
        }
      }
      raw.startsWith("`", i) -> {
        val end = raw.indexOf("`", i + 1)
        if (end != -1) {
          withStyle(
            SpanStyle(
              fontFamily = FontFamily.Monospace,
              background = VaultSecondaryBackground,
            )
          ) {
            append(" ${raw.substring(i + 1, end)} ")
          }
          i = end + 1
        } else {
          append(raw[i])
          i++
        }
      }
      else -> {
        append(raw[i])
        i++
      }
    }
  }
}
