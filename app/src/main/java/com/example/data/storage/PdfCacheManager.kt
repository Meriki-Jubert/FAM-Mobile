package com.example.data.storage

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Manages temporary cached PDFs inside app cache storage strictly for in-app PdfRenderer viewing.
 * All cached PDFs are wiped on sign out and session expiry.
 */
class PdfCacheManager(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, PDF_CACHE_DIR)

    suspend fun savePdf(cacheKey: String, bytes: ByteArray): File = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val safeName = cacheKey.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
        val file = File(cacheDir, "$safeName.pdf")
        file.writeBytes(bytes)
        file
    }

    fun getExistingPdf(cacheKey: String): File? {
        val safeName = cacheKey.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(120)
        val file = File(cacheDir, "$safeName.pdf")
        return file.takeIf { it.exists() && it.length() > 0L }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        if (cacheDir.exists()) {
            cacheDir.deleteRecursively()
        }
    }

    fun clearAllBlocking() {
        if (cacheDir.exists()) {
            cacheDir.deleteRecursively()
        }
    }

    companion object {
        private const val PDF_CACHE_DIR = "fams_pdfs"
    }
}
