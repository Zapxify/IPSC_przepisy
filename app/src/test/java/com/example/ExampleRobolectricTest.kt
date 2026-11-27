package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppPreferencesRepository
import com.example.webview.OfflinePdfHandler
import com.example.webview.OfflineWebViewPolicy
import com.example.webview.PdfDiscipline
import com.example.webview.PdfLanguage
import com.example.webview.WebViewPdfInterceptor
import com.example.webview.WebViewThemeInjector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Polish IPSC offline title`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Przepisy IPSC Offline", appName)
  }

  @Test
  fun `offline policy allows appassets host, intercepts pdf links with page anchors, and blocks external`() {
    val localIndex = Uri.parse("https://appassets.androidplatform.net/assets/index.html")
    val localJson = Uri.parse("https://appassets.androidplatform.net/assets/dane/pistolet-pl.json")
    val localPdfWithPage =
      Uri.parse("https://appassets.androidplatform.net/assets/pdf/pistolet-pl.pdf#page=7")
    val externalSite = Uri.parse("https://example.com/rules")

    assertTrue(OfflineWebViewPolicy.isAllowedResourceRequest(localIndex))
    assertTrue(OfflineWebViewPolicy.isAllowedResourceRequest(localJson))
    assertFalse(OfflineWebViewPolicy.isAllowedResourceRequest(externalSite))

    assertEquals(
      OfflineWebViewPolicy.NavigationDecision.AllowInWebView,
      OfflineWebViewPolicy.evaluateNavigation(localIndex),
    )
    assertEquals(
      OfflineWebViewPolicy.NavigationDecision.OpenPdf(localPdfWithPage, 7),
      OfflineWebViewPolicy.evaluateNavigation(localPdfWithPage),
    )
    assertTrue(
      OfflineWebViewPolicy.evaluateNavigation(externalSite)
        is OfflineWebViewPolicy.NavigationDecision.BlockExternal
    )
  }

  @Test
  fun `pdf handler converts 1-based page anchor to 0-based PdfRenderer index`() {
    assertEquals(6, OfflinePdfHandler.toZeroBasedPageIndex(pageNumber = 7, pageCount = 75))
    assertEquals(0, OfflinePdfHandler.toZeroBasedPageIndex(pageNumber = null, pageCount = 75))
    assertEquals(0, OfflinePdfHandler.toZeroBasedPageIndex(pageNumber = 1, pageCount = 75))
    assertEquals(74, OfflinePdfHandler.toZeroBasedPageIndex(pageNumber = 999, pageCount = 75))
  }

  @Test
  fun `pdf handler prepares local file for PdfRenderer and lists bundled discipline PDFs`() {
    val context = ApplicationProvider.getApplicationContext<Context>()

    val preparedPl = OfflinePdfHandler.preparePdfFileForRenderer(context, "pistolet-pl.pdf")
    assertNotNull(preparedPl)
    assertTrue(preparedPl!!.exists() && preparedPl.length() > 0L)

    val missing = OfflinePdfHandler.preparePdfFileForRenderer(context, "nieistniejacy.pdf")
    assertNull(missing)

    val docs = OfflinePdfHandler.listBundledPdfs(context)
    assertEquals(10, docs.size)
    assertEquals(PdfDiscipline.HANDGUN, docs.first().discipline)
    assertEquals(PdfLanguage.PL, docs.first().language)
    assertEquals("pistolet-pl.pdf", docs.first().fileName)

    val stats = OfflinePdfHandler.calculateOfflineStorageStats(context)
    assertEquals(10, stats.pdfAssetCount)
    assertTrue(stats.totalBytes > 0L)
  }

  @Test
  fun `js pdf interceptor script hooks document clicks in capture phase and wraps window open`() {
    val script = WebViewPdfInterceptor.buildClickInterceptorScript()
    assertTrue(script.contains("addEventListener('click'"))
    assertTrue(script.contains("}, true);"))
    assertTrue(script.contains("window.open = function"))
    assertTrue(script.contains("AndroidPdfBridge"))
    assertTrue(script.contains(".pdf"))
  }

  @Test
  fun `preferences persist light mode, keep screen on, and clamped text zoom`() {
    val lightScript = WebViewThemeInjector.buildInjectionScript(isLightMode = true)
    assertTrue(lightScript.contains("offline-light-theme"))
    assertTrue(lightScript.contains("#f8fafc"))
    assertTrue(lightScript.contains("#0f172a"))

    val darkScript = WebViewThemeInjector.buildInjectionScript(isLightMode = false)
    assertTrue(darkScript.contains(".remove()"))

    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = AppPreferencesRepository(context)
    repo.setLightMode(true)
    repo.setKeepScreenOn(true)
    repo.setWebTextZoom(135)

    val reloaded = AppPreferencesRepository(context)
    assertTrue(reloaded.isLightMode.value)
    assertTrue(reloaded.keepScreenOn.value)
    assertEquals(135, reloaded.webTextZoom.value)

    repo.setWebTextZoom(200)
    assertEquals(AppPreferencesRepository.MAX_TEXT_ZOOM, repo.webTextZoom.value)
    repo.setWebTextZoom(40)
    assertEquals(AppPreferencesRepository.MIN_TEXT_ZOOM, repo.webTextZoom.value)
  }

  @Test
  fun `hash helper detects and strips rule anchor fragments`() {
    val anchoredUrl =
      "https://appassets.androidplatform.net/assets/index.html#pistolet-pl-s5-4"
    val baseUrl = "https://appassets.androidplatform.net/assets/index.html"

    assertTrue(OfflineWebViewPolicy.hasActiveHash(anchoredUrl))
    assertFalse(OfflineWebViewPolicy.hasActiveHash(baseUrl))
    assertEquals(baseUrl, OfflineWebViewPolicy.stripHash(anchoredUrl))
  }
}
