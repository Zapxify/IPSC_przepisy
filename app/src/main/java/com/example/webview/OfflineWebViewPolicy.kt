package com.example.webview

import android.net.Uri
import java.util.Locale

/**
 * Security and offline routing policy for the local WebView container.
 *
 * Ensures that:
 * - Only assets served from https://appassets.androidplatform.net are loaded inside WebView.
 * - Any external subresource or non-PDF navigation is strictly blocked.
 * - All clicked links containing .pdf (relative or full URL, including #page=X) are intercepted
 *   for offline local PDF viewing via FileProvider.
 */
object OfflineWebViewPolicy {
  const val APP_ASSETS_HOST = "appassets.androidplatform.net"
  const val ENTRY_URL = "https://appassets.androidplatform.net/assets/index.html"
  const val WEBVIEW_DARK_BACKGROUND_HEX = "#0f172a"
  const val WEBVIEW_LIGHT_BACKGROUND_HEX = "#f8fafc"
  const val WEBVIEW_BACKGROUND_HEX = WEBVIEW_DARK_BACKGROUND_HEX

  private val PAGE_FRAGMENT_REGEX = Regex("""(?:^|[&#])page=(\d+)""", RegexOption.IGNORE_CASE)

  sealed interface NavigationDecision {
    data object AllowInWebView : NavigationDecision

    data class OpenPdf(val uri: Uri, val pageNumber: Int?) : NavigationDecision

    data class BlockExternal(val uri: Uri?) : NavigationDecision
  }

  fun isLocalAssetUri(uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    val host = uri.host?.lowercase(Locale.ROOT)
    return scheme == "https" && host == APP_ASSETS_HOST
  }

  fun isAllowedResourceRequest(uri: Uri?): Boolean = isLocalAssetUri(uri)

  fun isPdfUri(uri: Uri?): Boolean {
    if (uri == null) return false
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    if (scheme != null && scheme != "https" && scheme != "http" && scheme != "file") {
      return false
    }
    val beforeHash = uri.toString().substringBefore('#').lowercase(Locale.ROOT)
    return beforeHash.contains(".pdf")
  }

  fun extractPdfPageNumber(uri: Uri?): Int? {
    if (uri == null) return null
    val fragment = uri.fragment
    if (!fragment.isNullOrBlank()) {
      PAGE_FRAGMENT_REGEX.find(fragment)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { page ->
        if (page > 0) return page
      }
    }
    return uri.getQueryParameter("page")?.toIntOrNull()?.takeIf { it > 0 }
  }

  fun evaluateNavigation(uri: Uri?): NavigationDecision {
    return when {
      uri != null && isPdfUri(uri) ->
        NavigationDecision.OpenPdf(uri = uri, pageNumber = extractPdfPageNumber(uri))
      isLocalAssetUri(uri) -> NavigationDecision.AllowInWebView
      else -> NavigationDecision.BlockExternal(uri)
    }
  }

  fun hasActiveHash(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val hashIndex = url.indexOf('#')
    if (hashIndex < 0) return false
    return url.substring(hashIndex + 1).isNotBlank()
  }

  fun stripHash(url: String?): String {
    if (url.isNullOrBlank()) return ENTRY_URL
    val hashIndex = url.indexOf('#')
    return if (hashIndex >= 0) url.substring(0, hashIndex) else url
  }
}
