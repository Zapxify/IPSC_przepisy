package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.ui.IpscAppScreen
import com.example.ui.IpscOfflineViewModel
import com.example.ui.UiFeedbackEvent
import com.example.ui.theme.IpscOfflineTheme
import com.example.webview.OfflineWebViewPolicy
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val viewModel: IpscOfflineViewModel by viewModels()
  private var webViewRef: WebView? = null

  @Volatile private var lastPdfUrlOpened: String? = null
  @Volatile private var lastPdfOpenTimestampMs: Long = 0L

  private val webBackCallback =
    object : OnBackPressedCallback(false) {
      override fun handleOnBackPressed() {
        val webView = webViewRef
        if (webView == null) {
          isEnabled = false
          onBackPressedDispatcher.onBackPressed()
          return
        }

        when {
          webView.canGoBack() -> {
            webView.goBack()
          }
          OfflineWebViewPolicy.hasActiveHash(webView.url) -> {
            val baseUrl = OfflineWebViewPolicy.stripHash(webView.url)
            webView.evaluateJavascript(
              "(function(){ window.history.replaceState(null, '', window.location.pathname + window.location.search); window.dispatchEvent(new HashChangeEvent('hashchange')); })();",
              null,
            )
            viewModel.onNavigationStateChanged(canGoBack = webView.canGoBack(), currentUrl = baseUrl)
          }
          else -> {
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
          }
        }
      }
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    applySystemChromeTheme(isLightMode = viewModel.uiState.value.isLightMode)
    onBackPressedDispatcher.addCallback(this, webBackCallback)

    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        viewModel.uiState.collect { state ->
          updateKeepScreenOnFlag(state.keepScreenOn)
          applySystemChromeTheme(state.isLightMode)
          webBackCallback.isEnabled = state.shouldInterceptWebBack
        }
      }
    }

    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      IpscOfflineTheme(isLightMode = uiState.isLightMode) {
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(viewModel) {
          viewModel.feedbackEvents.collect { event ->
            when (event) {
              is UiFeedbackEvent.LocalPdfMissing -> {
                val missingMsg = getString(R.string.toast_missing_local_pdf, event.fileName)
                Toast.makeText(this@MainActivity, missingMsg, Toast.LENGTH_LONG).show()
              }
              UiFeedbackEvent.ExternalBlocked -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                  message = getString(R.string.msg_external_blocked),
                  duration = SnackbarDuration.Short,
                )
              }
              UiFeedbackEvent.CacheCleared -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                  message = getString(R.string.settings_cache_cleared),
                  duration = SnackbarDuration.Short,
                )
              }
            }
          }
        }

        IpscAppScreen(
          uiState = uiState,
          snackbarHostState = snackbarHostState,
          onWebViewCreated = { createdWebView -> webViewRef = createdWebView },
          onPageLoaded = viewModel::onPageLoaded,
          onNavigationStateChanged = viewModel::onNavigationStateChanged,
          onOpenPdfUrl = ::openLocalPdf,
          onOpenPdfDocument = viewModel::openPdfDocument,
          onClosePdfViewer = viewModel::closePdfViewer,
          onExternalBlocked = { viewModel.onExternalRequestBlocked() },
          onSelectTab = viewModel::selectTab,
          onLightModeChange = viewModel::setLightMode,
          onKeepScreenOnChange = viewModel::setKeepScreenOn,
          onWebTextZoomChange = viewModel::setWebTextZoom,
          onClearPdfCache = viewModel::clearPdfCache,
        )
      }
    }
  }

  /**
   * Opens a clicked local PDF URL (e.g. https://appassets.androidplatform.net/assets/pdf/pistolet-pl.pdf#page=7)
   * directly inside the built-in PdfRenderer viewer without launching external apps.
   */
  fun openLocalPdf(clickedUrl: String) {
    val now = SystemClock.elapsedRealtime()
    if (clickedUrl == lastPdfUrlOpened && (now - lastPdfOpenTimestampMs) < PDF_CLICK_DEBOUNCE_MS) {
      return
    }
    lastPdfUrlOpened = clickedUrl
    lastPdfOpenTimestampMs = now
    viewModel.openPdfFromUrl(clickedUrl)
  }

  private fun applySystemChromeTheme(isLightMode: Boolean) {
    val barStyle =
      if (isLightMode) {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
      } else {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
      }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    val bgHex =
      if (isLightMode) OfflineWebViewPolicy.WEBVIEW_LIGHT_BACKGROUND_HEX
      else OfflineWebViewPolicy.WEBVIEW_DARK_BACKGROUND_HEX
    window.decorView.setBackgroundColor(AndroidColor.parseColor(bgHex))
  }

  private fun updateKeepScreenOnFlag(keepScreenOn: Boolean) {
    if (keepScreenOn) {
      window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  override fun onDestroy() {
    webViewRef?.apply {
      stopLoading()
      destroy()
    }
    webViewRef = null
    super.onDestroy()
  }

  private companion object {
    const val PDF_CLICK_DEBOUNCE_MS = 450L
  }
}
