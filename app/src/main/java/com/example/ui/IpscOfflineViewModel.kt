package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferencesRepository
import com.example.webview.OfflinePdfHandler
import com.example.webview.OfflineStorageStats
import com.example.webview.OfflineWebViewPolicy
import com.example.webview.PdfDocumentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab {
  RULES,
  PDF_LIBRARY,
  SETTINGS,
}

data class ActivePdfSession(
  val fileName: String,
  val displayTitle: String,
  val initialPage: Int,
)

data class IpscUiState(
  val selectedTab: AppTab = AppTab.RULES,
  val keepScreenOn: Boolean = false,
  val isLightMode: Boolean = false,
  val webTextZoom: Int = AppPreferencesRepository.DEFAULT_TEXT_ZOOM,
  val isPageLoaded: Boolean = false,
  val canGoBackInWebView: Boolean = false,
  val currentUrl: String = OfflineWebViewPolicy.ENTRY_URL,
  val activePdfSession: ActivePdfSession? = null,
  val pdfDocuments: List<PdfDocumentItem> = emptyList(),
  val storageStats: OfflineStorageStats = OfflineStorageStats(),
) {
  val shouldInterceptWebBack: Boolean
    get() =
      activePdfSession == null &&
        selectedTab == AppTab.RULES &&
        (canGoBackInWebView || OfflineWebViewPolicy.hasActiveHash(currentUrl))
}

sealed interface UiFeedbackEvent {
  data object ExternalBlocked : UiFeedbackEvent

  data object CacheCleared : UiFeedbackEvent

  data class LocalPdfMissing(val fileName: String) : UiFeedbackEvent
}

class IpscOfflineViewModel(application: Application) : AndroidViewModel(application) {
  private val preferencesRepository = AppPreferencesRepository(application)

  private val _uiState =
    MutableStateFlow(
      IpscUiState(
        keepScreenOn = preferencesRepository.keepScreenOn.value,
        isLightMode = preferencesRepository.isLightMode.value,
        webTextZoom = preferencesRepository.webTextZoom.value,
      )
    )
  val uiState: StateFlow<IpscUiState> = _uiState.asStateFlow()

  private val _feedbackEvents = MutableSharedFlow<UiFeedbackEvent>(extraBufferCapacity = 4)
  val feedbackEvents: SharedFlow<UiFeedbackEvent> = _feedbackEvents.asSharedFlow()

  init {
    viewModelScope.launch {
      preferencesRepository.keepScreenOn.collect { keepOn ->
        _uiState.update { it.copy(keepScreenOn = keepOn) }
      }
    }
    viewModelScope.launch {
      preferencesRepository.isLightMode.collect { lightMode ->
        _uiState.update { it.copy(isLightMode = lightMode) }
      }
    }
    viewModelScope.launch {
      preferencesRepository.webTextZoom.collect { zoom ->
        _uiState.update { it.copy(webTextZoom = zoom) }
      }
    }
    loadPdfLibraryAndStorageStats()
  }

  fun selectTab(tab: AppTab) {
    _uiState.update { it.copy(selectedTab = tab) }
    if (tab == AppTab.SETTINGS) {
      refreshStorageStats()
    }
  }

  fun setKeepScreenOn(enabled: Boolean) {
    preferencesRepository.setKeepScreenOn(enabled)
  }

  fun setLightMode(enabled: Boolean) {
    preferencesRepository.setLightMode(enabled)
  }

  fun setWebTextZoom(percent: Int) {
    preferencesRepository.setWebTextZoom(percent)
  }

  fun onPageLoaded() {
    _uiState.update { it.copy(isPageLoaded = true) }
  }

  fun onNavigationStateChanged(canGoBack: Boolean, currentUrl: String?) {
    _uiState.update {
      it.copy(
        canGoBackInWebView = canGoBack,
        currentUrl = currentUrl ?: it.currentUrl,
      )
    }
  }

  fun onExternalRequestBlocked() {
    _feedbackEvents.tryEmit(UiFeedbackEvent.ExternalBlocked)
  }

  /**
   * Opens a clicked PDF URL (e.g. https://appassets.androidplatform.net/assets/pdf/pistolet-pl.pdf#page=7)
   * inside the built-in PDF viewer at the exact requested page (or page 1 when omitted).
   */
  fun openPdfFromUrl(clickedUrl: String) {
    val fileName = OfflinePdfHandler.extractExactFileName(clickedUrl)
    val pageNumber = (OfflinePdfHandler.extractPageNumber(clickedUrl) ?: 1).coerceAtLeast(1)

    viewModelScope.launch {
      val exists =
        withContext(Dispatchers.IO) {
          OfflinePdfHandler.assetExists(getApplication(), fileName)
        }
      if (!exists) {
        _feedbackEvents.tryEmit(UiFeedbackEvent.LocalPdfMissing(fileName.ifBlank { "nieznany.pdf" }))
        return@launch
      }
      _uiState.update {
        it.copy(
          activePdfSession =
            ActivePdfSession(
              fileName = fileName,
              displayTitle = OfflinePdfHandler.buildDisplayTitle(fileName),
              initialPage = pageNumber,
            )
        )
      }
    }
  }

  fun openPdfDocument(item: PdfDocumentItem) {
    _uiState.update {
      it.copy(
        activePdfSession =
          ActivePdfSession(
            fileName = item.fileName,
            displayTitle = item.displayTitle,
            initialPage = 1,
          )
      )
    }
  }

  fun closePdfViewer() {
    _uiState.update { it.copy(activePdfSession = null) }
    refreshStorageStats()
  }

  fun clearPdfCache() {
    viewModelScope.launch {
      withContext(Dispatchers.IO) { OfflinePdfHandler.clearPdfCache(getApplication()) }
      refreshStorageStats()
      _feedbackEvents.tryEmit(UiFeedbackEvent.CacheCleared)
    }
  }

  fun refreshStorageStats() {
    viewModelScope.launch {
      val stats =
        withContext(Dispatchers.IO) {
          OfflinePdfHandler.calculateOfflineStorageStats(getApplication())
        }
      _uiState.update { it.copy(storageStats = stats) }
    }
  }

  private fun loadPdfLibraryAndStorageStats() {
    viewModelScope.launch {
      val (docs, stats) =
        withContext(Dispatchers.IO) {
          val app = getApplication<Application>()
          OfflinePdfHandler.listBundledPdfs(app) to OfflinePdfHandler.calculateOfflineStorageStats(app)
        }
      _uiState.update { it.copy(pdfDocuments = docs, storageStats = stats) }
    }
  }
}
