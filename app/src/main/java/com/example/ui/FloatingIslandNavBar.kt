package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * Floating island bottom navigation bar (RoundedCornerShape(28.dp)) with subtle elevation
 * and three ergonomic tabs: Przepisy, Regulaminy PDF, Ustawienia.
 */
@Composable
fun FloatingIslandNavBar(
  selectedTab: AppTab,
  onSelectTab: (AppTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 16.dp, vertical = 10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
      shadowElevation = 10.dp,
      tonalElevation = 6.dp,
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
      ) {
        IslandNavItem(
          label = stringResource(R.string.nav_rules),
          selectedIcon = Icons.Filled.MenuBook,
          unselectedIcon = Icons.Outlined.MenuBook,
          isSelected = selectedTab == AppTab.RULES,
          testTag = "nav_tab_rules",
          onClick = { onSelectTab(AppTab.RULES) },
          modifier = Modifier.weight(1f),
        )
        IslandNavItem(
          label = stringResource(R.string.nav_pdfs),
          selectedIcon = Icons.Filled.PictureAsPdf,
          unselectedIcon = Icons.Outlined.PictureAsPdf,
          isSelected = selectedTab == AppTab.PDF_LIBRARY,
          testTag = "nav_tab_pdfs",
          onClick = { onSelectTab(AppTab.PDF_LIBRARY) },
          modifier = Modifier.weight(1f),
        )
        IslandNavItem(
          label = stringResource(R.string.nav_settings),
          selectedIcon = Icons.Filled.Settings,
          unselectedIcon = Icons.Outlined.Settings,
          isSelected = selectedTab == AppTab.SETTINGS,
          testTag = "nav_tab_settings",
          onClick = { onSelectTab(AppTab.SETTINGS) },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun IslandNavItem(
  label: String,
  selectedIcon: ImageVector,
  unselectedIcon: ImageVector,
  isSelected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val pillColor by
    animateColorAsState(
      targetValue =
        if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "navPillColor",
    )
  val contentColor by
    animateColorAsState(
      targetValue =
        if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
        else MaterialTheme.colorScheme.onSurfaceVariant,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "navContentColor",
    )
  val interactionSource = remember { MutableInteractionSource() }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(52.dp)
        .clip(RoundedCornerShape(22.dp))
        .background(pillColor)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(bounded = true),
          role = Role.Tab,
          onClick = {
            if (!isSelected) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
          },
        )
        .semantics { selected = isSelected }
        .testTag(testTag)
        .padding(horizontal = 6.dp, vertical = 4.dp),
  ) {
    Icon(
      imageVector = if (isSelected) selectedIcon else unselectedIcon,
      contentDescription = null,
      tint = contentColor,
      modifier = Modifier.size(22.dp),
    )
    Text(
      text = label,
      color = contentColor,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
