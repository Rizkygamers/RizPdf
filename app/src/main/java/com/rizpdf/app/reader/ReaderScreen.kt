package com.rizpdf.app.reader

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizpdf.app.R
import com.rizpdf.app.Screen
import com.rizpdf.app.data.TemaBaca
import com.rizpdf.app.ui.components.ErrorScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uri: String,
    nama: String,
    halamanAwal: Int,
    onKembali: () -> Unit,
    navigateTo: (Screen) -> Unit
) {
    val vm: ReaderViewModel = viewModel(key = uri)
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val ukuranHalaman by vm.ukuranHalaman.collectAsStateWithLifecycle()
    val halamanSaat by vm.halamanSaat.collectAsStateWithLifecycle()
    val offsetHalaman by vm.offsetHalaman.collectAsStateWithLifecycle()
    val zoom by vm.zoom.collectAsStateWithLifecycle()
    val sedangMuat by vm.sedangMuat.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val temaBaca by vm.temaBaca.collectAsStateWithLifecycle()
    val kecerahan by vm.kecerahan.collectAsStateWithLifecycle()
    val modeHorizontal by vm.modeHorizontal.collectAsStateWithLifecycle()
    val snackbarPulih by vm.snackbarPulih.collectAsStateWithLifecycle()
    val renderedPages by vm.renderedPages.collectAsStateWithLifecycle()

    var tampilkanBar by remember { mutableStateOf(true) }
    var tampilkanModeBaca by remember { mutableStateOf(false) }
    var tampilkanDialogHalaman by remember { mutableStateOf(false) }
    var tampilkanMenu by remember { mutableStateOf(false) }
    var jumpTarget by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(uri) {
        vm.init(uri, nama, halamanAwal, context)
    }

    LaunchedEffect(snackbarPulih) {
        val hal = snackbarPulih ?: return@LaunchedEffect
        snackbarHostState.showSnackbar("Lanjut dari halaman $hal")
        vm.snackbarDitampilkan()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                scope.launch { vm.simpanPosisiSegera() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(view, kecerahan) {
        val window = (context as? Activity)?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val lp = window.attributes
            lp.screenBrightness = if (kecerahan < 0f) {
                WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            } else {
                kecerahan.coerceIn(0.05f, 1f)
            }
            window.attributes = lp
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = window.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = lp
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val keluarReader: () -> Unit = {
        scope.launch {
            vm.simpanPosisiSegera()
            onKembali()
        }
    }

    BackHandler(onBack = keluarReader)

    val bgColor = when (temaBaca) {
        TemaBaca.NORMAL -> Color(0xFFF5F5F5)
        TemaBaca.SEPIA -> Color(0xFFF4ECD8)
        TemaBaca.GELAP -> Color(0xFF1A1A1A)
        TemaBaca.HITAM -> Color.Black
    }

    val colorFilter = remember(temaBaca) { colorFilterFor(temaBaca) }

    if (error != null) {
        ErrorScreen(pesan = error!!, onKembali = onKembali)
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        if (sedangMuat) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else if (ukuranHalaman.isNotEmpty()) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
                var panX by remember { mutableFloatStateOf(0f) }
                var panY by remember { mutableFloatStateOf(0f) }
                val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                    val newZoom = (zoom * zoomChange).coerceIn(1f, 3f)
                    vm.setZoom(newZoom)
                    if (newZoom > 1f) {
                        val maxPan = (widthPx * (newZoom - 1f)) / 2f
                        panX = (panX + panChange.x).coerceIn(-maxPan, maxPan)
                        panY = (panY + panChange.y).coerceIn(-maxPan, maxPan)
                    } else {
                        panX = 0f
                        panY = 0f
                    }
                }

                val gestureMod = Modifier
                    .fillMaxSize()
                    .transformable(state = transformState, enabled = zoom > 1f)
                    .pointerInput(zoom) {
                        detectTapGestures(
                            onTap = { tampilkanBar = !tampilkanBar },
                            onDoubleTap = {
                                if (zoom > 1.05f) {
                                    vm.setZoom(1f)
                                    panX = 0f
                                    panY = 0f
                                } else {
                                    vm.setZoom(2f)
                                }
                            }
                        )
                    }
                    .graphicsLayer(
                        scaleX = zoom,
                        scaleY = zoom,
                        translationX = panX,
                        translationY = panY
                    )

                if (modeHorizontal) {
                    val pagerState = rememberPagerState(
                        initialPage = halamanSaat.coerceIn(0, ukuranHalaman.size - 1),
                        pageCount = { ukuranHalaman.size }
                    )
                    LaunchedEffect(halamanSaat) {
                        if (pagerState.currentPage != halamanSaat && !pagerState.isScrollInProgress) {
                            pagerState.scrollToPage(halamanSaat)
                        }
                    }
                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.currentPage }.collect { page ->
                            vm.setHalaman(page, 0f)
                            vm.updateVisiblePages(page, page, widthPx)
                        }
                    }
                    LaunchedEffect(pagerState.isScrollInProgress) {
                        if (pagerState.isScrollInProgress) tampilkanBar = false
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = gestureMod
                    ) { page ->
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfPageView(
                                size = ukuranHalaman[page],
                                bitmap = renderedPages[page],
                                colorFilter = colorFilter
                            )
                        }
                    }
                } else {
                    val listState = rememberLazyListState(initialFirstVisibleItemIndex = halamanAwal)
                    var restored by remember { mutableStateOf(false) }
                    LaunchedEffect(ukuranHalaman.size) {
                        if (!restored && ukuranHalaman.isNotEmpty()) {
                            restored = true
                            val idx = halamanSaat.coerceIn(0, ukuranHalaman.size - 1)
                            val approxPx = (widthPx * (ukuranHalaman[idx].height / ukuranHalaman[idx].width.coerceAtLeast(1f)) * offsetHalaman).toInt()
                            listState.scrollToItem(idx, approxPx)
                            vm.updateVisiblePages(idx, (idx + 2).coerceAtMost(ukuranHalaman.size - 1), widthPx)
                        }
                    }
                    LaunchedEffect(listState, zoom) {
                        snapshotFlow {
                            val layoutInfo = listState.layoutInfo
                            val first = layoutInfo.visibleItemsInfo.firstOrNull()
                            val last = layoutInfo.visibleItemsInfo.lastOrNull()
                            Triple(first?.index ?: 0, last?.index ?: 0, first)
                        }.collect { (firstIdx, lastIdx, firstItem) ->
                            val offsetFrac = if (firstItem != null && firstItem.size > 0) {
                                (-firstItem.offset).toFloat() / firstItem.size.toFloat()
                            } else 0f
                            vm.setHalaman(firstIdx, offsetFrac)
                            vm.updateVisiblePages(firstIdx, lastIdx, widthPx)
                        }
                    }
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress) tampilkanBar = false
                    }
                    LaunchedEffect(jumpTarget) {
                        val target = jumpTarget ?: return@LaunchedEffect
                        listState.scrollToItem(target.coerceIn(0, ukuranHalaman.size - 1))
                        jumpTarget = null
                    }

                    LazyColumn(
                        state = listState,
                        modifier = gestureMod,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ukuranHalaman.size, key = { it }) { page ->
                            PdfPageView(
                                size = ukuranHalaman[page],
                                bitmap = renderedPages[page],
                                colorFilter = colorFilter
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = tampilkanBar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                ),
                title = {
                    Text(nama, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = keluarReader) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = "Kembali")
                    }
                },
                actions = {
                    IconButton(onClick = { tampilkanModeBaca = true }) {
                        Icon(painterResource(R.drawable.ic_palette), contentDescription = "Mode Baca")
                    }
                    Box {
                        IconButton(onClick = { tampilkanMenu = true }) {
                            Icon(painterResource(R.drawable.ic_more), contentDescription = "Menu")
                        }
                        DropdownMenu(
                            expanded = tampilkanMenu,
                            onDismissRequest = { tampilkanMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Bagikan") },
                                onClick = {
                                    tampilkanMenu = false
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(uri))
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(intent, "Bagikan PDF"))
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Simpan sebagai gambar") },
                                onClick = {
                                    tampilkanMenu = false
                                    navigateTo(
                                        Screen.PdfKeGambar(
                                            uri = uri,
                                            nama = nama,
                                            jumlahHalaman = ukuranHalaman.size,
                                            halamanSaat = halamanSaat
                                        )
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Ke halaman...") },
                                onClick = {
                                    tampilkanMenu = false
                                    tampilkanDialogHalaman = true
                                }
                            )
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = tampilkanBar && ukuranHalaman.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { tampilkanDialogHalaman = true }) {
                        Text("${halamanSaat + 1} / ${ukuranHalaman.size}")
                    }
                    Spacer(Modifier.width(8.dp))
                    if (ukuranHalaman.size > 1) {
                        Slider(
                            value = halamanSaat.toFloat(),
                            onValueChange = { target ->
                                val idx = target.toInt()
                                vm.setHalaman(idx, 0f)
                                jumpTarget = idx
                            },
                            valueRange = 0f..(ukuranHalaman.size - 1).toFloat(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 64.dp)
        )
    }

    if (tampilkanModeBaca) {
        ModalBottomSheet(onDismissRequest = { tampilkanModeBaca = false }) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Mode Baca", style = MaterialTheme.typography.titleMedium)

                Text("Tema Halaman", style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val items = listOf(
                        TemaBaca.NORMAL to "Normal",
                        TemaBaca.SEPIA to "Sepia",
                        TemaBaca.GELAP to "Gelap",
                        TemaBaca.HITAM to "AMOLED"
                    )
                    items.forEachIndexed { idx, (tema, label) ->
                        SegmentedButton(
                            selected = temaBaca == tema,
                            onClick = { vm.setTemaBaca(tema) },
                            shape = SegmentedButtonDefaults.itemShape(idx, items.size)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Kecerahan Layar", style = MaterialTheme.typography.labelLarge)
                    if (kecerahan >= 0f) {
                        TextButton(onClick = { vm.setKecerahan(-1f) }) {
                            Text("Otomatis")
                        }
                    }
                }
                Slider(
                    value = if (kecerahan < 0f) 0.5f else kecerahan,
                    onValueChange = { vm.setKecerahan(it) },
                    valueRange = 0.05f..1f
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Geser Horizontal per Halaman")
                    Switch(
                        checked = modeHorizontal,
                        onCheckedChange = { vm.setModeHorizontal(it) }
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (tampilkanDialogHalaman) {
        var inputHal by remember { mutableStateOf((halamanSaat + 1).toString()) }
        AlertDialog(
            onDismissRequest = { tampilkanDialogHalaman = false },
            title = { Text("Ke halaman") },
            text = {
                OutlinedTextField(
                    value = inputHal,
                    onValueChange = { inputHal = it.filter { c -> c.isDigit() } },
                    label = { Text("Nomor halaman (1–${ukuranHalaman.size})") },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = (inputHal.toIntOrNull() ?: 1).coerceIn(1, ukuranHalaman.size) - 1
                    vm.setHalaman(target, 0f)
                    jumpTarget = target
                    tampilkanDialogHalaman = false
                }) { Text("Buka") }
            },
            dismissButton = {
                TextButton(onClick = { tampilkanDialogHalaman = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun PdfPageView(
    size: PdfPageSource.PageSize,
    bitmap: Bitmap?,
    colorFilter: ColorFilter?
) {
    val ratio = (size.width / size.height.coerceAtLeast(1f)).coerceIn(0.2f, 5f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(ratio)
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator()
        }
    }
}

private fun colorFilterFor(tema: TemaBaca): ColorFilter? = when (tema) {
    TemaBaca.NORMAL -> null
    TemaBaca.SEPIA -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    TemaBaca.GELAP -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -0.85f, 0f, 0f, 0f, 225f,
                0f, -0.85f, 0f, 0f, 225f,
                0f, 0f, -0.85f, 0f, 225f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
    TemaBaca.HITAM -> ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    )
}
