package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppPreferencesRepository
import com.example.webview.OfflinePdfHandler
import com.example.webview.OfflineStorageStats
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  isLightMode: Boolean,
  keepScreenOn: Boolean,
  webTextZoom: Int,
  storageStats: OfflineStorageStats,
  onLightModeChange: (Boolean) -> Unit,
  onKeepScreenOnChange: (Boolean) -> Unit,
  onWebTextZoomChange: (Int) -> Unit,
  onClearPdfCache: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    contentAlignment = Alignment.TopCenter,
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .windowInsetsPadding(
          WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        ),
  ) {
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.settings_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        SettingsSectionTitle(text = stringResource(R.string.settings_section_display))
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            SettingsToggleRow(
              icon = if (isLightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
              title = stringResource(R.string.settings_light_mode_title),
              description = stringResource(R.string.settings_light_mode_desc),
              checked = isLightMode,
              testTag = "settings_light_mode_switch",
              onCheckedChange = onLightModeChange,
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
              modifier = Modifier.padding(vertical = 14.dp),
            )

            SettingsToggleRow(
              icon = Icons.Rounded.Lightbulb,
              title = stringResource(R.string.settings_keep_screen_on_title),
              description = stringResource(R.string.settings_keep_screen_on_desc),
              checked = keepScreenOn,
              testTag = "settings_keep_screen_on_switch",
              onCheckedChange = onKeepScreenOnChange,
            )

            HorizontalDivider(
              color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
              modifier = Modifier.padding(vertical = 14.dp),
            )

            Column {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                SettingsIconBadge(icon = Icons.Rounded.FormatSize)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(R.string.settings_text_zoom_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = stringResource(R.string.settings_text_zoom_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                  Text(
                    text = "$webTextZoom%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  )
                }
              }

              Spacer(modifier = Modifier.height(8.dp))

              Slider(
                value = webTextZoom.toFloat(),
                onValueChange = { raw ->
                  val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(
                    AppPreferencesRepository.MIN_TEXT_ZOOM,
                    AppPreferencesRepository.MAX_TEXT_ZOOM,
                  )
                  onWebTextZoomChange(snapped)
                },
                valueRange =
                  AppPreferencesRepository.MIN_TEXT_ZOOM.toFloat()..
                    AppPreferencesRepository.MAX_TEXT_ZOOM.toFloat(),
                steps = 13,
                modifier = Modifier.fillMaxWidth().testTag("settings_text_zoom_slider"),
              )

              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "${AppPreferencesRepository.MIN_TEXT_ZOOM}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (webTextZoom != AppPreferencesRepository.DEFAULT_TEXT_ZOOM) {
                  TextButton(
                    onClick = { onWebTextZoomChange(AppPreferencesRepository.DEFAULT_TEXT_ZOOM) },
                    modifier = Modifier.testTag("settings_text_zoom_reset"),
                  ) {
                    Text(text = stringResource(R.string.settings_text_zoom_reset))
                  }
                }
                Text(
                  text = "${AppPreferencesRepository.MAX_TEXT_ZOOM}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item {
        SettingsSectionTitle(text = stringResource(R.string.settings_section_storage))
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              SettingsIconBadge(icon = Icons.Rounded.Storage)
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(R.string.settings_storage_total),
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = OfflinePdfHandler.formatByteSize(storageStats.totalBytes),
                  style = MaterialTheme.typography.headlineSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            StorageMetricRow(
              label = stringResource(R.string.settings_storage_pdfs, storageStats.pdfAssetCount),
              value = OfflinePdfHandler.formatByteSize(storageStats.pdfAssetsBytes),
            )
            StorageMetricRow(
              label = stringResource(R.string.settings_storage_web),
              value = OfflinePdfHandler.formatByteSize(storageStats.webAssetsBytes),
            )
            StorageMetricRow(
              label = stringResource(R.string.settings_storage_cache),
              value = OfflinePdfHandler.formatByteSize(storageStats.pdfCacheBytes),
            )

            if (storageStats.pdfCacheBytes > 0L) {
              OutlinedButton(
                onClick = onClearPdfCache,
                modifier = Modifier.fillMaxWidth().testTag("settings_clear_cache_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.DeleteSweep,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.settings_clear_cache))
              }
            }

            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.background,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.OfflineBolt,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.settings_offline_badge),
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSectionTitle(text: String) {
  Text(
    text = text.uppercase(),
    style = MaterialTheme.typography.labelMedium,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
  Box(
    contentAlignment = Alignment.Center,
    modifier =
      Modifier
        .size(40.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(MaterialTheme.colorScheme.primaryContainer),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onPrimaryContainer,
      modifier = Modifier.size(21.dp),
    )
  }
}

@Composable
private fun SettingsToggleRow(
  icon: ImageVector,
  title: String,
  description: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    SettingsIconBadge(icon = icon)
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun StorageMetricRow(label: String, value: String) {
  Row(
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
      text = value,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
