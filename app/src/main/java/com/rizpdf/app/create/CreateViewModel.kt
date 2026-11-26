package com.rizpdf.app.create

import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

enum class JenisBlok { JUDUL, SUB_JUDUL, PARAGRAF, POIN, GAMBAR }
enum class RataBlok { KIRI, TENGAH, KANAN }
enum class UkuranKertas { A4, LETTER }
enum class MarginDokumen { KECIL, SEDANG, BESAR }
enum class UkuranFontDasar { KECIL, SEDANG, BESAR }

@Serializable
data class BlocEntry(
    val id: String = UUID.randomUUID().toString(),
    val jenis: JenisBlok,
    val teks: String = "",
    val uriGambar: String? = null,
    val rata: RataBlok = RataBlok.KIRI,
    val tebal: Boolean = false,
    val miring: Boolean = false
)

class CreateViewModel(app: Application) : AndroidViewModel(app) {

    private val _blokList = MutableStateFlow<List<BlocEntry>>(emptyList())
    val blokList: StateFlow<List<BlocEntry>> = _blokList.asStateFlow()

    private val _ukuranKertas = MutableStateFlow(UkuranKertas.A4)
    val ukuranKertas: StateFlow<UkuranKertas> = _ukuranKertas.asStateFlow()

    private val _margin = MutableStateFlow(MarginDokumen.SEDANG)
    val margin: StateFlow<MarginDokumen> = _margin.asStateFlow()

    private val _ukuranFont = MutableStateFlow(UkuranFontDasar.SEDANG)
    val ukuranFont: StateFlow<UkuranFontDasar> = _ukuranFont.asStateFlow()

    private val _sedangEkspor = MutableStateFlow(false)
    val sedangEkspor: StateFlow<Boolean> = _sedangEkspor.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _selesai = MutableStateFlow(false)
    val selesai: StateFlow<Boolean> = _selesai.asStateFlow()

    private val _uriHasil = MutableStateFlow<Uri?>(null)
    val uriHasil: StateFlow<Uri?> = _uriHasil.asStateFlow()

    private val _konfirmasiDokumenBaru = MutableStateFlow(false)
    val konfirmasiDokumenBaru: StateFlow<Boolean> = _konfirmasiDokumenBaru.asStateFlow()

    private val draftFile = File(app.filesDir, "blok_draft.json")
    private var autoSaveJob: Job? = null

    private val json = Json { ignoreUnknownKeys = true }

    init {
        loadDraft()
    }

    private fun loadDraft() {
        viewModelScope.launch(Dispatchers.IO) {
            if (draftFile.exists()) {
                runCatching {
                    val list = json.decodeFromString<List<BlocEntry>>(draftFile.readText())
                    _blokList.value = list
                }
            }
        }
    }

