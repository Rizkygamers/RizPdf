package com.rizpdf.app.create

import android.content.Intent
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizpdf.app.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateScreen(modifier: Modifier = Modifier, onKembali: () -> Unit) {
    val vm: CreateViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val blokList by vm.blokList.collectAsStateWithLifecycle()
    val ukuranKertas by vm.ukuranKertas.collectAsStateWithLifecycle()
    val marginDok by vm.margin.collectAsStateWithLifecycle()
    val ukuranFont by vm.ukuranFont.collectAsStateWithLifecycle()
    val sedangEkspor by vm.sedangEkspor.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val selesai by vm.selesai.collectAsStateWithLifecycle()
    val uriHasil by vm.uriHasil.collectAsStateWithLifecycle()
    val konfirmasiBaru by vm.konfirmasiDokumenBaru.collectAsStateWithLifecycle()

    var showAddSheet by remember { mutableStateOf(false) }
    var showSettingsMenu by remember { mutableStateOf(false) }

    val createDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) vm.ekspor(context, uri)
    }

    LaunchedEffect(error) {
        if (error != null) {
            snackbarHostState.showSnackbar(error ?: "")
            vm.resetError()
        }
    }

    LaunchedEffect(selesai) {
        if (selesai && uriHasil != null) {
            val result = snackbarHostState.showSnackbar(
                message = "PDF berhasil dibuat",
                actionLabel = "Buka",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uriHasil, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(intent) }
            }
            vm.resetSelesai()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Buat PDF") },
                navigationIcon = {
                    IconButton(onClick = onKembali) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "Kembali")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        createDocLauncher.launch("dokumen.pdf")
                    }) {
                        Text("Simpan")
                    }
                    if (uriHasil != null) {
                        IconButton(onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uriHasil)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Bagikan PDF")) }
                        }) {
                            Icon(painterResource(R.drawable.ic_share), contentDescription = "Bagikan")
                        }
                    }
                    Box {
                        IconButton(onClick = { showSettingsMenu = true }) {
                            Icon(painterResource(R.drawable.ic_more), contentDescription = "Pengaturan")
                        }
                        DropdownMenu(
                            expanded = showSettingsMenu,
                            onDismissRequest = { showSettingsMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Ukuran Kertas: ${ukuranKertas.name}") },
                                onClick = {
                                    val next = if (ukuranKertas == UkuranKertas.A4) UkuranKertas.LETTER else UkuranKertas.A4
                                    vm.setUkuranKertas(next)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    val label = when (marginDok) {
                                        MarginDokumen.KECIL -> "Kecil"
                                        MarginDokumen.SEDANG -> "Sedang"
                                        MarginDokumen.BESAR -> "Besar"
                                    }
                                    Text("Margin: $label")
                                },
                                onClick = {
                                    val next = when (marginDok) {
                                        MarginDokumen.KECIL -> MarginDokumen.SEDANG
                                        MarginDokumen.SEDANG -> MarginDokumen.BESAR
                                        MarginDokumen.BESAR -> MarginDokumen.KECIL
                                    }
                                    vm.setMargin(next)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    val label = when (ukuranFont) {
                                        UkuranFontDasar.KECIL -> "Kecil"
                                        UkuranFontDasar.SEDANG -> "Sedang"
                                        UkuranFontDasar.BESAR -> "Besar"
                                    }
                                    Text("Ukuran Font: $label")
                                },
                                onClick = {
                                    val next = when (ukuranFont) {
                                        UkuranFontDasar.KECIL -> UkuranFontDasar.SEDANG
                                        UkuranFontDasar.SEDANG -> UkuranFontDasar.BESAR
                                        UkuranFontDasar.BESAR -> UkuranFontDasar.KECIL
                                    }
                                    vm.setUkuranFont(next)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Dokumen Baru") },
                                onClick = {
                                    showSettingsMenu = false
                                    vm.mintaDokumenBaru()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddSheet = true }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Tambah Blok")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            if (blokList.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Tekan + untuk menambah blok",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.imePadding()
                ) {
                    items(blokList, key = { it.id }) { blok ->
                        BlokCard(
                            blok = blok,
                            isFirst = blok.id == blokList.first().id,
                            isLast = blok.id == blokList.last().id,
                            onNaik = { vm.naikkan(blok.id) },
                            onTurun = { vm.turunkan(blok.id) },
                            onHapus = { vm.hapusBlok(blok.id) },
                            onUpdateTeks = { vm.updateBlok(blok.id) { it.copy(teks = it.teks.let { _ -> it.teks }) } },
                            onTeksChange = { t -> vm.updateBlok(blok.id) { it.copy(teks = t) } },
                            onToggleTebal = { vm.updateBlok(blok.id) { it.copy(tebal = !it.tebal) } },
                            onToggleMiring = { vm.updateBlok(blok.id) { it.copy(miring = !it.miring) } },
                            onRataChange = { r -> vm.updateBlok(blok.id) { it.copy(rata = r) } },
                            onPilihGambar = { uri -> vm.updateBlok(blok.id) { it.copy(uriGambar = uri.toString()) } }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }

            if (sedangEkspor) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    }

    if (showAddSheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showAddSheet = false },
            sheetState = sheetState,
            windowInsets = WindowInsets(0)
        ) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    "Tambah Blok",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                val jenisList = listOf(
                    JenisBlok.JUDUL to "Judul",
                    JenisBlok.SUB_JUDUL to "Sub-judul",
                    JenisBlok.PARAGRAF to "Paragraf",
                    JenisBlok.POIN to "Poin",
                    JenisBlok.GAMBAR to "Gambar"
                )
                jenisList.forEach { (jenis, label) ->
                    ListItem(
                        headlineContent = { Text(label) },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        supportingContent = {
                            when (jenis) {
                                JenisBlok.JUDUL -> Text("Teks besar di awal bagian")
                                JenisBlok.SUB_JUDUL -> Text("Teks menengah untuk sub-bagian")
                                JenisBlok.PARAGRAF -> Text("Teks biasa")
                                JenisBlok.POIN -> Text("Item dengan bullet •")
                                JenisBlok.GAMBAR -> Text("Sisipkan gambar dari galeri")
                            }
                        }
                    )
                    TextButton(
                        onClick = {
                            vm.tambahBlok(jenis)
                            showAddSheet = false
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    ) { Text("Tambah ${label}") }
                }
            }
        }
    }

    if (konfirmasiBaru) {
        AlertDialog(
            onDismissRequest = { vm.batalDokumenBaru() },
            title = { Text("Dokumen Baru") },
            text = { Text("Semua blok akan dihapus. Lanjutkan?") },
            confirmButton = {
                Button(onClick = { vm.dokumenBaru() }) { Text("Hapus Draft") }
            },
            dismissButton = {
                TextButton(onClick = { vm.batalDokumenBaru() }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BlokCard(
    blok: BlocEntry,
    isFirst: Boolean,
    isLast: Boolean,
    onNaik: () -> Unit,
    onTurun: () -> Unit,
    onHapus: () -> Unit,
    onUpdateTeks: () -> Unit,
    onTeksChange: (String) -> Unit,
    onToggleTebal: () -> Unit,
    onToggleMiring: () -> Unit,
    onRataChange: (RataBlok) -> Unit,
    onPilihGambar: (Uri) -> Unit
) {
    val context = LocalContext.current

    val gambarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onPilihGambar(uri)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                val chipLabel = when (blok.jenis) {
                    JenisBlok.JUDUL -> "Judul"
                    JenisBlok.SUB_JUDUL -> "Sub-judul"
                    JenisBlok.PARAGRAF -> "Paragraf"
                    JenisBlok.POIN -> "Poin"
                    JenisBlok.GAMBAR -> "Gambar"
                }
                AssistChip(onClick = {}, label = { Text(chipLabel) })
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onNaik, enabled = !isFirst) {
                    Icon(painterResource(R.drawable.ic_up), contentDescription = "Naik")
                }
                IconButton(onClick = onTurun, enabled = !isLast) {
                    Icon(painterResource(R.drawable.ic_down), contentDescription = "Turun")
                }
                IconButton(onClick = onHapus) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = "Hapus")
                }
            }

            if (blok.jenis == JenisBlok.GAMBAR) {
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = { gambarLauncher.launch("image/*") },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (blok.uriGambar == null) "Pilih Gambar" else "Ganti Gambar")
                }
                if (blok.uriGambar != null) {
                    Spacer(Modifier.height(8.dp))
                    val bmp = remember(blok.uriGambar) {
                        runCatching {
                            ImageDecoder.decodeBitmap(
                                ImageDecoder.createSource(context.contentResolver, Uri.parse(blok.uriGambar))
                            )
                        }.getOrNull()
                    }
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = blok.teks,
                    onValueChange = onTeksChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            when (blok.jenis) {
                                JenisBlok.JUDUL -> "Judul dokumen..."
                                JenisBlok.SUB_JUDUL -> "Sub-judul..."
                                JenisBlok.PARAGRAF -> "Tulis paragraf..."
                                JenisBlok.POIN -> "Tulis poin..."
                                else -> ""
                            }
                        )
                    },
                    minLines = if (blok.jenis == JenisBlok.PARAGRAF) 3 else 1
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconToggleButton(checked = blok.tebal, onCheckedChange = { onToggleTebal() }) {
                        Text("B", fontWeight = FontWeight.Bold)
                    }
                    IconToggleButton(checked = blok.miring, onCheckedChange = { onToggleMiring() }) {
                        Text("I", fontStyle = FontStyle.Italic)
                    }
                    Spacer(Modifier.width(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        val rataOptions = listOf(RataBlok.KIRI to "Ki", RataBlok.TENGAH to "Te", RataBlok.KANAN to "Ka")
                        rataOptions.forEachIndexed { idx, (rata, label) ->
                            SegmentedButton(
                                selected = blok.rata == rata,
                                onClick = { onRataChange(rata) },
                                shape = SegmentedButtonDefaults.itemShape(idx, rataOptions.size),
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
    }
}
