package com.rizpdf.app.home

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizpdf.app.data.RecentEntry
import com.rizpdf.app.data.RecentStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class HomeViewModel(app: Application) : AndroidViewModel(app) {

    private val recentStore = RecentStore(app)

    val recentList: StateFlow<List<RecentEntry>> = recentStore.recent.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val _thumbnails = MutableStateFlow<Map<String, Bitmap?>>(emptyMap())
    val thumbnails: StateFlow<Map<String, Bitmap?>> = _thumbnails.asStateFlow()

    private val thumbnailJobs: MutableMap<String, Job> = mutableMapOf()

    fun bukaPdf(uri: Uri, context: Context, onNavigate: (String, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {}

            val pfd = try {
                context.contentResolver.openFileDescriptor(uri, "r") ?: return@launch
            } catch (_: Exception) { return@launch }

            val jumlahHalaman = try {
                val r = PdfRenderer(pfd)
                val n = r.pageCount
                r.close()
                pfd.close()
                n
            } catch (_: Exception) {
                try { pfd.close() } catch (_: Exception) {}
                return@launch
            }

            val nama = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
            } ?: uri.lastPathSegment ?: "dokumen.pdf"

            val entry = RecentEntry(
                uri = uri.toString(),
                nama = nama,
                jumlahHalaman = jumlahHalaman,
                halamanTerakhir = 0,
                terakhirDibuka = System.currentTimeMillis(),
                bisaDibukaUlang = true
            )
            recentStore.upsert(entry)
            withContext(Dispatchers.Main) {
                onNavigate(uri.toString(), nama)
            }
        }
    }

    fun bukaRecentEntry(
        entry: RecentEntry,
        context: Context,
        onNavigate: (String, String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!entry.bisaDibukaUlang) {
            onError("File tidak bisa dibuka lagi. Mungkin sudah dipindah atau dihapus.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val uri = Uri.parse(entry.uri)
            try {
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: run {
                        withContext(Dispatchers.Main) { onError("File tidak dapat dibuka.") }
                        return@launch
                    }
                try {
                    PdfRenderer(pfd).close()
                } finally {
                    pfd.close()
                }
                recentStore.upsert(entry.copy(terakhirDibuka = System.currentTimeMillis()))
                withContext(Dispatchers.Main) {
                    onNavigate(entry.uri, entry.nama)
                }
            } catch (e: SecurityException) {
                recentStore.upsert(entry.copy(bisaDibukaUlang = false))
                withContext(Dispatchers.Main) {
                    onError("Izin akses file dicabut. File tidak bisa dibuka lagi.")
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    onError("File tidak dapat dibuka. Mungkin rusak atau tidak didukung.")
                }
            }
        }
    }

    fun hapusDariRecent(entry: RecentEntry, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            recentStore.hapus(entry.uri)
            recentStore.releasePersistablePermission(context, entry.uri)
            File(context.filesDir, "thumbs/${uriHash(entry.uri)}.png").delete()
            _thumbnails.update { it - entry.uri }
        }
    }

    fun bagikan(uri: String, context: Context) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Bagikan PDF"))
    }

    fun loadThumbnail(entry: RecentEntry, context: Context) {
        if (_thumbnails.value.containsKey(entry.uri)) return
        thumbnailJobs[entry.uri]?.cancel()
        thumbnailJobs[entry.uri] = viewModelScope.launch(Dispatchers.IO) {
            val thumbFile = File(context.filesDir, "thumbs/${uriHash(entry.uri)}.png")
            if (thumbFile.exists()) {
                val bmp = BitmapFactory.decodeFile(thumbFile.absolutePath)
                _thumbnails.update { it + (entry.uri to bmp) }
                return@launch
            }
            try {
                val uri = Uri.parse(entry.uri)
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: run { _thumbnails.update { it + (entry.uri to null) }; return@launch }
                val renderer = PdfRenderer(pfd)
                val page = renderer.openPage(0)
                val scale = 256f / page.width
                val bmp = Bitmap.createBitmap(256, (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                renderer.close()
                pfd.close()
                thumbFile.parentFile?.mkdirs()
                thumbFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                _thumbnails.update { it + (entry.uri to bmp) }
            } catch (_: Exception) {
                _thumbnails.update { it + (entry.uri to null) }
            }
        }
    }

    private fun uriHash(uri: String): String = uri.hashCode().toString()
}
