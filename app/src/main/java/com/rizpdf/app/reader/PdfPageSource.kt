package com.rizpdf.app.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

class PdfPageSource {

    private var pfd: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var tempFile: File? = null
    private val mutex = Mutex()

    data class PageSize(val width: Float, val height: Float)

    val pageCount: Int get() = renderer?.pageCount ?: 0

    suspend fun open(uri: Uri, context: Context) = withContext(Dispatchers.IO) {
        close()
        try {
            val fd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IOException("Tidak dapat membuka file")
            try {
                renderer = PdfRenderer(fd)
                pfd = fd
            } catch (e: SecurityException) {
                fd.close()
                throw e
            } catch (e: IOException) {
                fd.close()
                openViaCache(uri, context)
            }
        } catch (e: SecurityException) {
            throw e
        } catch (e: IOException) {
            openViaCache(uri, context)
        }
    }

    private fun openViaCache(uri: Uri, context: Context) {
        val temp = File(context.cacheDir, "pdf_temp_${System.currentTimeMillis()}.pdf")
        val copied = context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
            true
        } ?: false
        if (!copied) {
            temp.delete()
            throw IOException("Gagal membaca stream file")
        }
        val fd = ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY)
        try {
            renderer = PdfRenderer(fd)
            pfd = fd
            tempFile = temp
        } catch (e: Exception) {
            fd.close()
            temp.delete()
            throw e
        }
    }

    suspend fun getPageSize(index: Int): PageSize = withContext(Dispatchers.Default) {
        mutex.withLock {
            val page = renderer!!.openPage(index)
            try {
                PageSize(page.width.toFloat(), page.height.toFloat())
            } finally {
                page.close()
            }
        }
    }

    suspend fun renderPage(index: Int, targetWidth: Int, targetHeight: Int): Bitmap =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                val clampedW = targetWidth.coerceIn(1, 4096)
                val clampedH = targetHeight.coerceIn(1, 4096)
                val totalPx = clampedW.toLong() * clampedH.toLong()
                val (finalW, finalH) = if (totalPx > 8_000_000L) {
                    val scale = sqrt(8_000_000.0 / totalPx.toDouble())
                    (clampedW * scale).toInt().coerceAtLeast(1) to
                        (clampedH * scale).toInt().coerceAtLeast(1)
                } else {
                    clampedW to clampedH
                }
                val bmp = Bitmap.createBitmap(finalW, finalH, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                val page = renderer!!.openPage(index)
                try {
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                } finally {
                    page.close()
                }
                bmp
            }
        }

    fun close() {
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
        runCatching { tempFile?.delete() }
        renderer = null
        pfd = null
        tempFile = null
    }
}
