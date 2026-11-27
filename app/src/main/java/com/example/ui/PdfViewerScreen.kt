package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.webview.OfflinePdfHandler
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Full-screen in-app PDF viewer built directly on android.graphics.pdf.PdfRenderer
 * and ParcelFileDescriptor. Renders pages at 2x screen width for sharp small print,
 * jumps immediately to #page=X (0-based index = X - 1), supports pinch-to-zoom + panning,
 * quick jump-to-page dialog, and native BackHandler navigation back to the exact SPA state.
 */
@Composable
fun PdfViewerScreen(
  session: ActivePdfSession,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var loadState by remember(session.fileName) { mutableStateOf<PdfDocumentLoadState>(PdfDocumentLoadState.Loading) }
  var showJumpDialog by remember(session.fileName) { mutableStateOf(false) }

  BackHandler(enabled = true) {
    if (showJumpDialog) {
      showJumpDialog = false
    } else {
      onClose()
    }
  }

  LaunchedEffect(session.fileName) {
    loadState = PdfDocumentLoadState.Loading
    val engine =
      withContext(Dispatchers.IO) {
        PdfRendererEngine.open(context = context, fileName = session.fileName)
      }
    loadState =
      if (engine != null && engine.pageCount > 0) {
        PdfDocumentLoadState.Ready(engine)
      } else {
        engine?.closeAsync()
        PdfDocumentLoadState.Error(session.fileName)
      }
  }

  DisposableEffect(session.fileName) {
    onDispose {
      (loadState as? PdfDocumentLoadState.Ready)?.engine?.closeAsync()
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.background,
    modifier = modifier.fillMaxSize().testTag("pdf_viewer_screen"),
  ) {
    when (val state = loadState) {
      PdfDocumentLoadState.Loading -> {
        Column(modifier = Modifier.fillMaxSize()) {
          PdfViewerTopBar(
            title = session.displayTitle,
            fileName = session.fileName,
            currentPage = null,
            pageCount = null,
            zoomScale = 1f,
            onClose = onClose,
            onPageCounterClick = {},
            onResetZoom = {},
          )
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              Spacer(modifier = Modifier.height(14.dp))
              Text(
                text = stringResource(R.string.pdf_loading_document),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      is PdfDocumentLoadState.Error -> {
        Column(modifier = Modifier.fillMaxSize()) {
          PdfViewerTopBar(
            title = session.displayTitle,
            fileName = session.fileName,
            currentPage = null,
            pageCount = null,
            zoomScale = 1f,
            onClose = onClose,
            onPageCounterClick = {},
            onResetZoom = {},
          )
          Box(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text = stringResource(R.string.pdf_error_open, state.fileName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              TextButton(onClick = onClose) {
                Text(text = stringResource(R.string.cd_close_pdf))
              }
            }
          }
        }
      }

      is PdfDocumentLoadState.Ready -> {
        PdfViewerReadyContent(
          session = session,
          engine = state.engine,
          showJumpDialog = showJumpDialog,
          onShowJumpDialogChange = { showJumpDialog = it },
          onClose = onClose,
        )
      }
    }
  }
}

@Composable
private fun PdfViewerReadyContent(
  session: ActivePdfSession,
  engine: PdfRendererEngine,
  showJumpDialog: Boolean,
  onShowJumpDialogChange: (Boolean) -> Unit,
  onClose: () -> Unit,
) {
  val initialIndex =
    remember(session.fileName, session.initialPage, engine.pageCount) {
      OfflinePdfHandler.toZeroBasedPageIndex(
        pageNumber = session.initialPage,
        pageCount = engine.pageCount,
      )
    }

  val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
  val coroutineScope = rememberCoroutineScope()

  var zoomScale by remember(session.fileName) { mutableFloatStateOf(1f) }
  var offsetX by remember(session.fileName) { mutableFloatStateOf(0f) }

  // Jump immediately if initialPage changes on an already-open document.
  LaunchedEffect(session.initialPage, engine.pageCount) {
    val targetIndex = OfflinePdfHandler.toZeroBasedPageIndex(session.initialPage, engine.pageCount)
    zoomScale = 1f
    offsetX = 0f
    listState.scrollToItem(targetIndex)
  }

  val currentVisiblePage by
    remember(listState, engine.pageCount) {
      derivedStateOf {
        val layoutInfo = listState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        if (visibleItems.isEmpty()) {
          (listState.firstVisibleItemIndex + 1).coerceIn(1, engine.pageCount)
        } else {
          val viewportCenter =
            (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
          val centeredItem =
            visibleItems.minByOrNull { item ->
              kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
            }
          ((centeredItem?.index ?: listState.firstVisibleItemIndex) + 1)
            .coerceIn(1, engine.pageCount)
        }
      }
    }

  Column(modifier = Modifier.fillMaxSize()) {
    PdfViewerTopBar(
      title = session.displayTitle,
      fileName = session.fileName,
      currentPage = currentVisiblePage,
      pageCount = engine.pageCount,
      zoomScale = zoomScale,
      onClose = onClose,
      onPageCounterClick = { onShowJumpDialogChange(true) },
      onResetZoom = {
        zoomScale = 1f
        offsetX = 0f
      },
    )

    BoxWithConstraints(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .background(MaterialTheme.colorScheme.background)
          .clipToBounds()
    ) {
      val density = LocalDensity.current
      val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
      // Render at 2x screen width for razor-sharp small rulebook print (capped safely against OOM).
      val renderTargetWidthPx =
        remember(containerWidthPx) { (containerWidthPx * 2f).toInt().coerceIn(1080, 2200) }

      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .pointerInput(containerWidthPx) {
              detectTapGestures(
                onDoubleTap = {
                  if (zoomScale > 1.15f) {
                    zoomScale = 1f
                    offsetX = 0f
                  } else {
                    zoomScale = 2.2f
                    offsetX = 0f
                  }
                }
              )
            }
            .pointerInput(containerWidthPx, listState) {
              awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                do {
                  val event = awaitPointerEvent()
                  val pressedCount = event.changes.count { it.pressed }
                  if (pressedCount >= 2) {
                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()
                    val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                    val maxPanX = ((containerWidthPx * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                    zoomScale = nextScale
                    offsetX =
                      if (nextScale <= 1.01f) 0f
                      else (offsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                    if (panChange.y != 0f) {
                      listState.dispatchRawDelta(-panChange.y / nextScale)
                    }
                    event.changes.forEach { it.consume() }
                  } else if (pressedCount == 1 && zoomScale > 1.02f) {
                    val panChange = event.calculatePan()
                    if (panChange.x != 0f || panChange.y != 0f) {
                      val maxPanX =
                        ((containerWidthPx * (zoomScale - 1f)) / 2f).coerceAtLeast(0f)
                      offsetX = (offsetX + panChange.x).coerceIn(-maxPanX, maxPanX)
                      listState.dispatchRawDelta(-panChange.y / zoomScale)
                      event.changes.forEach { it.consume() }
                    }
                  }
                } while (event.changes.any { it.pressed })
              }
            }
      ) {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          modifier =
            Modifier
              .fillMaxSize()
              .windowInsetsPadding(WindowInsets.navigationBars)
              .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = offsetX
              }
              .testTag("pdf_pages_list"),
        ) {
          items(count = engine.pageCount, key = { index -> "${session.fileName}_$index" }) { index ->
            PdfPageCard(
              engine = engine,
              pageIndex = index,
              pageCount = engine.pageCount,
              documentTitle = session.displayTitle,
              targetWidthPx = renderTargetWidthPx,
            )
          }
        }
      }
    }
  }

  if (showJumpDialog) {
    JumpToPageDialog(
      currentPage = currentVisiblePage,
      pageCount = engine.pageCount,
      onDismiss = { onShowJumpDialogChange(false) },
      onJump = { targetPage ->
        onShowJumpDialogChange(false)
        zoomScale = 1f
        offsetX = 0f
        val index = OfflinePdfHandler.toZeroBasedPageIndex(targetPage, engine.pageCount)
        coroutineScope.launch { listState.scrollToItem(index) }
      },
    )
  }
}

@Composable
private fun PdfViewerTopBar(
  title: String,
  fileName: String,
  currentPage: Int?,
  pageCount: Int?,
  zoomScale: Float,
  onClose: () -> Unit,
  onPageCounterClick: () -> Unit,
  onResetZoom: () -> Unit,
) {
  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    tonalElevation = 4.dp,
    shadowElevation = 4.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier =
        Modifier
          .fillMaxWidth()
          .windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
          )
          .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
      IconButton(
        onClick = onClose,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("pdf_close_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = stringResource(R.string.cd_close_pdf),
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }

      Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = fileName,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (zoomScale > 1.05f) {
        IconButton(
          onClick = onResetZoom,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("pdf_reset_zoom_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.ZoomOutMap,
            contentDescription = stringResource(R.string.cd_reset_zoom),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      if (currentPage != null && pageCount != null) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
          modifier =
            Modifier
              .padding(end = 6.dp)
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onPageCounterClick)
              .testTag("pdf_page_counter_button"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = stringResource(R.string.pdf_page_counter, currentPage, pageCount),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PdfPageCard(
  engine: PdfRendererEngine,
  pageIndex: Int,
  pageCount: Int,
  documentTitle: String,
  targetWidthPx: Int,
) {
  var renderedBitmap by remember(engine, pageIndex, targetWidthPx) {
    mutableStateOf(engine.getCachedBitmap(pageIndex))
  }
  var aspectRatio by remember(engine, pageIndex) {
    mutableFloatStateOf(engine.getAspectRatio(pageIndex))
  }

  LaunchedEffect(engine, pageIndex, targetWidthPx) {
    if (renderedBitmap == null) {
      val result = engine.renderPage(pageIndex = pageIndex, targetWidthPx = targetWidthPx)
      if (result != null) {
        aspectRatio = result.aspectRatio
        renderedBitmap = result.bitmap
      }
    }
  }

  Surface(
    shape = RoundedCornerShape(10.dp),
    color = Color.White,
    shadowElevation = 3.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
    modifier = Modifier.fillMaxWidth().aspectRatio(aspectRatio.coerceIn(0.45f, 2.2f)),
  ) {
    val bmp = renderedBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp.asImageBitmap(),
        contentDescription =
          stringResource(R.string.pdf_page_content_desc, pageIndex + 1, pageCount, documentTitle),
        contentScale = ContentScale.FillBounds,
        modifier = Modifier.fillMaxSize(),
      )
    } else {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize().background(Color.White),
      ) {
        CircularProgressIndicator(
          color = MaterialTheme.colorScheme.primary,
          strokeWidth = 2.5.dp,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

@Composable
private fun JumpToPageDialog(
  currentPage: Int,
  pageCount: Int,
  onDismiss: () -> Unit,
  onJump: (Int) -> Unit,
) {
  var inputText by remember(currentPage) { mutableStateOf(currentPage.toString()) }
  val parsedPage = inputText.trim().toIntOrNull()
  val isValid = parsedPage != null && parsedPage in 1..pageCount

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(text = stringResource(R.string.pdf_jump_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { next ->
            if (next.length <= 5 && next.all { it.isDigit() }) {
              inputText = next
            }
          },
          label = { Text(text = stringResource(R.string.pdf_jump_dialog_label, pageCount)) },
          singleLine = true,
          keyboardOptions =
            KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
          keyboardActions =
            KeyboardActions(
              onGo = {
                if (isValid && parsedPage != null) {
                  onJump(parsedPage)
                }
              }
            ),
          modifier = Modifier.fillMaxWidth().testTag("pdf_jump_page_input"),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          TextButton(
            onClick = { onJump(1) },
            modifier = Modifier.weight(1f).testTag("pdf_jump_first_button"),
          ) {
            Text(text = stringResource(R.string.pdf_jump_first))
          }
          TextButton(
            onClick = { onJump(pageCount) },
            modifier = Modifier.weight(1f).testTag("pdf_jump_last_button"),
          ) {
            Text(text = "${stringResource(R.string.pdf_jump_last)} ($pageCount)")
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        enabled = isValid,
        onClick = { parsedPage?.let(onJump) },
        modifier = Modifier.testTag("pdf_jump_confirm_button"),
      ) {
        Text(text = stringResource(R.string.pdf_jump_dialog_confirm))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.pdf_jump_dialog_cancel))
      }
    },
  )
}

private sealed interface PdfDocumentLoadState {
  data object Loading : PdfDocumentLoadState

  data class Ready(val engine: PdfRendererEngine) : PdfDocumentLoadState

  data class Error(val fileName: String) : PdfDocumentLoadState
}

private data class RenderedPage(
  val bitmap: Bitmap,
  val aspectRatio: Float,
)

/**
 * Thread-safe wrapper around android.graphics.pdf.PdfRenderer + ParcelFileDescriptor with
 * Mutex-serialized high-resolution page rendering and bounded LruCache memory protection.
 */
private class PdfRendererEngine private constructor(
  private val fileDescriptor: ParcelFileDescriptor,
  private val renderer: PdfRenderer,
) {
  val pageCount: Int = renderer.pageCount

  private val mutex = Mutex()
  @Volatile private var isClosed = false
  private val aspectRatios = ConcurrentHashMap<Int, Float>()

  // Cap bitmap cache around 36 MB so multi-page high-DPI rulebooks stay smooth and OOM-safe.
  private val bitmapCache =
    object : LruCache<Int, Bitmap>(36 * 1024) {
      override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

  fun getCachedBitmap(pageIndex: Int): Bitmap? = bitmapCache.get(pageIndex)

  fun getAspectRatio(pageIndex: Int): Float = aspectRatios[pageIndex] ?: DEFAULT_A4_ASPECT_RATIO

  suspend fun renderPage(pageIndex: Int, targetWidthPx: Int): RenderedPage? {
    if (isClosed || pageIndex !in 0 until pageCount) return null
    bitmapCache.get(pageIndex)?.let { cached ->
      return RenderedPage(cached, getAspectRatio(pageIndex))
    }

    return withContext(Dispatchers.IO) {
      mutex.withLock {
        if (isClosed || pageIndex !in 0 until pageCount) return@withLock null
        bitmapCache.get(pageIndex)?.let { cached ->
          return@withLock RenderedPage(cached, getAspectRatio(pageIndex))
        }

        try {
          renderer.openPage(pageIndex).use { page ->
            val rawWidth = page.width.coerceAtLeast(1)
            val rawHeight = page.height.coerceAtLeast(1)
            val ratio = rawWidth.toFloat() / rawHeight.toFloat()
            aspectRatios[pageIndex] = ratio

            val widthPx = targetWidthPx.coerceIn(720, 2200)
            val heightPx = (widthPx / ratio).toInt().coerceIn(720, 3400)

            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawColor(AndroidColor.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

            bitmapCache.put(pageIndex, bitmap)
            RenderedPage(bitmap = bitmap, aspectRatio = ratio)
          }
        } catch (_: Throwable) {
          null
        }
      }
    }
  }

  fun closeAsync() {
    if (isClosed) return
    isClosed = true
    cleanupScope.launch {
      mutex.withLock {
        bitmapCache.evictAll()
        runCatching { renderer.close() }
        runCatching { fileDescriptor.close() }
      }
    }
  }

  companion object {
    private const val DEFAULT_A4_ASPECT_RATIO = 0.707f
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun open(context: Context, fileName: String): PdfRendererEngine? {
      val cachedFile: File =
        OfflinePdfHandler.preparePdfFileForRenderer(context = context, fileName = fileName)
          ?: return null
      return try {
        val pfd = ParcelFileDescriptor.open(cachedFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        PdfRendererEngine(fileDescriptor = pfd, renderer = renderer)
      } catch (_: Throwable) {
        null
      }
    }
  }
}
