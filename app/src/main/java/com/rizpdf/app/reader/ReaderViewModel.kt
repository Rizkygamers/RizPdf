package com.rizpdf.app.reader

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizpdf.app.data.RecentEntry
import com.rizpdf.app.data.RecentStore
import com.rizpdf.app.data.SettingsStore
import com.rizpdf.app.data.TemaBaca
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ReaderViewModel(app: Application) : AndroidViewModel(app) {

    private val recentStore = RecentStore(app)
    private val settingsStore = SettingsStore(app)
    private val pdfSource = PdfPageSource()

    private val maxCacheKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceAtLeast(4096)
    private val bitmapCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val _ukuranHalaman = MutableStateFlow<List<PdfPageSource.PageSize>>(emptyList())
    val ukuranHalaman: StateFlow<List<PdfPageSource.PageSize>> = _ukuranHalaman.asStateFlow()

    private val _halamanSaat = MutableStateFlow(0)
    val halamanSaat: StateFlow<Int> = _halamanSaat.asStateFlow()

    private val _offsetHalaman = MutableStateFlow(0f)
    val offsetHalaman: StateFlow<Float> = _offsetHalaman.asStateFlow()

    private val _zoom = MutableStateFlow(1f)
    val zoom: StateFlow<Float> = _zoom.asStateFlow()

    private val _sedangMuat = MutableStateFlow(true)
    val sedangMuat: StateFlow<Boolean> = _sedangMuat.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _snackbarPulih = MutableStateFlow<Int?>(null)
    val snackbarPulih: StateFlow<Int?> = _snackbarPulih.asStateFlow()

    private val _renderedPages = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val renderedPages: StateFlow<Map<Int, Bitmap>> = _renderedPages.asStateFlow()

    val temaBaca: StateFlow<TemaBaca> = settingsStore.temaBaca.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), TemaBaca.NORMAL
    )
    val kecerahan: StateFlow<Float> = settingsStore.kecerahan.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), -1f
    )
    val modeHorizontal: StateFlow<Boolean> = settingsStore.modeHorizontal.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    private var currentUri = ""
    private var currentNama = ""
    private var initialized = false
    private val renderJobs = mutableMapOf<Int, Job>()
    private var simpanJob: Job? = null

    fun init(uri: String, nama: String, halamanAwal: Int, context: Context) {
        if (initialized && currentUri == uri) return
        initialized = true
        currentUri = uri
        currentNama = nama
        simpanJob?.cancel()
        renderJobs.values.forEach { it.cancel() }
        renderJobs.clear()
        bitmapCache.evictAll()
        _renderedPages.value = emptyMap()
        _ukuranHalaman.value = emptyList()
        _halamanSaat.value = 0
        _offsetHalaman.value = 0f
        _zoom.value = 1f
        _snackbarPulih.value = null
        _sedangMuat.value = true
        _error.value = null

        viewModelScope.launch {
            try {
                pdfSource.open(Uri.parse(uri), context)
                val total = pdfSource.pageCount
                val sizes = withContext(Dispatchers.Default) {
                    (0 until total).map { pdfSource.getPageSize(it) }
                }
                _ukuranHalaman.value = sizes

                val recent = recentStore.recent.first().find { it.uri == uri }
                val targetHal = (recent?.halamanTerakhir ?: halamanAwal)
                    .coerceIn(0, (total - 1).coerceAtLeast(0))
                val targetOffset = recent?.offsetHalaman?.coerceIn(0f, 1f) ?: 0f
                _halamanSaat.value = targetHal
                _offsetHalaman.value = targetOffset
                if (targetHal > 0) _snackbarPulih.value = targetHal + 1

                recentStore.upsert(
                    RecentEntry(
                        uri = uri,
                        nama = nama,
                        jumlahHalaman = total,
                        halamanTerakhir = targetHal,
                        offsetHalaman = targetOffset,
                        terakhirDibuka = System.currentTimeMillis(),
                        bisaDibukaUlang = recent?.bisaDibukaUlang ?: true
                    )
                )
            } catch (_: SecurityException) {
                _error.value = "PDF terkunci atau tidak didukung"
            } catch (_: IOException) {
                _error.value = "File rusak atau tidak dapat dibuka"
            } catch (_: Exception) {
                _error.value = "Gagal membuka dokumen"
            } finally {
                _sedangMuat.value = false
            }
        }
    }

    fun requestPage(index: Int, widthPx: Int) {
        if (index < 0 || index >= _ukuranHalaman.value.size || widthPx <= 0) return
        val zoomNow = _zoom.value
        val key = "$index-${(widthPx * zoomNow).toInt()}"
        val cached = bitmapCache.get(key)
        if (cached != null && !cached.isRecycled) {
            if (_renderedPages.value[index] !== cached) {
                _renderedPages.update { it + (index to cached) }
            }
            return
        }
        if (renderJobs[index]?.isActive == true) return
        renderJobs[index] = viewModelScope.launch {
            val size = _ukuranHalaman.value.getOrNull(index) ?: return@launch
            val ratio = size.height / size.width.coerceAtLeast(1f)
            val reqW = (widthPx * zoomNow).toInt().coerceIn(1, 4096)
            val reqH = (reqW * ratio).toInt().coerceIn(1, 4096)
            val bmp = runCatching { pdfSource.renderPage(index, reqW, reqH) }.getOrNull() ?: return@launch
            bitmapCache.put(key, bmp)
            _renderedPages.update { it + (index to bmp) }
        }
    }

    fun updateVisiblePages(firstVisible: Int, lastVisible: Int, widthPx: Int) {
        val total = _ukuranHalaman.value.size
        if (total == 0) return
        val keepStart = (firstVisible - 1).coerceAtLeast(0)
        val keepEnd = (lastVisible + 1).coerceAtMost(total - 1)
        val toCancel = renderJobs.keys.filter { it < keepStart || it > keepEnd }
        toCancel.forEach { idx ->
            renderJobs.remove(idx)?.cancel()
        }
        for (i in keepStart..keepEnd) {
            requestPage(i, widthPx)
        }
    }

    fun setHalaman(index: Int, offset: Float) {
        val clamped = index.coerceIn(0, (_ukuranHalaman.value.size - 1).coerceAtLeast(0))
        _halamanSaat.value = clamped
        _offsetHalaman.value = offset.coerceIn(0f, 1f)
        simpanJob?.cancel()
        simpanJob = viewModelScope.launch {
            delay(500)
            simpanPosisiSegera()
        }
    }

    fun setZoom(value: Float) {
        val clamped = value.coerceIn(1f, 3f)
        if (clamped != _zoom.value) {
            _zoom.value = clamped
            renderJobs.values.forEach { it.cancel() }
            renderJobs.clear()
        }
    }

    fun setTemaBaca(tema: TemaBaca) {
        viewModelScope.launch { settingsStore.setTemaBaca(tema) }
    }

    fun setKecerahan(value: Float) {
        viewModelScope.launch { settingsStore.setKecerahan(value) }
    }

    fun setModeHorizontal(value: Boolean) {
        viewModelScope.launch { settingsStore.setModeHorizontal(value) }
    }

    fun snackbarDitampilkan() {
        _snackbarPulih.value = null
    }

    suspend fun simpanPosisiSegera() {
        if (currentUri.isEmpty() || _ukuranHalaman.value.isEmpty()) return
        val existing = recentStore.recent.first().find { it.uri == currentUri }
        recentStore.upsert(
            RecentEntry(
                uri = currentUri,
                nama = currentNama,
                jumlahHalaman = _ukuranHalaman.value.size,
                halamanTerakhir = _halamanSaat.value,
                offsetHalaman = _offsetHalaman.value,
                terakhirDibuka = System.currentTimeMillis(),
                bisaDibukaUlang = existing?.bisaDibukaUlang ?: true
            )
        )
    }

    override fun onCleared() {
        simpanJob?.cancel()
        renderJobs.values.forEach { it.cancel() }
        bitmapCache.evictAll()
        pdfSource.close()
        super.onCleared()
    }
}
