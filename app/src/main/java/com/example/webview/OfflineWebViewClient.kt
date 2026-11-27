package com.example.webview

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import java.io.ByteArrayInputStream

/**
 * WebViewClient serving local assets from app/src/main/assets/ via WebViewAssetLoader
 * under https://appassets.androidplatform.net/assets/ while blocking all outgoing traffic,
 * intercepting all .pdf links, and injecting theme + PDF click interceptor scripts on page finish.
 */
class OfflineWebViewClient(
  context: Context,
  private val isLightModeProvider: () -> Boolean,
  private val onPageLoaded: () -> Unit,
  private val onNavigationStateChanged: (canGoBack: Boolean, currentUrl: String?) -> Unit,
  private val onOpenPdfUrl: (clickedUrl: String) -> Unit,
  private val onExternalBlocked: (Uri?) -> Unit,
) : WebViewClientCompat() {

  private val assetLoader: WebViewAssetLoader =
    WebViewAssetLoader.Builder()
      .setDomain(OfflineWebViewPolicy.APP_ASSETS_HOST)
      .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context.applicationContext))
      .build()

  override fun shouldInterceptRequest(
    view: WebView,
    request: WebResourceRequest,
  ): WebResourceResponse? {
    val uri = request.url
    if (request.isForMainFrame && OfflineWebViewPolicy.isPdfUri(uri)) {
      view.post { onOpenPdfUrl(uri.toString()) }
      return createNoContentResponse()
    }
    if (OfflineWebViewPolicy.isAllowedResourceRequest(uri)) {
      return assetLoader.shouldInterceptRequest(uri)
        ?: createNotFoundResponse()
    }
    return createBlockedResponse()
  }

  override fun shouldOverrideUrlLoading(
    view: WebView,
    request: WebResourceRequest,
  ): Boolean {
    return when (val decision = OfflineWebViewPolicy.evaluateNavigation(request.url)) {
      OfflineWebViewPolicy.NavigationDecision.AllowInWebView -> false
      is OfflineWebViewPolicy.NavigationDecision.OpenPdf -> {
        onOpenPdfUrl(decision.uri.toString())
        true
      }
      is OfflineWebViewPolicy.NavigationDecision.BlockExternal -> {
        onExternalBlocked(decision.uri)
        true
      }
    }
  }

  override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
    super.doUpdateVisitedHistory(view, url, isReload)
    onNavigationStateChanged(view?.canGoBack() == true, url)
  }

  override fun onPageFinished(view: WebView?, url: String?) {
    super.onPageFinished(view, url)
    WebViewThemeInjector.applyTheme(view, isLightModeProvider())
    WebViewPdfInterceptor.inject(view)
    onPageLoaded()
    onNavigationStateChanged(view?.canGoBack() == true, url)
  }

  private fun createNoContentResponse(): WebResourceResponse =
    WebResourceResponse(
      "text/plain",
      "UTF-8",
      204,
      "No Content",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )

  private fun createBlockedResponse(): WebResourceResponse =
    WebResourceResponse(
      "text/plain",
      "UTF-8",
      403,
      "Blocked Offline",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )

  private fun createNotFoundResponse(): WebResourceResponse =
    WebResourceResponse(
      "text/plain",
      "UTF-8",
      404,
      "Asset Not Found",
      emptyMap(),
      ByteArrayInputStream(ByteArray(0)),
    )
}
