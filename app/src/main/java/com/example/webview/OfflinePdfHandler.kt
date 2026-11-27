package com.example.webview

import android.content.Context
import android.content.res.AssetManager
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

enum class PdfDiscipline(val sortOrder: Int, val displayNamePl: String, val subtitleEn: String) {
  HANDGUN(0, "Pistolet", "Handgun"),
  RIFLE(1, "Karabin", "Rifle"),
  SHOTGUN(2, "Strzelba", "Shotgun"),
  PCC(3, "PCC", "Pistol Caliber Carbine"),
  MINI_RIFLE(4, "Karabin małego kalibru", "Mini Rifle"),
  OTHER(5, "Inne dokumenty", "Other documents"),
}

enum class PdfLanguage(val sortOrder: Int, val code: String, val label: String) {
  PL(0, "PL", "Polski"),
  EN(1, "EN", "English"),
  OTHER(2, "PDF", "Dokument"),
}

data class PdfDocumentItem(
  val fileName: String,
  val displayTitle: String,
  val discipline: PdfDiscipline,
  val language: PdfLanguage,
  val sizeBytes: Long,
)

data class OfflineStorageStats(
  val pdfAssetCount: Int = 0,
  val pdfAssetsBytes: Long = 0L,
  val webAssetsBytes: Long = 0L,
  val pdfCacheBytes: Long = 0L,
) {
  val totalBytes: Long
    get() = pdfAssetsBytes + webAssetsBytes + pdfCacheBytes
}

/**
 * Purely in-app offline PDF manager for assets/pdf/ and ParcelFileDescriptor/PdfRenderer.
 * No FileProvider or external Intent.ACTION_VIEW is used.
 */
object OfflinePdfHandler {
  const val ASSETS_PDF_DIR = "pdf"
  const val CACHE_PDF_DIR = "pdfs"

  /**
   * Extracts exact filename after the last '/' and before '#' (and '?'), URL-decoded.
   * Example: "https://appassets.androidplatform.net/assets/pdf/pistolet-pl.pdf#page=7" -> "pistolet-pl.pdf"
   */
  fun extractExactFileName(clickedUrl: String): String {
    val beforeHash = clickedUrl.substringBefore('#')
    val beforeQuery = beforeHash.substringBefore('?')
    val rawSegment = beforeQuery.substringAfterLast('/')
    return Uri.decode(rawSegment).trim()
  }

  fun extractPageNumber(clickedUrl: String): Int? =
    OfflineWebViewPolicy.extractPdfPageNumber(Uri.parse(clickedUrl))

  /**
   * Converts a 1-based PDF page number (e.g. from #page=7) into a 0-based PdfRenderer index
   * (e.g. index = 6), safely clamped within 0 until pageCount.
   */
  fun toZeroBasedPageIndex(pageNumber: Int?, pageCount: Int): Int {
    if (pageCount <= 0) return 0
    val oneBased = pageNumber ?: 1
    return (oneBased - 1).coerceIn(0, pageCount - 1)
  }

  fun isSafeFileName(fileName: String): Boolean =
    fileName.isNotBlank() &&
      !fileName.contains("..") &&
      !fileName.contains('/') &&
      !fileName.contains('\\')

  fun assetExists(context: Context, fileName: String): Boolean {
    if (!isSafeFileName(fileName)) return false
    return try {
      context.assets.open("$ASSETS_PDF_DIR/$fileName").use { true }
    } catch (_: IOException) {
      false
    }
  }

