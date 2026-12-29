package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DecryptedNote
import com.example.domain.model.NoteCategory
import com.example.domain.model.NotesFilterTab
import com.example.domain.model.PanicShortcutMode
import com.example.domain.model.VaultType
import com.example.ui.components.BlackVaultTopBar
import com.example.ui.components.ModernNoteCard
import com.example.ui.components.PremiumDialog
import com.example.ui.components.PremiumVaultCard
import com.example.ui.components.StatusBanner
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultBackground
import com.example.ui.theme.VaultCardBackground
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultDanger
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultTextSecondary
import com.example.ui.theme.VaultViolet
import com.example.ui.viewmodel.NotesUiState

/**
 * Screen 6: Notes Library with RAM search, category/folder/tag filters, archive & trash
 */
@Composable
fun NotesListScreen(
  activeVaultType: VaultType,
  uiState: NotesUiState,
  panicShortcutMode: PanicShortcutMode,
  showBackButton: Boolean = true,
  bottomNavInset: Dp = 92.dp,
  onBack: () -> Unit,
  onPanicLock: () -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectTab: (NotesFilterTab) -> Unit,
  onSelectFolder: (String?) -> Unit,
  onSelectCategory: (NoteCategory?) -> Unit,
  onSelectTag: (String?) -> Unit,
  onAddFolder: (String) -> Unit,
  onCreateNote: () -> Unit,
  onOpenNote: (DecryptedNote) -> Unit,
  onTogglePin: (String) -> Unit,
  onToggleFavorite: (String) -> Unit,
  onArchive: (String, Boolean) -> Unit,
  onMoveToTrash: (String) -> Unit,
  onRestoreFromTrash: (String) -> Unit,
  onDeletePermanently: (String) -> Unit,
  onEmptyTrash: () -> Unit,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  var showNewFolderDialog by remember { mutableStateOf(false) }
  var newFolderName by remember { mutableStateOf("") }
  var searchVisible by remember { mutableStateOf(true) }

  Scaffold(
    containerColor = VaultBackground,
    topBar = {
      BlackVaultTopBar(
        title = "Encrypted Notes",
        onBack = if (showBackButton) onBack else null,
        onPanicLock = onPanicLock,
        activeVaultType = activeVaultType,
        panicShortcutMode = panicShortcutMode,
        extraActions = {
          IconButton(
            onClick = { searchVisible = !searchVisible },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("toggle_search_button"),
          ) {
            Icon(
              imageVector = VaultIcons.Search,
              contentDescription = stringResource(R.string.cd_search),
              tint = if (searchVisible) accent else VaultTextSecondary,
              modifier = Modifier.size(20.dp),
            )
          }
          if (uiState.activeTab == NotesFilterTab.FOLDERS) {
            IconButton(
              onClick = { showNewFolderDialog = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("new_folder_button"),
            ) {
              Icon(
                imageVector = VaultIcons.Folder,
                contentDescription = "New Folder",
                tint = accent,
                modifier = Modifier.size(20.dp),
              )
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (uiState.activeTab != NotesFilterTab.TRASH) {
        FloatingActionButton(
          onClick = onCreateNote,
          containerColor = accent,
          contentColor = VaultBackground,
          shape = RoundedCornerShape(18.dp),
          modifier =
            Modifier.padding(bottom = bottomNavInset).testTag("notes_list_create_fab"),
        ) {
          Icon(
            imageVector = VaultIcons.Plus,
            contentDescription = stringResource(R.string.cd_add_note),
            modifier = Modifier.size(24.dp),
          )
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxSize()) {
        // Focus-styled in-memory Search Bar
        AnimatedVisibility(
          visible = searchVisible || uiState.searchQuery.isNotEmpty(),
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically(),
        ) {
          OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = {
              Text("Search encrypted notes in RAM...", color = VaultTextSecondary)
            },
            leadingIcon = {
              Icon(
                imageVector = VaultIcons.Search,
                contentDescription = stringResource(R.string.cd_search),
                tint = accent,
                modifier = Modifier.size(19.dp),
              )
            },
            trailingIcon = {
              if (uiState.searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { onSearchChange("") },
                  modifier = Modifier.minimumInteractiveComponentSize(),
                ) {
                  Icon(
                    imageVector = VaultIcons.Close,
                    contentDescription = stringResource(R.string.cd_clear_search),
                    tint = VaultTextSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            },
            singleLine = true,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent,
                unfocusedBorderColor = VaultGlassBorder,
                focusedContainerColor = VaultCardBackground,
                unfocusedContainerColor = VaultCardBackground,
                focusedTextColor = VaultTextPrimary,
                unfocusedTextColor = VaultTextPrimary,
              ),
            shape = RoundedCornerShape(18.dp),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("notes_search_input"),
          )
        }

        // Primary Tabs: All, Pinned, Favorites, Folders, Archive, Trash
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          NotesFilterTab.entries.forEach { tab ->
            FilterChip(
              selected = uiState.activeTab == tab,
              onClick = { onSelectTab(tab) },
              label = { Text(tab.label) },
              shape = RoundedCornerShape(14.dp),
              colors =
                FilterChipDefaults.filterChipColors(
                  containerColor = VaultCardBackground,
                  labelColor = VaultTextSecondary,
                  selectedContainerColor = accent.copy(alpha = 0.20f),
                  selectedLabelColor = VaultTextPrimary,
                ),
              border =
                FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = uiState.activeTab == tab,
                  borderColor = VaultGlassBorder,
                  selectedBorderColor = accent.copy(alpha = 0.55f),
                ),
              modifier = Modifier.testTag("filter_tab_${tab.name.lowercase()}"),
            )
          }
        }

        // Folder Filter Strip
        if (uiState.activeTab == NotesFilterTab.FOLDERS) {
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilterChip(
              selected = uiState.selectedFolder == null,
              onClick = { onSelectFolder(null) },
              label = { Text("All Folders") },
            )
            uiState.stats.folders.forEach { folder ->
              FilterChip(
                selected = uiState.selectedFolder == folder,
                onClick = { onSelectFolder(folder) },
                label = { Text(folder) },
              )
            }
          }
        }

        // Category & Tag Filter Strip (Personal, Work, Credentials, etc.)
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          NoteCategory.entries.forEach { cat ->
            FilterChip(
              selected = uiState.selectedCategory == cat,
              onClick = {
                onSelectCategory(if (uiState.selectedCategory == cat) null else cat)
              },
              label = { Text(cat.displayName, style = MaterialTheme.typography.bodySmall) },
              shape = RoundedCornerShape(12.dp),
            )
          }
          uiState.stats.tags.forEach { tag ->
            FilterChip(
              selected = uiState.selectedTag == tag,
              onClick = { onSelectTag(if (uiState.selectedTag == tag) null else tag) },
              label = { Text("#$tag", style = MaterialTheme.typography.bodySmall) },
              shape = RoundedCornerShape(12.dp),
            )
          }
        }

        if (uiState.statusMessage != null) {
          Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            StatusBanner(message = uiState.statusMessage, isError = false)
          }
        }
        if (uiState.errorMessage != null) {
          Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            StatusBanner(message = uiState.errorMessage, isError = true)
          }
        }

        if (uiState.activeTab == NotesFilterTab.TRASH && uiState.filteredNotes.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End,
          ) {
            OutlinedButton(
              onClick = onEmptyTrash,
              border = BorderStroke(1.dp, VaultDanger.copy(alpha = 0.5f)),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("empty_trash_button"),
            ) {
              Icon(
                imageVector = VaultIcons.Trash,
                contentDescription = null,
                tint = VaultDanger,
                modifier = Modifier.size(17.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Empty Trash", color = VaultDanger)
            }
          }
        }

        if (uiState.filteredNotes.isEmpty()) {
          Box(
            modifier =
              Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
          ) {
            PremiumVaultCard(modifier = Modifier.fillMaxWidth()) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
              ) {
                Icon(
                  imageVector = VaultIcons.Lock,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                  text = "No matching encrypted notes",
                  style = MaterialTheme.typography.titleMedium,
                  color = VaultTextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "Create a note or adjust your search and category filters.",
                  style = MaterialTheme.typography.bodySmall,
                  color = VaultTextSecondary,
                )
              }
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding =
              PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = bottomNavInset + 84.dp,
              ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.filteredNotes, key = { it.id }) { note ->
              ModernNoteCard(
                note = note,
                accent = accent,
                onClick = { onOpenNote(note) },
                onTogglePin = { onTogglePin(note.id) },
                onToggleFavorite = { onToggleFavorite(note.id) },
                onArchive = { onArchive(note.id, !note.isArchived) },
                onMoveToTrash = { onMoveToTrash(note.id) },
                onRestore = { onRestoreFromTrash(note.id) },
                onDeletePermanent = { onDeletePermanently(note.id) },
              )
            }
          }
        }
      }
    }
  }

  if (showNewFolderDialog) {
    PremiumDialog(
      onDismissRequest = { showNewFolderDialog = false },
      title = "Create Encrypted Folder",
      accentColor = accent,
      content = {
        OutlinedTextField(
          value = newFolderName,
          onValueChange = { newFolderName = it },
          label = { Text("Folder Name") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      actions = {
        TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(
          onClick = {
            onAddFolder(newFolderName)
            newFolderName = ""
            showNewFolderDialog = false
          }
        ) {
          Text("Create", color = accent)
        }
      },
    )
  }
}
