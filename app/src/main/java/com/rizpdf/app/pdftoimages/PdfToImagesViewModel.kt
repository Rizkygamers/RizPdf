package com.rizpdf.app.pdftoimages

import android.app.Application
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizpdf.app.reader.PdfPageSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class PilihanHalaman { SEMUA, RENTANG, HALAMAN_INI }
enum class FormatGambar { PNG, JPEG }
enum class Resolusi { NORMAL_150, TINGGI_300 }

class PdfToImagesViewModel(app: Application) : AndroidViewModel(app) {

    private val _uri = MutableStateFlow<String?>(null)
    val uri: StateFlow<String?> = _uri

    private val _namaFile = MutableStateFlow("")
    val namaFile: StateFlow<String> = _namaFile

    private val _jumlahHalaman = MutableStateFlow(0)
    val jumlahHalaman: StateFlow<Int> = _jumlahHalaman

    private val _pilihanHalaman = MutableStateFlow(PilihanHalaman.SEMUA)
    val pilihanHalaman: StateFlow<PilihanHalaman> = _pilihanHalaman

    private val _dari = MutableStateFlow(1)
    val dari: StateFlow<Int> = _dari

    private val _sampai = MutableStateFlow(1)
    val sampai: StateFlow<Int> = _sampai

    private val _halamanIni = MutableStateFlow(0)
    val halamanIni: StateFlow<Int> = _halamanIni

    private val _format = MutableStateFlow(FormatGambar.JPEG)
    val format: StateFlow<FormatGambar> = _format

    private val _kualitas = MutableStateFlow(90)
    val kualitas: StateFlow<Int> = _kualitas

    private val _resolusi = MutableStateFlow(Resolusi.NORMAL_150)
    val resolusi: StateFlow<Resolusi> = _resolusi

    private val _sedangEkspor = MutableStateFlow(false)
    val sedangEkspor: StateFlow<Boolean> = _sedangEkspor

    private val _progress = MutableStateFlow(0)
    val progress: StateFlow<Int> = _progress

    private val _selesai = MutableStateFlow(false)
    val selesai: StateFlow<Boolean> = _selesai

    private val _uriHasilList = MutableStateFlow<List<Uri>>(emptyList())
    val uriHasilList: StateFlow<List<Uri>> = _uriHasilList

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private var ekspSource: PdfPageSource? = null
    private var ekspJob: Job? = null

    fun initDenganUri(uri: String, nama: String, jumlah: Int) {
        _uri.value = uri
        _namaFile.value = nama.removeSuffix(".pdf")
        _jumlahHalaman.value = jumlah
        _sampai.value = jumlah.coerceAtLeast(1)
        _selesai.value = false
        _uriHasilList.value = emptyList()
        _error.value = null
    }

    fun initDariReader(uri: String, nama: String, halamanSaat: Int, jumlah: Int) {
        initDenganUri(uri, nama, jumlah)
        _pilihanHalaman.value = PilihanHalaman.HALAMAN_INI
        _halamanIni.value = halamanSaat
    }

    fun setPilihanHalaman(v: PilihanHalaman) { _pilihanHalaman.value = v }
    fun setDari(v: Int) { _dari.value = v.coerceIn(1, _jumlahHalaman.value.coerceAtLeast(1)) }
    fun setSampai(v: Int) { _sampai.value = v.coerceIn(1, _jumlahHalaman.value.coerceAtLeast(1)) }
    fun setFormat(v: FormatGambar) { _format.value = v }
    fun setKualitas(v: Int) { _kualitas.value = v.coerceIn(60, 100) }
    fun setResolusi(v: Resolusi) { _resolusi.value = v }

    fun ekspor(context: Context) {
        if (_sedangEkspor.value) return
        ekspJob = viewModelScope.launch(Dispatchers.IO) {
            _sedangEkspor.value = true
            _progress.value = 0
            _selesai.value = false
            _error.value = null
            try {
                val uriStr = _uri.value ?: return@launch
                val halamanList: List<Int> = when (_pilihanHalaman.value) {
                    PilihanHalaman.SEMUA -> (0 until _jumlahHalaman.value).toList()
                    PilihanHalaman.RENTANG -> (_dari.value - 1 until _sampai.value).toList()
                    PilihanHalaman.HALAMAN_INI -> listOf(_halamanIni.value)
                }
                val dpi = if (_resolusi.value == Resolusi.NORMAL_150) 150 else 300
                val source = ekspSource ?: PdfPageSource().also {
                    it.open(Uri.parse(uriStr), context)
                    ekspSource = it
                }
                val ukuranDigit = halamanList.size.toString().length
                val folderName = sanitasi(_namaFile.value)
                val ext = if (_format.value == FormatGambar.PNG) "png" else "jpg"
                val hasil = mutableListOf<Uri>()

                for ((idx, halaman) in halamanList.withIndex()) {
                    if (!isActive) break
                    _progress.value = idx
                    val size = source.getPageSize(halaman)
                    val pxW = (size.width * dpi / 72f).toInt().coerceAtMost(8192)
                    val pxH = (size.height * dpi / 72f).toInt().coerceAtMost(8192)
                    val bmp = source.renderPage(halaman, pxW, pxH)
                    val namaGambar = _namaFile.value + "_halaman_" +
                        (halaman + 1).toString().padStart(ukuranDigit, '0') + ".$ext"
                    val mediaValues = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, namaGambar)
                        put(MediaStore.Images.Media.MIME_TYPE,
                            if (_format.value == FormatGambar.PNG) "image/png" else "image/jpeg")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Riz Pdf/$folderName")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val mediaUri = context.contentResolver.insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaValues
                    ) ?: continue
                    try {
                        context.contentResolver.openOutputStream(mediaUri)?.use { out ->
                            if (_format.value == FormatGambar.PNG) {
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            } else {
                                bmp.compress(Bitmap.CompressFormat.JPEG, _kualitas.value, out)
                            }
                        }
                        mediaValues.clear()
                        mediaValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                        context.contentResolver.update(mediaUri, mediaValues, null, null)
                        hasil.add(mediaUri)
                    } catch (e: Exception) {
                        context.contentResolver.delete(mediaUri, null, null)
                    } finally {
                        bmp.recycle()
                    }
                }
                _uriHasilList.value = hasil
                _selesai.value = true
            } catch (e: SecurityException) {
                _error.value = "PDF terproteksi atau akses ditolak."
            } catch (e: Exception) {
                _error.value = "Gagal mengekspor: ${e.message}"
            } finally {
                _sedangEkspor.value = false
            }
        }
    }

    fun batalkan() {
        ekspJob?.cancel()
        _sedangEkspor.value = false
    }

    override fun onCleared() {
        super.onCleared()
        ekspSource?.close()
    }

    private fun sanitasi(nama: String): String =
        nama.replace(Regex("[^a-zA-Z0-9_\\- ]"), "_").trim().take(64).ifEmpty { "export" }
}