  /**
   * Copies assets/pdf/<fileName> into context.cacheDir/pdfs/<fileName> so it can be opened
   * reliably via ParcelFileDescriptor.open(..., MODE_READ_ONLY) for PdfRenderer.
   * Returns null if the exact file does not exist in assets/pdf/.
   * Call on Dispatchers.IO.
   */
  fun preparePdfFileForRenderer(context: Context, fileName: String): File? {
    if (!isSafeFileName(fileName)) return null
    val assetPath = "$ASSETS_PDF_DIR/$fileName"
    val cacheDir = File(context.cacheDir, CACHE_PDF_DIR).apply { mkdirs() }
    val targetFile = File(cacheDir, fileName)
    val tempFile = File(cacheDir, "$fileName.tmp")

    return try {
      context.assets.open(assetPath).use { input ->
        FileOutputStream(tempFile).use { output -> input.copyTo(output) }
      }
      if (targetFile.exists()) {
        targetFile.delete()
      }
      if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
      }
      targetFile
    } catch (_: IOException) {
      tempFile.delete()
      null
    }
  }

  /**
   * Lists all local PDF documents in app/src/main/assets/pdf/, sorted by discipline and PL/EN.
   */
  fun listBundledPdfs(context: Context): List<PdfDocumentItem> {
    val assets = context.assets
    val files =
      try {
        assets.list(ASSETS_PDF_DIR)?.filter { it.endsWith(".pdf", ignoreCase = true) }.orEmpty()
      } catch (_: IOException) {
        emptyList()
      }

    return files
      .map { fileName ->
        val discipline = detectDiscipline(fileName)
        val language = detectLanguage(fileName)
        PdfDocumentItem(
          fileName = fileName,
          displayTitle = buildDisplayTitle(fileName, discipline, language),
          discipline = discipline,
          language = language,
          sizeBytes = measureAssetBytes(assets, "$ASSETS_PDF_DIR/$fileName"),
        )
      }
      .sortedWith(
        compareBy<PdfDocumentItem> { it.discipline.sortOrder }
          .thenBy { it.language.sortOrder }
          .thenBy { it.fileName.lowercase(Locale.ROOT) }
      )
  }

  fun buildDisplayTitle(fileName: String): String {
    val discipline = detectDiscipline(fileName)
    val language = detectLanguage(fileName)
    return buildDisplayTitle(fileName, discipline, language)
  }

  private fun buildDisplayTitle(
    fileName: String,
    discipline: PdfDiscipline,
    language: PdfLanguage,
  ): String {
    if (discipline == PdfDiscipline.OTHER) {
      return fileName.removeSuffix(".pdf")
    }
    val baseName = if (language == PdfLanguage.EN) discipline.subtitleEn else discipline.displayNamePl
    return "$baseName (${language.code})"
  }

  private fun detectDiscipline(fileName: String): PdfDiscipline {
    val lower = fileName.lowercase(Locale.ROOT)
    return when {
      lower.contains("minirifle") ||
        lower.contains("mini-rifle") ||
        lower.contains("malego") ||
        lower.contains("małego") -> PdfDiscipline.MINI_RIFLE
      lower.contains("pcc") || lower.contains("pistol-caliber") -> PdfDiscipline.PCC
      lower.contains("strzelba") || lower.contains("shotgun") -> PdfDiscipline.SHOTGUN
      lower.contains("karabin") || lower.contains("rifle") -> PdfDiscipline.RIFLE
      lower.contains("pistolet") || lower.contains("handgun") -> PdfDiscipline.HANDGUN
      else -> PdfDiscipline.OTHER
    }
  }

  private fun detectLanguage(fileName: String): PdfLanguage {
    val stem = fileName.lowercase(Locale.ROOT).removeSuffix(".pdf")
    return when {
      stem.endsWith("-pl") || stem.endsWith("_pl") || stem.contains("-pl-") -> PdfLanguage.PL
      stem.endsWith("-en") || stem.endsWith("_en") || stem.contains("-en-") -> PdfLanguage.EN
      else -> PdfLanguage.OTHER
    }
  }

  fun calculateOfflineStorageStats(context: Context): OfflineStorageStats {
    val assets = context.assets
    val pdfItems = listBundledPdfs(context)
    val pdfBytes = pdfItems.sumOf { it.sizeBytes }

    val webAssetRoots = listOf("index.html", "styles.css", "app.js", "dane", "zal")
    val webBytes = webAssetRoots.sumOf { measureAssetTreeBytes(assets, it) }

    val cacheDir = File(context.cacheDir, CACHE_PDF_DIR)
    val cacheBytes =
      if (cacheDir.exists()) {
        cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
      } else {
        0L
      }

    return OfflineStorageStats(
      pdfAssetCount = pdfItems.size,
      pdfAssetsBytes = pdfBytes,
      webAssetsBytes = webBytes,
      pdfCacheBytes = cacheBytes,
    )
  }

  fun clearPdfCache(context: Context) {
    val cacheDir = File(context.cacheDir, CACHE_PDF_DIR)
    if (cacheDir.exists()) {
      cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
  }

  fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.getDefault(), "%.2f MB", mb)
  }

  private fun measureAssetTreeBytes(assets: AssetManager, path: String): Long {
    val children =
      try {
        assets.list(path)
      } catch (_: IOException) {
        null
      }
    if (children.isNullOrEmpty()) {
      return measureAssetBytes(assets, path)
    }
    return children.sumOf { child -> measureAssetTreeBytes(assets, "$path/$child") }
  }

  private fun measureAssetBytes(assets: AssetManager, path: String): Long {
    return try {
      assets.open(path).use { stream ->
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
          val read = stream.read(buffer)
          if (read <= 0) break
          total += read
        }
        total
      }
    } catch (_: IOException) {
      0L
    }
  }
}
