package com.rizpdf.app.home

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rizpdf.app.Screen
import com.rizpdf.app.data.RecentEntry
import com.rizpdf.app.data.RecentStore
import com.rizpdf.app.ui.components.EmptyState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier, navigateTo: (Screen) -> Unit) {
    val homeViewModel: HomeViewModel = viewModel()
    val context = LocalContext.current
    val recentList by homeViewModel.recentList.collectAsStateWithLifecycle()
    val thumbnails by homeViewModel.thumbnails.collectAsStateWithLifecycle()

    var errorPesan by remember { mutableStateOf<String?>(null) }
    var entryError by remember { mutableStateOf<RecentEntry?>(null) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            homeViewModel.bukaPdf(uri, context) { uriStr, nama ->
                navigateTo(Screen.Reader(uriStr, nama))
            }
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            LargeTopAppBar(
                title = { Text("Riz Pdf") },
                colors = TopAppBarDefaults.largeTopAppBarColors()
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { launcher.launch(arrayOf("application/pdf")) },
                icon = { Text("+", style = MaterialTheme.typography.titleLarge) },
                text = { Text("Buka PDF") }
            )
        }
    ) { innerPadding ->
        if (recentList.isEmpty()) {
            EmptyState("Belum ada PDF yang dibuka")
        } else {
            LazyColumn(contentPadding = innerPadding) {
                items(recentList, key = { it.uri }) { entry ->
                    LaunchedEffect(entry.uri) {
                        homeViewModel.loadThumbnail(entry, context)
                    }

                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart ||
                                value == SwipeToDismissBoxValue.StartToEnd
                            ) {
                                homeViewModel.hapusDariRecent(entry, context)
                                true
                            } else false
                        }
                    )

                    SwipeToDismissBox(
                        state = dismissState,
                        backgroundContent = {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text(
                                    "Hapus",
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    ) {
                        RecentItem(
                            entry = entry,
                            thumbnail = thumbnails[entry.uri],
                            onKlik = {
                                homeViewModel.bukaRecentEntry(
                                    entry, context,
                                    onNavigate = { uriStr, nama ->
                                        navigateTo(Screen.Reader(uriStr, nama, entry.halamanTerakhir))
                                    },
                                    onError = { pesan ->
                                        errorPesan = pesan
                                        entryError = entry
                                    }
                                )
                            },
                            onBagikan = { homeViewModel.bagikan(entry.uri, context) },
                            onHapus = { homeViewModel.hapusDariRecent(entry, context) }
                        )
                    }
                }
            }
        }
    }

    if (errorPesan != null) {
        AlertDialog(
            onDismissRequest = { errorPesan = null; entryError = null },
            title = { Text("Tidak Dapat Dibuka") },
            text = { Text(errorPesan ?: "") },
            confirmButton = {
                TextButton(onClick = {
                    entryError?.let { homeViewModel.hapusDariRecent(it, context) }
                    errorPesan = null
                    entryError = null
                }) { Text("Hapus dari Riwayat") }
            },
            dismissButton = {
                TextButton(onClick = { errorPesan = null; entryError = null }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun RecentItem(
    entry: RecentEntry,
    thumbnail: Bitmap?,
    onKlik: () -> Unit,
    onBagikan: () -> Unit,
    onHapus: () -> Unit
) {
    var menuTerbuka by remember { mutableStateOf(false) }

    Card(
        onClick = onKlik,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        colors = CardDefaults.cardColors()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 60.dp, height = 80.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
                if (!entry.bisaDibukaUlang) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .align(Alignment.BottomEnd)
                            .background(MaterialTheme.colorScheme.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "🔒",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.nama,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Hal. ${entry.halamanTerakhir + 1} dari ${entry.jumlahHalaman}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                if (entry.jumlahHalaman > 0) {
                    LinearProgressIndicator(
                        progress = { (entry.halamanTerakhir + 1f) / entry.jumlahHalaman.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatWaktu(entry.terakhirDibuka),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menuTerbuka = true }) {
                    Text("⋮", style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = menuTerbuka, onDismissRequest = { menuTerbuka = false }) {
                    DropdownMenuItem(
                        text = { Text("Buka") },
                        onClick = { menuTerbuka = false; onKlik() }
                    )
                    DropdownMenuItem(
                        text = { Text("Bagikan") },
                        onClick = { menuTerbuka = false; onBagikan() }
                    )
                    DropdownMenuItem(
                        text = { Text("Hapus") },
                        onClick = { menuTerbuka = false; onHapus() }
                    )
                }
            }
        }
    }
}

private fun formatWaktu(ts: Long): String {
    if (ts == 0L) return ""
    val selisih = System.currentTimeMillis() - ts
    val menit = selisih / 60_000
    val jam = selisih / 3_600_000
    return when {
        menit < 1 -> "Baru saja"
        menit < 60 -> "$menit menit lalu"
        jam < 24 -> "$jam jam lalu"
        else -> SimpleDateFormat("dd MMM yyyy", Locale("id")).format(Date(ts))
    }
}
