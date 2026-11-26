package com.rizpdf.app.imagetopdf

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.graphics.Color
import android.graphics.RectF
import android.graphics.ImageDecoder
import android.net.Uri
import android.provider.DocumentsContract
import android.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class UkuranHalaman { A4, SESUAI_GAMBAR }
enum class MarginPdf { TANPA, KECIL, SEDANG }
enum class KualitasGambar { NORMAL, TINGGI }

class ImageToPdfViewModel(app: Application) : AndroidViewModel(app) {

    private val _gambarList = MutableStateFlow<List<Uri>>(emptyList())
    val gambarList: StateFlow<List<Uri>> = _gambarList

    private val _ukuranHalaman = MutableStateFlow(UkuranHalaman.A4)
    val ukuranHalaman: StateFlow<UkuranHalaman> = _ukuranHalaman

    private val _margin = MutableStateFlow(MarginPdf.KECIL)
    val margin: StateFlow<MarginPdf> = _margin

    private val _kualitas = MutableStateFlow(KualitasGambar.NORMAL)
    val kualitas: StateFlow<KualitasGambar> = _kualitas

    private val _sedangBuat = MutableStateFlow(false)
    val sedangBuat: StateFlow<Boolean> = _sedangBuat

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _selesai = MutableStateFlow(false)
    val selesai: StateFlow<Boolean> = _selesai

    private val _uriHasil = MutableStateFlow<Uri?>(null)
    val uriHasil: StateFlow<Uri?> = _uriHasil

    private val _skippedCount = MutableStateFlow(0)
    val skippedCount: StateFlow<Int> = _skippedCount

    private var buatJob: Job? = null

    fun tambahGambar(uris: List<Uri>) {
        val current = _gambarList.value.toMutableList()
        uris.forEach { uri ->
            if (!current.contains(uri)) current.add(uri)
        }
        _gambarList.value = current
    }

    fun hapusGambar(uri: Uri) {
        _gambarList.value = _gambarList.value.filter { it != uri }
    }

    fun naikkan(index: Int) {
        if (index <= 0) return
        val list = _gambarList.value.toMutableList()
        val tmp = list[index]
        list[index] = list[index - 1]
        list[index - 1] = tmp
        _gambarList.value = list
    }

    fun turunkan(index: Int) {
        val list = _gambarList.value.toMutableList()
        if (index >= list.size - 1) return
        val tmp = list[index]
        list[index] = list[index + 1]
        list[index + 1] = tmp
        _gambarList.value = list
    }

    fun setUkuranHalaman(v: UkuranHalaman) { _ukuranHalaman.value = v }
    fun setMargin(v: MarginPdf) { _margin.value = v }
    fun setKualitas(v: KualitasGambar) { _kualitas.value = v }

    fun resetStatus() {
        _selesai.value = false
        _error.value = null
        _skippedCount.value = 0
        _uriHasil.value = null
    }

    fun buatPdf(context: Context, outputUri: Uri) {
        buatJob = viewModelScope.launch(Dispatchers.IO) {
            _sedangBuat.value = true
            _error.value = null
            _selesai.value = false
            val doc = PdfDocument()
            var skipped = 0
            try {
                for ((i, uri) in _gambarList.value.withIndex()) {
                    if (!isActive) break
                    _progress.value = i
                    val bmp = try {
                        val src = ImageDecoder.createSource(context.contentResolver, uri)
                        ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                            val maxW = if (_kualitas.value == KualitasGambar.NORMAL) 1654 else 2480
                            val maxH = if (_kualitas.value == KualitasGambar.NORMAL) 2339 else 3508
                            val scale = minOf(maxW.toFloat() / info.size.width, maxH.toFloat() / info.size.height).coerceAtMost(1f)
                            if (scale < 1f) decoder.setTargetSize(
                                (info.size.width * scale).toInt(),
                                (info.size.height * scale).toInt()
                            )
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        }
                    } catch (e: Exception) {
                        skipped++
                        continue
                    }
                    val correctedBmp = correctExifOrientation(context, uri, bmp)
                    val (pageW, pageH) = when (_ukuranHalaman.value) {
                        UkuranHalaman.A4 -> 595 to 842
                        UkuranHalaman.SESUAI_GAMBAR -> {
                            val s = minOf(595f / correctedBmp.width, 842f / correctedBmp.height).coerceAtMost(1f)
                            (correctedBmp.width * s).toInt() to (correctedBmp.height * s).toInt()
                        }
                    }
                    val marginPt = when (_margin.value) {
                        MarginPdf.TANPA -> 0
                        MarginPdf.KECIL -> 18
                        MarginPdf.SEDANG -> 36
                    }
                    val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, i + 1).create()
                    val page = doc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    val drawW = pageW - marginPt * 2
                    val drawH = pageH - marginPt * 2
                    val scale2 = minOf(drawW.toFloat() / correctedBmp.width, drawH.toFloat() / correctedBmp.height)
                    val scaledW = correctedBmp.width * scale2
                    val scaledH = correctedBmp.height * scale2
                    val left = marginPt + (drawW - scaledW) / 2f
                    val top = marginPt + (drawH - scaledH) / 2f
                    canvas.drawBitmap(correctedBmp, null, RectF(left, top, left + scaledW, top + scaledH), null)
                    doc.finishPage(page)
                    if (correctedBmp !== bmp) bmp.recycle()
                    correctedBmp.recycle()
                }
                if (isActive) {
                    context.contentResolver.openOutputStream(outputUri)?.use { doc.writeTo(it) }
                    _uriHasil.value = outputUri
                    _selesai.value = true
                    _skippedCount.value = skipped
                } else {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, outputUri) }
                }
            } catch (e: Exception) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, outputUri) }
                _error.value = e.message ?: "Terjadi kesalahan"
            } finally {
                doc.close()
                _sedangBuat.value = false
            }
        }
    }

    private fun correctExifOrientation(ctx: Context, uri: Uri, bmp: Bitmap): Bitmap {
        val orientation = try {
            ctx.contentResolver.openInputStream(uri)?.use { ExifInterface(it) }
                ?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                ?: ExifInterface.ORIENTATION_NORMAL
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(270f); matrix.postScale(-1f, 1f) }
            else -> return bmp
        }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    }

    fun batalkan() {
        buatJob?.cancel()
    }
}
