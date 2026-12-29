package com.example.ui.components

import android.graphics.Rect as AndroidRect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import kotlin.math.roundToInt

/**
 * Lifecycle-safe Android [TextToolbar] implementation for Jetpack Compose.
 *
 * Prevents duplicate [ActionMode.finish] calls on `TYPE_FLOATING` action modes when menus
 * close after action clicks, focus changes, view detach, or screen disposal during navigation
 * (preventing `DecorView: Destroying unexpected ActionMode instance of TYPE_FLOATING` errors),
 * while keeping the menu open after `Select All` so users can immediately tap Copy or Cut.
 */
class SafeAndroidTextToolbar(
  private val view: View,
) : TextToolbar {

  private var actionMode: ActionMode? = null
  private var isModeClosingOrDestroyed: Boolean = true
  private var isViewAttached: Boolean = view.isAttachedToWindow
  private var contentRect: Rect = Rect.Zero

  private var onCopy: (() -> Unit)? = null
  private var onPaste: (() -> Unit)? = null
  private var onCut: (() -> Unit)? = null
  private var onSelectAll: (() -> Unit)? = null

  override var status: TextToolbarStatus = TextToolbarStatus.Hidden
    private set

  private val attachStateListener =
    object : View.OnAttachStateChangeListener {
      override fun onViewAttachedToWindow(v: View) {
        isViewAttached = true
      }

      override fun onViewDetachedFromWindow(v: View) {
        // Window teardown already destroys floating ActionModes; clear refs without calling finish().
        isViewAttached = false
        clearModeState()
      }
    }

  init {
    view.addOnAttachStateChangeListener(attachStateListener)
  }

  private val actionModeCallback =
    object : ActionMode.Callback2() {
      override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (menu == null || mode == null) return false
        updateMenuItems(menu)
        return menu.size() > 0
      }

      override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
        if (menu == null || mode == null) return false
        menu.clear()
        updateMenuItems(menu)
        return menu.size() > 0
      }

      override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
        val itemId = item?.itemId ?: return false
        val action =
          when (itemId) {
            MENU_ID_COPY -> onCopy
            MENU_ID_PASTE -> onPaste
            MENU_ID_CUT -> onCut
            MENU_ID_SELECT_ALL -> onSelectAll
            else -> return false
          }

        if (itemId == MENU_ID_SELECT_ALL) {
          // Keep the ActionMode open so Compose updates the menu with Copy/Cut immediately.
          action?.invoke()
          actionMode?.invalidate()
          return true
        }

        // Capture mode locally, invoke Compose action, and finish at most once.
        val activeBefore = actionMode
        action?.invoke()
        if (mode != null && activeBefore === mode && actionMode === mode && !isModeClosingOrDestroyed) {
          finishModeSafely(mode)
        }
        return true
      }

      override fun onDestroyActionMode(mode: ActionMode?) {
        if (mode == null || actionMode === mode) {
          clearModeState()
        }
      }

      override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: AndroidRect?) {
        outRect?.set(
          contentRect.left.roundToInt(),
          contentRect.top.roundToInt(),
          contentRect.right.roundToInt(),
          contentRect.bottom.roundToInt(),
        )
      }
    }

  private fun updateMenuItems(menu: Menu) {
    if (onCopy != null) {
      menu.add(Menu.NONE, MENU_ID_COPY, 0, android.R.string.copy)
        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
    }
    if (onPaste != null) {
      menu.add(Menu.NONE, MENU_ID_PASTE, 1, android.R.string.paste)
        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
    }
    if (onCut != null) {
      menu.add(Menu.NONE, MENU_ID_CUT, 2, android.R.string.cut)
        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
    }
    if (onSelectAll != null) {
      menu.add(Menu.NONE, MENU_ID_SELECT_ALL, 3, android.R.string.selectAll)
        .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
    }
  }

  override fun showMenu(
    rect: Rect,
    onCopyRequested: (() -> Unit)?,
    onPasteRequested: (() -> Unit)?,
    onCutRequested: (() -> Unit)?,
    onSelectAllRequested: (() -> Unit)?,
  ) {
    contentRect = rect
    onCopy = onCopyRequested
    onPaste = onPasteRequested
    onCut = onCutRequested
    onSelectAll = onSelectAllRequested

    if (!isViewAttached || !view.isAttachedToWindow) {
      clearModeState()
      return
    }

    val hasAnyAction =
      onCopyRequested != null ||
        onPasteRequested != null ||
        onCutRequested != null ||
        onSelectAllRequested != null
    if (!hasAnyAction) {
      hide()
      return
    }

    val currentMode = actionMode
    if (currentMode != null && !isModeClosingOrDestroyed) {
      status = TextToolbarStatus.Shown
      runCatching {
        currentMode.invalidateContentRect()
        currentMode.invalidate()
      }
      return
    }

    isModeClosingOrDestroyed = false
    status = TextToolbarStatus.Shown
    val started =
      runCatching {
        view.startActionMode(actionModeCallback, ActionMode.TYPE_FLOATING)
      }.getOrNull()

    if (started == null) {
      clearModeState()
    } else {
      actionMode = started
    }
  }

  override fun hide() {
    val currentMode = actionMode
    val alreadyClosing = isModeClosingOrDestroyed
    clearModeState()
    if (currentMode != null && !alreadyClosing) {
      finishModeSafely(currentMode)
    }
  }

  fun dispose() {
    hide()
    view.removeOnAttachStateChangeListener(attachStateListener)
  }

  private fun clearModeState() {
    actionMode = null
    isModeClosingOrDestroyed = true
    status = TextToolbarStatus.Hidden
  }

  private fun finishModeSafely(mode: ActionMode) {
    isModeClosingOrDestroyed = true
    actionMode = null
    status = TextToolbarStatus.Hidden
    if (isViewAttached && view.isAttachedToWindow) {
      runCatching { mode.finish() }
    }
  }

  private companion object {
    const val MENU_ID_COPY = 0
    const val MENU_ID_PASTE = 1
    const val MENU_ID_CUT = 2
    const val MENU_ID_SELECT_ALL = 3
  }
}

@Composable
fun rememberSafeTextToolbar(): SafeAndroidTextToolbar {
  val view = LocalView.current
  val toolbar = remember(view) { SafeAndroidTextToolbar(view) }
  DisposableEffect(toolbar) {
    onDispose { toolbar.dispose() }
  }
  return toolbar
}
