package com.example.webview

import android.webkit.WebView

/**
 * Injects or removes the <style id="offline-light-theme"> stylesheet via evaluateJavascript.
 *
 * - Light Mode: sets data-theme="light" and injects #f8fafc/#ffffff surfaces with #0f172a ink
 *   and #cbd5e1 card borders while keeping green/red status indicators and link accents intact.
 * - Dark Mode: sets data-theme="dark" and removes <style id="offline-light-theme"> from the DOM.
 */
object WebViewThemeInjector {
  const val STYLE_ELEMENT_ID = "offline-light-theme"

  private val LIGHT_MODE_CSS: String =
    """
    :root, :root[data-theme="light"] {
      --bg: #f8fafc !important;
      --panel: #ffffff !important;
      --surface: #ffffff !important;
      --surface-alt: #f1f5f9 !important;
      --ink: #0f172a !important;
      --text: #0f172a !important;
      --muted: #475569 !important;
      --text-muted: #475569 !important;
      --line: #cbd5e1 !important;
      --border: #cbd5e1 !important;
      --chip: #e2e8f0 !important;
      --sel: #0f172a !important;
      --sel-fg: #ffffff !important;
      --mark: #fde047 !important;
      --out: #1d4ed8 !important;
      --out-bg: #dbeafe !important;
      --in: #b45309 !important;
      --in-bg: #fef3c7 !important;
      --ok: #15803d !important;
      --ok-bg: #dcfce7 !important;
      --no: #b91c1c !important;
      --no-bg: #fee2e2 !important;
      --accent: #b45309 !important;
      --accent-soft: rgba(180, 83, 9, 0.12) !important;
      --danger: #b91c1c !important;
      --danger-soft: rgba(185, 28, 28, 0.12) !important;
      color-scheme: light !important;
    }
    html, body {
      background-color: #f8fafc !important;
      color: #0f172a !important;
    }
    .topbar {
      background: rgba(248, 250, 252, 0.96) !important;
      border-bottom-color: #cbd5e1 !important;
    }
    .card, .panel, .tip, .empty-state {
      background-color: #ffffff !important;
      color: #0f172a !important;
      border-color: #cbd5e1 !important;
    }
    .card p, .txt p {
      color: #1e293b !important;
    }
    .subrules li {
      background-color: #f1f5f9 !important;
      color: #0f172a !important;
      border-left-color: #94a3b8 !important;
    }
    .search-wrap input, #q {
      background-color: #ffffff !important;
      color: #0f172a !important;
      border-color: #cbd5e1 !important;
    }
    .tab, .chip, .btn-muted {
      background-color: #e2e8f0 !important;
      color: #0f172a !important;
      border-color: #cbd5e1 !important;
    }
    .tab.active {
      background-color: #0f172a !important;
      border-color: #0f172a !important;
      color: #ffffff !important;
    }
    .chip-danger {
      background-color: #fee2e2 !important;
      border-color: #f87171 !important;
      color: #991b1b !important;
    }
    .offline-pill {
      background-color: #dcfce7 !important;
      border-color: #16a34a !important;
      color: #15803d !important;
    }
    .status-banner {
      background-color: #fef3c7 !important;
      border-color: #d97706 !important;
      color: #92400e !important;
    }
    .diagram-frame {
      background-color: #f1f5f9 !important;
      border-color: #cbd5e1 !important;
    }
    .footer-note code {
      background-color: #e2e8f0 !important;
      color: #0f172a !important;
    }
    """.trimIndent()

  fun buildInjectionScript(isLightMode: Boolean): String {
    if (!isLightMode) {
      return """
        (function() {
          var root = document.documentElement;
          if (root) {
            root.setAttribute('data-theme', 'dark');
          }
          var existing = document.getElementById('$STYLE_ELEMENT_ID');
          if (existing) {
            existing.remove();
          }
        })();
      """.trimIndent()
    }

    val cssPayload = escapeForJsString(LIGHT_MODE_CSS)
    return """
      (function() {
        var root = document.documentElement;
        if (!root) return;
        root.setAttribute('data-theme', 'light');
        var id = '$STYLE_ELEMENT_ID';
        var style = document.getElementById(id);
        if (!style) {
          style = document.createElement('style');
          style.id = id;
          (document.head || root).appendChild(style);
        }
        style.textContent = '$cssPayload';
      })();
    """.trimIndent()
  }

  fun applyTheme(webView: WebView?, isLightMode: Boolean) {
    webView?.evaluateJavascript(buildInjectionScript(isLightMode), null)
  }

  private fun escapeForJsString(raw: String): String =
    raw
      .replace("\\", "\\\\")
      .replace("'", "\\'")
      .replace("\n", "\\n")
      .replace("\r", "")
}
