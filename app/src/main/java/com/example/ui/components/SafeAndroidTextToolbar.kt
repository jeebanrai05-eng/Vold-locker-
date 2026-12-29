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
 * Prevents double-finish calls to [ActionMode.finish] on `TYPE_FLOATING` action modes when
 * menus close after an action click, focus clears, or screens dispose during navigation
 * (eliminating `DecorView: Destroying unexpected ActionMode instance of TYPE_FLOATING` errors).
 */
class SafeAndroidTextToolbar(
  private val view: View,
) : TextToolbar {

  private var actionMode: ActionMode? = null
  private var isModeClosingOrDestroyed: Boolean = false
  private var contentRect: Rect = Rect.Zero

  private var onCopy: (() -> Unit)? = null
  private var onPaste: (() -> Unit)? = null
  private var onCut: (() -> Unit)? = null
  private var onSelectAll: (() -> Unit)? = null

  override var status: TextToolbarStatus = TextToolbarStatus.Hidden
    private set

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
        return true
      }

      override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
        val action =
          when (item?.itemId) {
            MENU_ID_COPY -> onCopy
            MENU_ID_PASTE -> onPaste
            MENU_ID_CUT -> onCut
            MENU_ID_SELECT_ALL -> onSelectAll
            else -> return false
          }
        action?.invoke()
        if (mode != null && actionMode === mode && !isModeClosingOrDestroyed) {
          isModeClosingOrDestroyed = true
          actionMode = null
          status = TextToolbarStatus.Hidden
          mode.finish()
        }
        return true
      }

      override fun onDestroyActionMode(mode: ActionMode?) {
        if (actionMode === mode || mode == null) {
          isModeClosingOrDestroyed = true
          actionMode = null
          status = TextToolbarStatus.Hidden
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

    if (!view.isAttachedToWindow) {
      hide()
      return
    }

    val currentMode = actionMode
    if (currentMode != null && !isModeClosingOrDestroyed) {
      status = TextToolbarStatus.Shown
      currentMode.invalidate()
      return
    }

    isModeClosingOrDestroyed = false
    status = TextToolbarStatus.Shown
    val started = view.startActionMode(actionModeCallback, ActionMode.TYPE_FLOATING)
    if (started == null) {
      actionMode = null
      isModeClosingOrDestroyed = true
      status = TextToolbarStatus.Hidden
    } else {
      actionMode = started
    }
  }

  override fun hide() {
    status = TextToolbarStatus.Hidden
    val currentMode = actionMode
    val alreadyClosing = isModeClosingOrDestroyed
    actionMode = null
    isModeClosingOrDestroyed = true
    if (currentMode != null && !alreadyClosing && view.isAttachedToWindow) {
      currentMode.finish()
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
    onDispose { toolbar.hide() }
  }
  return toolbar
}
