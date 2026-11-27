package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.webview.OfflinePdfHandler
import com.example.webview.PdfDiscipline
import com.example.webview.PdfDocumentItem
import com.example.webview.PdfLanguage

private enum class LanguageFilter {
  ALL,
  PL,
  EN,
}

@Composable
fun PdfLibraryScreen(
  documents: List<PdfDocumentItem>,
  onOpenDocument: (PdfDocumentItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var languageFilter by remember { mutableStateOf(LanguageFilter.ALL) }

  val filteredDocs =
    remember(documents, languageFilter) {
      when (languageFilter) {
        LanguageFilter.ALL -> documents
        LanguageFilter.PL -> documents.filter { it.language == PdfLanguage.PL }
        LanguageFilter.EN -> documents.filter { it.language == PdfLanguage.EN }
      }
    }

  val groupedDocs =
    remember(filteredDocs) {
      filteredDocs.groupBy { it.discipline }.entries.sortedBy { it.key.sortOrder }
    }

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
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.pdf_library_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = stringResource(R.string.pdf_library_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      item {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          LanguageFilterChip(
            label = stringResource(R.string.pdf_filter_all),
            selected = languageFilter == LanguageFilter.ALL,
            testTag = "pdf_filter_all",
            onClick = { languageFilter = LanguageFilter.ALL },
          )
          LanguageFilterChip(
            label = stringResource(R.string.pdf_filter_pl),
            selected = languageFilter == LanguageFilter.PL,
            testTag = "pdf_filter_pl",
            onClick = { languageFilter = LanguageFilter.PL },
          )
          LanguageFilterChip(
            label = stringResource(R.string.pdf_filter_en),
            selected = languageFilter == LanguageFilter.EN,
            testTag = "pdf_filter_en",
            onClick = { languageFilter = LanguageFilter.EN },
          )
        }
      }

      if (groupedDocs.isEmpty()) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(28.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(36.dp),
              )
              Text(
                text = stringResource(R.string.pdf_library_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(items = groupedDocs, key = { it.key.name }) { (discipline, docs) ->
          DisciplinePdfCard(
            discipline = discipline,
            documents = docs,
            onOpenDocument = onOpenDocument,
          )
        }
      }
    }
  }
}

@Composable
private fun LanguageFilterChip(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
    colors =
      FilterChipDefaults.filterChipColors(
        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
      ),
    modifier = Modifier.testTag(testTag),
  )
}

@Composable
private fun DisciplinePdfCard(
  discipline: PdfDiscipline,
  documents: List<PdfDocumentItem>,
  onOpenDocument: (PdfDocumentItem) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    tonalElevation = 2.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(vertical = 14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 16.dp),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier
              .size(36.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
          Icon(
            imageVector = Icons.Rounded.GpsFixed,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
          Text(
            text = discipline.displayNamePl,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = discipline.subtitleEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      documents.forEachIndexed { index, doc ->
        if (index > 0) {
          HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .clickable { onOpenDocument(doc) }
              .testTag("pdf_item_${doc.fileName}")
              .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color =
              if (doc.language == PdfLanguage.PL) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = doc.language.code,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color =
                if (doc.language == PdfLanguage.PL) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
          }

          Spacer(modifier = Modifier.width(12.dp))

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = doc.fileName,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text =
                "${doc.language.label} • ${OfflinePdfHandler.formatByteSize(doc.sizeBytes)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Icon(
            imageVector = Icons.Rounded.PictureAsPdf,
            contentDescription = stringResource(R.string.pdf_open_hint),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}
