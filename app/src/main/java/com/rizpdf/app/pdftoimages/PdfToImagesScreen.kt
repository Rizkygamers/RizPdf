package com.rizpdf.app.pdftoimages

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizpdf.app.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfToImagesScreen(
    navigateBack: () -> Unit,
    initUri: String = "",
    initNama: String = "",
    initJumlah: Int = 0,
    initHalamanSaat: Int = -1
) {
    val vm: PdfToImagesViewModel = viewModel()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val uri by vm.uri.collectAsState()
    val namaFile by vm.namaFile.collectAsState()
    val jumlahHalaman by vm.jumlahHalaman.collectAsState()
    val pilihanHalaman by vm.pilihanHalaman.collectAsState()
    val dari by vm.dari.collectAsState()
    val sampai by vm.sampai.collectAsState()
    val format by vm.format.collectAsState()
    val kualitas by vm.kualitas.collectAsState()
    val resolusi by vm.resolusi.collectAsState()
    val sedangEkspor by vm.sedangEkspor.collectAsState()
    val progress by vm.progress.collectAsState()
    val selesai by vm.selesai.collectAsState()
    val uriHasilList by vm.uriHasilList.collectAsState()
    val error by vm.error.collectAsState()

    LaunchedEffect(initUri) {
        if (initUri.isNotEmpty()) {
            if (initHalamanSaat >= 0) {
                vm.initDariReader(initUri, initNama, initHalamanSaat, initJumlah)
            } else {
                vm.initDenganUri(initUri, initNama, initJumlah)
            }
        }
    }

    LaunchedEffect(selesai) {
        if (selesai && uriHasilList.isNotEmpty()) {
            val n = uriHasilList.size
            val result = snackbarHostState.showSnackbar(
                message = "$n gambar tersimpan di Pictures/Riz Pdf",
                actionLabel = "Bagikan"
            )
            if (result == SnackbarResult.ActionPerformed) {
                val shareIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uriHasilList))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Bagikan gambar"))
            }
        }
    }

    LaunchedEffect(error) {
        if (error != null) snackbarHostState.showSnackbar(error!!)
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val nama = pickedUri.lastPathSegment?.substringAfterLast('/')
                ?: pickedUri.toString()
            val jumlah = try {
                android.graphics.pdf.PdfRenderer(
                    context.contentResolver.openFileDescriptor(pickedUri, "r")!!
                ).use { it.pageCount }
            } catch (e: Exception) { 0 }
            vm.initDenganUri(pickedUri.toString(), nama, jumlah)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PDF ke Gambar") },
                navigationIcon = {
                    IconButton(onClick = navigateBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "Kembali")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (uri == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "Pilih file PDF untuk diekspor menjadi gambar.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = { openDocLauncher.launch(arrayOf("application/pdf")) }) {
                            Text("Pilih PDF")
                        }
                    }
                }
            } else {
                Text(namaFile, style = MaterialTheme.typography.titleMedium)

                Text("Halaman", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PilihanHalaman.entries.forEachIndexed { index, pilihan ->
                        SegmentedButton(
                            selected = pilihanHalaman == pilihan,
                            onClick = { vm.setPilihanHalaman(pilihan) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = PilihanHalaman.entries.size
                            ),
                            label = {
                                Text(
                                    when (pilihan) {
                                        PilihanHalaman.SEMUA -> "Semua"
                                        PilihanHalaman.RENTANG -> "Rentang"
                                        PilihanHalaman.HALAMAN_INI -> "Halaman ini"
                                    }
                                )
                            }
                        )
                    }
                }

                if (pilihanHalaman == PilihanHalaman.RENTANG) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = dari.toString(),
                            onValueChange = { vm.setDari(it.toIntOrNull() ?: dari) },
                            label = { Text("Dari") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = sampai.toString(),
                            onValueChange = { vm.setSampai(it.toIntOrNull() ?: sampai) },
                            label = { Text("Sampai") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    if (jumlahHalaman > 0) {
                        Text(
                            "Total halaman: $jumlahHalaman",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("Format", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    FormatGambar.entries.forEachIndexed { index, fmt ->
                        SegmentedButton(
                            selected = format == fmt,
                            onClick = { vm.setFormat(fmt) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = FormatGambar.entries.size
                            ),
                            label = { Text(fmt.name) }
                        )
                    }
                }

                if (format == FormatGambar.JPEG) {
                    Text("Kualitas: $kualitas%", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = kualitas.toFloat(),
                        onValueChange = { vm.setKualitas(it.toInt()) },
                        valueRange = 60f..100f,
                        steps = 39,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Resolusi", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = resolusi == Resolusi.NORMAL_150,
                        onClick = { vm.setResolusi(Resolusi.NORMAL_150) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        label = { Text("Normal (150 dpi)") }
                    )
                    SegmentedButton(
                        selected = resolusi == Resolusi.TINGGI_300,
                        onClick = { vm.setResolusi(Resolusi.TINGGI_300) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        label = { Text("Tinggi (300 dpi)") }
                    )
                }

                if (sedangEkspor) {
                    val total = when (pilihanHalaman) {
                        PilihanHalaman.SEMUA -> jumlahHalaman
                        PilihanHalaman.RENTANG -> (sampai - dari + 1).coerceAtLeast(1)
                        PilihanHalaman.HALAMAN_INI -> 1
                    }
                    Text(
                        "Mengekspor halaman ${progress + 1} dari $total...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { if (total > 0) progress.toFloat() / total else 0f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { vm.batalkan() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Batal")
                    }
                } else {
                    Button(
                        onClick = { vm.ekspor(context) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !sedangEkspor
                    ) {
                        Text("Ekspor")
                    }
                }
            }
        }
    }
}
