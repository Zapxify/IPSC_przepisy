package com.example.webview

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Message
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Multi-layer PDF link interceptor for Android WebView serving local assets under
 * https://appassets.androidplatform.net/assets/.
 *
 * Captures ALL .pdf link clicks regardless of how the page opens them:
 * 1) Capture-phase JS click listener (`capture = true`) + `window.open` wrapper injected in
 *    `onPageFinished`, forwarding `a.href` through `@JavascriptInterface`.
 * 2) `WebChromeClient.onCreateWindow` for `target="_blank"` links (handling both `hitTestResult`
 *    fast-path and temporary transport `WebView` across `shouldOverrideUrlLoading`,
 *    `shouldInterceptRequest`, and `onPageStarted`).
 * 3) `DownloadListener` fallback for any `.pdf` / `application/pdf` navigation that slips through.
 * 4) `OfflineWebViewClient.shouldOverrideUrlLoading` (and main-frame `shouldInterceptRequest`).
 */
object WebViewPdfInterceptor {
  const val JS_BRIDGE_NAME = "AndroidPdfBridge"

  @SuppressLint("JavascriptInterface")
  fun attachTo(
    webView: WebView,
    onOpenPdfUrl: (String) -> Unit,
    onOpenLocalInMainWebView: (String) -> Unit,
    onExternalBlocked: (Uri?) -> Unit,
  ) {
    webView.settings.apply {
      setSupportMultipleWindows(true)
      javaScriptCanOpenWindowsAutomatically = false
    }

    webView.addJavascriptInterface(
      PdfJavascriptBridge(onOpenPdfUrl = onOpenPdfUrl),
      JS_BRIDGE_NAME,
    )

    webView.webChromeClient =
      OfflineWebChromeClient(
        onOpenPdfUrl = onOpenPdfUrl,
        onOpenLocalInMainWebView = onOpenLocalInMainWebView,
        onExternalBlocked = onExternalBlocked,
      )

    webView.setDownloadListener { url, _, _, mimetype, _ ->
      val isPdf =
        (!url.isNullOrBlank() && OfflineWebViewPolicy.isPdfUri(Uri.parse(url))) ||
          mimetype.equals("application/pdf", ignoreCase = true)
      if (isPdf && !url.isNullOrBlank()) {
        onOpenPdfUrl(url)
      }
    }
  }

  fun buildClickInterceptorScript(): String =
    """
      (function() {
        if (window.__ipscPdfClickInterceptorInstalled) return;
        window.__ipscPdfClickInterceptorInstalled = true;

        function isPdfLink(url) {
          if (!url) return false;
          var beforeHash = String(url).split('#')[0].split('?')[0].toLowerCase();
          return beforeHash.indexOf('.pdf') !== -1;
        }

        function resolveUrl(rawUrl) {
          try {
            return new URL(rawUrl, window.location.href).href;
          } catch (_) {
            return String(rawUrl);
          }
        }

        function forwardPdfToAndroid(url) {
          if (window.$JS_BRIDGE_NAME && typeof window.$JS_BRIDGE_NAME.openPdf === 'function') {
            window.$JS_BRIDGE_NAME.openPdf(resolveUrl(url));
            return true;
          }
          return false;
        }

        document.addEventListener('click', function(event) {
          var target = event.target;
          if (target && target.nodeType !== 1) {
            target = target.parentElement;
          }
          if (!target || !target.closest) return;
          var anchor = target.closest('a[href]');
          if (!anchor) return;
          var rawHref = anchor.getAttribute('href') || '';
          var resolvedHref = anchor.href || rawHref;
          if (isPdfLink(resolvedHref) || isPdfLink(rawHref)) {
            event.preventDefault();
            event.stopPropagation();
            forwardPdfToAndroid(resolvedHref || rawHref);
          }
        }, true);

        var nativeOpen = window.open;
        window.open = function(url, target, features) {
          if (url && isPdfLink(url) && forwardPdfToAndroid(url)) {
            return null;
          }
          return nativeOpen ? nativeOpen.call(window, url, target, features) : null;
        };
      })();
    """.trimIndent()

  fun inject(webView: WebView?) {
    webView?.evaluateJavascript(buildClickInterceptorScript(), null)
  }
}

class PdfJavascriptBridge(
  private val onOpenPdfUrl: (String) -> Unit,
) {
  @JavascriptInterface
  fun openPdf(clickedUrl: String?) {
    if (!clickedUrl.isNullOrBlank()) {
      onOpenPdfUrl(clickedUrl)
    }
  }
}

class OfflineWebChromeClient(
  private val onOpenPdfUrl: (String) -> Unit,
  private val onOpenLocalInMainWebView: (String) -> Unit,
  private val onExternalBlocked: (Uri?) -> Unit,
) : WebChromeClient() {

  override fun onCreateWindow(
    view: WebView?,
    isDialog: Boolean,
    isUserGesture: Boolean,
    resultMsg: Message?,
  ): Boolean {
    val parentWebView = view ?: return false

    // Fast path: capture direct <a target="_blank" href="...pdf#page=X"> taps immediately.
    val hitExtra = parentWebView.hitTestResult?.extra
    if (!hitExtra.isNullOrBlank() && OfflineWebViewPolicy.isPdfUri(Uri.parse(hitExtra))) {
      onOpenPdfUrl(hitExtra)
      return false
    }

    // General path: capture target="_blank" / window.open() URLs via a temporary transport WebView.
    val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
    val handled = AtomicBoolean(false)

    val tempWebView =
      WebView(parentWebView.context).apply {
        webViewClient =
          object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
              tempView: WebView?,
              request: WebResourceRequest?,
            ): Boolean {
              dispatchOnce(request?.url, tempView)
              return true
            }

            @Deprecated("Required for API fallback compatibility")
            override fun shouldOverrideUrlLoading(tempView: WebView?, url: String?): Boolean {
              dispatchOnce(url?.let { Uri.parse(it) }, tempView)
              return true
            }

            override fun shouldInterceptRequest(
              tempView: WebView?,
              request: WebResourceRequest?,
            ): WebResourceResponse {
              val uri = request?.url
              if (uri != null) {
                parentWebView.post { dispatchOnce(uri, tempView) }
              }
              return WebResourceResponse(
                "text/plain",
                "UTF-8",
                204,
                "No Content",
                emptyMap(),
                ByteArrayInputStream(ByteArray(0)),
              )
            }

            override fun onPageStarted(
              tempView: WebView?,
              url: String?,
              favicon: android.graphics.Bitmap?,
            ) {
              if (!url.isNullOrBlank() && url != "about:blank") {
                dispatchOnce(Uri.parse(url), tempView)
              }
            }

            private fun dispatchOnce(uri: Uri?, tempView: WebView?) {
              if (uri == null || !handled.compareAndSet(false, true)) return
              when (val decision = OfflineWebViewPolicy.evaluateNavigation(uri)) {
                is OfflineWebViewPolicy.NavigationDecision.OpenPdf ->
                  onOpenPdfUrl(decision.uri.toString())
                OfflineWebViewPolicy.NavigationDecision.AllowInWebView ->
                  onOpenLocalInMainWebView(uri.toString())
                is OfflineWebViewPolicy.NavigationDecision.BlockExternal ->
                  onExternalBlocked(decision.uri)
              }
              tempView?.apply {
                stopLoading()
                destroy()
              }
            }
          }
      }

    transport.webView = tempWebView
    resultMsg.sendToTarget()
    return true
  }
}