    private fun autoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1000)
            saveDraft()
        }
    }

    private suspend fun saveDraft() {
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            runCatching { draftFile.writeText(json.encodeToString(_blokList.value)) }
        }
    }

    fun tambahBlok(jenis: JenisBlok) {
        _blokList.value = _blokList.value + BlocEntry(jenis = jenis)
        autoSave()
    }

    fun hapusBlok(id: String) {
        _blokList.value = _blokList.value.filter { it.id != id }
        autoSave()
    }

    fun updateBlok(id: String, transform: (BlocEntry) -> BlocEntry) {
        _blokList.value = _blokList.value.map { if (it.id == id) transform(it) else it }
        autoSave()
    }

    fun naikkan(id: String) {
        val list = _blokList.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx > 0) {
            val tmp = list[idx]
            list[idx] = list[idx - 1]
            list[idx - 1] = tmp
            _blokList.value = list
            autoSave()
        }
    }

    fun turunkan(id: String) {
        val list = _blokList.value.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        if (idx in 0 until list.size - 1) {
            val tmp = list[idx]
            list[idx] = list[idx + 1]
            list[idx + 1] = tmp
            _blokList.value = list
            autoSave()
        }
    }

    fun setUkuranKertas(v: UkuranKertas) { _ukuranKertas.value = v }
    fun setMargin(v: MarginDokumen) { _margin.value = v }
    fun setUkuranFont(v: UkuranFontDasar) { _ukuranFont.value = v }

    fun mintaDokumenBaru() { _konfirmasiDokumenBaru.value = true }

    fun dokumenBaru() {
        _blokList.value = emptyList()
        viewModelScope.launch { saveDraft() }
        _konfirmasiDokumenBaru.value = false
    }

    fun batalDokumenBaru() { _konfirmasiDokumenBaru.value = false }

    fun resetSelesai() { _selesai.value = false; _uriHasil.value = null }
    fun resetError() { _error.value = null }

    private var ekspJob: Job? = null

    fun ekspor(context: Context, outputUri: Uri) {
        val bloks = _blokList.value
        val semuaKosong = bloks.all { it.teks.isBlank() && it.uriGambar == null }
        if (bloks.isEmpty() || semuaKosong) {
            _error.value = "Dokumen masih kosong"
            return
        }
        ekspJob?.cancel()
        _sedangEkspor.value = true
        _selesai.value = false
        ekspJob = viewModelScope.launch(Dispatchers.IO) {
            val doc = PdfDocument()
            try {
                val (pageW, pageH) = when (_ukuranKertas.value) {
                    UkuranKertas.A4 -> 595f to 842f
                    UkuranKertas.LETTER -> 612f to 792f
                }
                val marginPt = when (_margin.value) {
                    MarginDokumen.KECIL -> 36f
                    MarginDokumen.SEDANG -> 56f
                    MarginDokumen.BESAR -> 72f
                }
                val fontBase = when (_ukuranFont.value) {
                    UkuranFontDasar.KECIL -> 12f
                    UkuranFontDasar.SEDANG -> 15f
                    UkuranFontDasar.BESAR -> 18f
                }
                val fontScale = mapOf(
                    JenisBlok.JUDUL to 1.8f,
                    JenisBlok.SUB_JUDUL to 1.4f,
                    JenisBlok.PARAGRAF to 1.0f,
                    JenisBlok.POIN to 1.0f,
                    JenisBlok.GAMBAR to 1.0f
                )
                val usableW = (pageW - marginPt * 2).toInt()
                var pageNum = 1
                var currentPage = doc.startPage(
                    PdfDocument.PageInfo.Builder(pageW.toInt(), pageH.toInt(), pageNum).create()
                )
                var canvas = currentPage.canvas
                canvas.drawColor(Color.WHITE)
                var yBerjalan = marginPt

                fun finishAndNewPage() {
                    doc.finishPage(currentPage)
                    pageNum++
                    currentPage = doc.startPage(
                        PdfDocument.PageInfo.Builder(pageW.toInt(), pageH.toInt(), pageNum).create()
                    )
                    canvas = currentPage.canvas
                    canvas.drawColor(Color.WHITE)
                    yBerjalan = marginPt
                }

                for (blok in bloks) {
                    if (blok.jenis == JenisBlok.GAMBAR) {
                        if (blok.uriGambar == null) continue
                        val bmp = try {
                            ImageDecoder.decodeBitmap(
                                ImageDecoder.createSource(context.contentResolver, Uri.parse(blok.uriGambar))
                            )
                        } catch (e: Exception) { continue }
                        val scale = (usableW.toFloat() / bmp.width).coerceAtMost(1f)
                        var imgW = bmp.width * scale
                        var imgH = bmp.height * scale
                        if (imgH > pageH - marginPt * 2) {
                            val s2 = (pageH - marginPt * 2) / imgH
                            imgW *= s2; imgH *= s2
                        }
                        if (yBerjalan + imgH > pageH - marginPt) finishAndNewPage()
                        canvas.drawBitmap(
                            bmp,
                            null,
                            RectF(marginPt, yBerjalan, marginPt + imgW, yBerjalan + imgH),
                            null
                        )
                        bmp.recycle()
                        yBerjalan += imgH + 8f
                    } else {
                        val paint = TextPaint().apply {
                            textSize = fontBase * (fontScale[blok.jenis] ?: 1f)
                            isFakeBoldText = blok.tebal
                            textSkewX = if (blok.miring) -0.25f else 0f
                            color = Color.BLACK
                        }
                        val teksDisplay = if (blok.jenis == JenisBlok.POIN) "• ${blok.teks}" else blok.teks
                        val alignment = when (blok.rata) {
                            RataBlok.KIRI -> Layout.Alignment.ALIGN_NORMAL
                            RataBlok.TENGAH -> Layout.Alignment.ALIGN_CENTER
                            RataBlok.KANAN -> Layout.Alignment.ALIGN_OPPOSITE
                        }
                        val layout = StaticLayout.Builder
                            .obtain(teksDisplay, 0, teksDisplay.length, paint, usableW)
                            .setAlignment(alignment)
                            .setIncludePad(false)
                            .build()
                        if (layout.lineCount == 0) continue
                        if (yBerjalan + layout.height <= pageH - marginPt) {
                            canvas.save()
                            canvas.translate(marginPt, yBerjalan)
                            layout.draw(canvas)
                            canvas.restore()
                            yBerjalan += layout.height + fontBase * 0.5f
                        } else {
                            var lineStart = 0
                            while (lineStart < layout.lineCount) {
                                val lineH = layout.getLineBottom(lineStart) - layout.getLineTop(lineStart)
                                if (yBerjalan + lineH > pageH - marginPt && yBerjalan > marginPt) {
                                    finishAndNewPage()
                                }
                                var lineEnd = lineStart
                                while (lineEnd < layout.lineCount) {
                                    val lh = layout.getLineBottom(lineEnd) - layout.getLineTop(lineStart)
                                    if (yBerjalan + lh > pageH - marginPt && lineEnd > lineStart) break
                                    if (yBerjalan + lh > pageH - marginPt && lineEnd == lineStart) {
                                        lineEnd++; break
                                    }
                                    lineEnd++
                                }
                                val clipTop = layout.getLineTop(lineStart).toFloat()
                                val clipBottom = layout.getLineBottom(lineEnd - 1).toFloat()
                                canvas.save()
                                canvas.translate(marginPt, yBerjalan - clipTop)
                                canvas.clipRect(0f, clipTop, usableW.toFloat(), clipBottom)
                                layout.draw(canvas)
                                canvas.restore()
                                yBerjalan += clipBottom - clipTop + 2f
                                lineStart = lineEnd
                                if (lineStart < layout.lineCount && yBerjalan >= pageH - marginPt) {
                                    finishAndNewPage()
                                }
                            }
                            yBerjalan += fontBase * 0.5f
                        }
                    }
                }
                doc.finishPage(currentPage)
                context.contentResolver.openOutputStream(outputUri)?.use { doc.writeTo(it) }
                _uriHasil.value = outputUri
                _selesai.value = true
            } catch (e: Exception) {
                _error.value = e.message ?: "Gagal membuat PDF"
            } finally {
                doc.close()
                _sedangEkspor.value = false
            }
        }
    }
}
