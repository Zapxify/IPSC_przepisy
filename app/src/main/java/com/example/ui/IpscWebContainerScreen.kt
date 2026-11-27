package com.example.ui

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.R
import com.example.webview.OfflineWebViewClient
import com.example.webview.OfflineWebViewPolicy
import com.example.webview.PdfDocumentItem
import com.example.webview.WebViewPdfInterceptor
import com.example.webview.WebViewThemeInjector

private val FLOATING_ISLAND_CLEARANCE = 84.dp

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
fun IpscAppScreen(
  uiState: IpscUiState,
  snackbarHostState: SnackbarHostState,
  onWebViewCreated: (WebView) -> Unit,
  onPageLoaded: () -> Unit,
  onNavigationStateChanged: (canGoBack: Boolean, currentUrl: String?) -> Unit,
  onOpenPdfUrl: (clickedUrl: String) -> Unit,
  onOpenPdfDocument: (PdfDocumentItem) -> Unit,
  onClosePdfViewer: () -> Unit,
  onExternalBlocked: (Uri?) -> Unit,
  onSelectTab: (AppTab) -> Unit,
  onLightModeChange: (Boolean) -> Unit,
  onKeepScreenOnChange: (Boolean) -> Unit,
  onWebTextZoomChange: (Int) -> Unit,
  onClearPdfCache: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val webContainerDescription = stringResource(R.string.cd_web_container)
  val latestIsLightMode by rememberUpdatedState(uiState.isLightMode)
  var webViewInstance by remember { mutableStateOf<WebView?>(null) }

  // Pressing Back on secondary tabs returns cleanly to the Przepisy (WebView) tab.
  BackHandler(enabled = uiState.activePdfSession == null && uiState.selectedTab != AppTab.RULES) {
    onSelectTab(AppTab.RULES)
  }

  LaunchedEffect(uiState.isLightMode, uiState.isPageLoaded, webViewInstance) {
    val webView = webViewInstance ?: return@LaunchedEffect
    val bgHex =
      if (uiState.isLightMode) OfflineWebViewPolicy.WEBVIEW_LIGHT_BACKGROUND_HEX
      else OfflineWebViewPolicy.WEBVIEW_DARK_BACKGROUND_HEX
    webView.setBackgroundColor(AndroidColor.parseColor(bgHex))
    if (uiState.isPageLoaded) {
      WebViewThemeInjector.applyTheme(webView, uiState.isLightMode)
    }
  }

  LaunchedEffect(uiState.webTextZoom, webViewInstance) {
    val webView = webViewInstance ?: return@LaunchedEffect
    if (webView.settings.textZoom != uiState.webTextZoom) {
      webView.settings.textZoom = uiState.webTextZoom
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
  ) {
    // Keep WebView mounted in the base layer so switching tabs or opening a PDF never loses SPA state.
    val showWebView = uiState.selectedTab == AppTab.RULES && uiState.activePdfSession == null
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .alpha(if (showWebView) 1f else 0f)
    ) {
      AndroidView(
        modifier =
          Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(bottom = FLOATING_ISLAND_CLEARANCE)
            .semantics { contentDescription = webContainerDescription }
            .testTag("ipsc_webview"),
        factory = { context ->
          if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
          }
          WebView(context).apply {
            layoutParams =
              ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              )
            val initialBgHex =
              if (latestIsLightMode) OfflineWebViewPolicy.WEBVIEW_LIGHT_BACKGROUND_HEX
              else OfflineWebViewPolicy.WEBVIEW_DARK_BACKGROUND_HEX
            setBackgroundColor(AndroidColor.parseColor(initialBgHex))
            overScrollMode = View.OVER_SCROLL_NEVER

            settings.apply {
              javaScriptEnabled = true
              domStorageEnabled = true
              allowFileAccess = true
              @Suppress("DEPRECATION")
              allowFileAccessFromFileURLs = false
              @Suppress("DEPRECATION")
              allowUniversalAccessFromFileURLs = false
              setSupportZoom(true)
              builtInZoomControls = true
              displayZoomControls = false
              useWideViewPort = true
              loadWithOverviewMode = true
              textZoom = uiState.webTextZoom
              mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
              cacheMode = WebSettings.LOAD_DEFAULT
            }

            WebViewPdfInterceptor.attachTo(
              webView = this,
              onOpenPdfUrl = onOpenPdfUrl,
              onOpenLocalInMainWebView = { localUrl -> loadUrl(localUrl) },
              onExternalBlocked = onExternalBlocked,
            )

            webViewClient =
              OfflineWebViewClient(
                context = context,
                isLightModeProvider = { latestIsLightMode },
                onPageLoaded = onPageLoaded,
                onNavigationStateChanged = onNavigationStateChanged,
                onOpenPdfUrl = onOpenPdfUrl,
                onExternalBlocked = onExternalBlocked,
              )

            webViewInstance = this
            onWebViewCreated(this)
            loadUrl(OfflineWebViewPolicy.ENTRY_URL)
          }
        },
      )

      AnimatedVisibility(
        visible = !uiState.isPageLoaded,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize(),
      ) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .background(MaterialTheme.colorScheme.background),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
          ) {
            CircularProgressIndicator(
              color = MaterialTheme.colorScheme.primary,
              strokeWidth = 3.dp,
              modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
              text = stringResource(R.string.loading_rules),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    if (uiState.selectedTab == AppTab.PDF_LIBRARY) {
      PdfLibraryScreen(
        documents = uiState.pdfDocuments,
        onOpenDocument = onOpenPdfDocument,
      )
    }

    if (uiState.selectedTab == AppTab.SETTINGS) {
      SettingsScreen(
        isLightMode = uiState.isLightMode,
        keepScreenOn = uiState.keepScreenOn,
        webTextZoom = uiState.webTextZoom,
        storageStats = uiState.storageStats,
        onLightModeChange = onLightModeChange,
        onKeepScreenOnChange = onKeepScreenOnChange,
        onWebTextZoomChange = onWebTextZoomChange,
        onClearPdfCache = onClearPdfCache,
      )
    }

    if (uiState.activePdfSession == null) {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 16.dp, end = 16.dp, bottom = 86.dp),
      ) { data ->
        Snackbar(
          snackbarData = data,
          shape = RoundedCornerShape(14.dp),
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.onSurface,
          actionColor = MaterialTheme.colorScheme.primary,
        )
      }

      FloatingIslandNavBar(
        selectedTab = uiState.selectedTab,
        onSelectTab = onSelectTab,
        modifier = Modifier.align(Alignment.BottomCenter),
      )
    }

    uiState.activePdfSession?.let { pdfSession ->
      PdfViewerScreen(
        session = pdfSession,
        onClose = onClosePdfViewer,
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}
