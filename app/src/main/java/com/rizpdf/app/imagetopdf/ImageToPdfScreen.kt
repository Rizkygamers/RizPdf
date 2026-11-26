package com.rizpdf.app.imagetopdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizpdf.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToPdfScreen(modifier: Modifier = Modifier, onKembali: () -> Unit) {
    val vm: ImageToPdfViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val gambarList by vm.gambarList.collectAsStateWithLifecycle()
    val ukuranHalaman by vm.ukuranHalaman.collectAsStateWithLifecycle()
    val margin by vm.margin.collectAsStateWithLifecycle()
    val kualitas by vm.kualitas.collectAsStateWithLifecycle()
    val sedangBuat by vm.sedangBuat.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val selesai by vm.selesai.collectAsStateWithLifecycle()
    val uriHasil by vm.uriHasil.collectAsStateWithLifecycle()
    val skippedCount by vm.skippedCount.collectAsStateWithLifecycle()

    val pickerLauncher = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            vm.tambahGambar(uris)
        }
    }

    val namaFile = remember {
        "gambar_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")) + ".pdf"
    }

    val createDocLauncher = rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.buatPdf(context, uri)
    }

    LaunchedEffect(selesai) {
        if (!selesai) return@LaunchedEffect
        val hasil = uriHasil ?: return@LaunchedEffect
        if (skippedCount > 0) {
            snackbarHostState.showSnackbar("$skippedCount gambar dilewati (tidak bisa dibaca)")
        }
        val result = snackbarHostState.showSnackbar(
            message = "PDF berhasil dibuat",
            actionLabel = "Buka",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(hasil, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(intent) }
        }
        vm.resetStatus()
    }

    LaunchedEffect(error) {
        val msg = error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("Gagal: $msg")
        vm.resetStatus()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gambar ke PDF") },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "Kembali")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (sedangBuat) {
                    OutlinedButton(onClick = { vm.batalkan() }, modifier = Modifier.fillMaxWidth()) {
                        Text("Batal")
                    }
                } else {
                    Button(
                        onClick = { createDocLauncher.launch(namaFile) },
                        enabled = gambarList.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Buat PDF")
                    }
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        if (sedangBuat) {
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "Memproses gambar ${progress + 1} dari ${gambarList.size}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { if (gambarList.isEmpty()) 0f else (progress + 1f) / gambarList.size },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(gambarList, key = { _, uri -> uri.toString() }) { index, uri ->
                    GambarItem(
                        uri = uri,
                        context = context,
                        onHapus = { vm.hapusGambar(uri) },
                        onNaik = { vm.naikkan(index) },
                        onTurun = { vm.turunkan(index) },
                        bisaNaik = index > 0,
                        bisaTurun = index < gambarList.size - 1
                    )
                }
                item {
                    FilledTonalButton(
                        onClick = { pickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (gambarList.isEmpty()) "Pilih Gambar" else "Tambah lagi")
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
                item {
                    OpsiSection(
                        ukuranHalaman = ukuranHalaman,
                        margin = margin,
                        kualitas = kualitas,
                        onUkuranChanged = { vm.setUkuranHalaman(it) },
                        onMarginChanged = { vm.setMargin(it) },
                        onKualitasChanged = { vm.setKualitas(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun GambarItem(
    uri: Uri,
    context: Context,
    onHapus: () -> Unit,
    onNaik: () -> Unit,
    onTurun: () -> Unit,
    bisaNaik: Boolean,
    bisaTurun: Boolean
) {
    val thumbnail by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeStream(stream, null, opts)
                    val sampleSize = maxOf(1, minOf(opts.outWidth / 128, opts.outHeight / 128))
                    context.contentResolver.openInputStream(uri)?.use { s2 ->
                        BitmapFactory.decodeStream(s2, null, BitmapFactory.Options().apply { inSampleSize = sampleSize })
                    }
                }
            }.getOrNull()
        }
    }

    val namaFile = remember(uri) {
        uri.lastPathSegment?.substringAfterLast('/') ?: uri.toString()
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = thumbnail
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(painterResource(R.drawable.ic_image), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                namaFile,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onNaik, enabled = bisaNaik) {
                    Icon(painterResource(R.drawable.ic_up), contentDescription = "Naik")
                }
                IconButton(onClick = onTurun, enabled = bisaTurun) {
                    Icon(painterResource(R.drawable.ic_down), contentDescription = "Turun")
                }
            }
            IconButton(onClick = onHapus) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpsiSection(
    ukuranHalaman: UkuranHalaman,
    margin: MarginPdf,
    kualitas: KualitasGambar,
    onUkuranChanged: (UkuranHalaman) -> Unit,
    onMarginChanged: (MarginPdf) -> Unit,
    onKualitasChanged: (KualitasGambar) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Ukuran halaman", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            UkuranHalaman.entries.forEachIndexed { i, v ->
                SegmentedButton(
                    selected = ukuranHalaman == v,
                    onClick = { onUkuranChanged(v) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = UkuranHalaman.entries.size)
                ) {
                    Text(if (v == UkuranHalaman.A4) "A4" else "Sesuai gambar")
                }
            }
        }

        Text("Margin", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            MarginPdf.entries.forEachIndexed { i, v ->
                SegmentedButton(
                    selected = margin == v,
                    onClick = { onMarginChanged(v) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = MarginPdf.entries.size)
                ) {
                    Text(when (v) { MarginPdf.TANPA -> "Tanpa"; MarginPdf.KECIL -> "Kecil"; MarginPdf.SEDANG -> "Sedang" })
                }
            }
        }

        Text("Kualitas gambar", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            KualitasGambar.entries.forEachIndexed { i, v ->
                SegmentedButton(
                    selected = kualitas == v,
                    onClick = { onKualitasChanged(v) },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = KualitasGambar.entries.size)
                ) {
                    Text(if (v == KualitasGambar.NORMAL) "Normal" else "Tinggi")
                }
            }
        }
    }
}
