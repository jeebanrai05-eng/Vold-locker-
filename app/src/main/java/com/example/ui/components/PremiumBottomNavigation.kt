package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.VaultType
import com.example.ui.icons.VaultIcons
import com.example.ui.theme.VaultCyan
import com.example.ui.theme.VaultElectricBlue
import com.example.ui.theme.VaultGlassBorder
import com.example.ui.theme.VaultTextMuted
import com.example.ui.theme.VaultTextPrimary
import com.example.ui.theme.VaultViolet

enum class WorkspaceNavTab(
  val label: String,
  val icon: ImageVector,
  val testTag: String,
) {
  HOME("Home", VaultIcons.Home, "nav_tab_home"),
  NOTES("Notes", VaultIcons.FileText, "nav_tab_notes"),
  VAULT("Vault", VaultIcons.VaultBox, "nav_tab_vault"),
  SECURITY("Security", VaultIcons.ShieldCheck, "nav_tab_security"),
  SETTINGS("Settings", VaultIcons.Settings, "nav_tab_settings"),
}

/**
 * Floating translucent bottom navigation dock with 5 workspace tabs and violet-blue indicator lighting.
 */
@Composable
fun PremiumBottomNavigation(
  selectedTab: WorkspaceNavTab,
  activeVaultType: VaultType?,
  onSelectTab: (WorkspaceNavTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = if (activeVaultType == VaultType.HIDDEN) VaultCyan else VaultViolet
  val secondary = if (activeVaultType == VaultType.HIDDEN) VaultViolet else VaultElectricBlue

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 14.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      color = Color(0xEC101421),
      shape = RoundedCornerShape(28.dp),
      border = BorderStroke(1.dp, VaultGlassBorder.copy(alpha = 0.9f)),
      shadowElevation = 18.dp,
      modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().testTag("premium_bottom_nav"),
    ) {
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.045f), Color.Transparent)
              )
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        WorkspaceNavTab.entries.forEach { tab ->
          val selected = tab == selectedTab
          val interactionSource = remember { MutableInteractionSource() }
          val iconColor by
            animateColorAsState(
              targetValue = if (selected) VaultTextPrimary else VaultTextMuted,
              animationSpec = tween(200, easing = FastOutSlowInEasing),
              label = "navIconColor",
            )
          val textColor by
            animateColorAsState(
              targetValue = if (selected) VaultTextPrimary else VaultTextMuted,
              animationSpec = tween(200, easing = FastOutSlowInEasing),
              label = "navTextColor",
            )

          Box(
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .vaultPressScale(interactionSource, pressedScale = 0.94f)
                .clip(RoundedCornerShape(22.dp))
                .then(
                  if (selected) {
                    Modifier.background(
                      Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.30f), secondary.copy(alpha = 0.24f))
                      )
                    )
                  } else {
                    Modifier
                  }
                )
                .clickable(
                  interactionSource = interactionSource,
                  indication = ripple(color = accent.copy(alpha = 0.2f)),
                  onClick = { onSelectTab(tab) },
                )
                .padding(vertical = 7.dp, horizontal = 2.dp)
                .testTag(tab.testTag),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = iconColor,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  }
}
