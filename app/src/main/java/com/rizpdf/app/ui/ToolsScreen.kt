package com.rizpdf.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rizpdf.app.R
import com.rizpdf.app.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsScreen(modifier: Modifier = Modifier, navigateTo: (Screen) -> Unit) {
    Scaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text("Alat") }) }
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).padding(horizontal = 16.dp, vertical = 8.dp)) {
            AlatCard(
                judul = "Gambar ke PDF",
                deskripsi = "Ubah foto atau gambar menjadi PDF",
                ikonRes = R.drawable.ic_image,
                onClick = { navigateTo(Screen.GambarKePdf) }
            )
            AlatCard(
                judul = "PDF ke Gambar",
                deskripsi = "Ekspor halaman PDF sebagai gambar",
                ikonRes = R.drawable.ic_pdf,
                onClick = { navigateTo(Screen.PdfKeGambar()) }
            )
            AlatCard(
                judul = "Buat PDF",
                deskripsi = "Buat dokumen PDF dari teks dan gambar",
                ikonRes = R.drawable.ic_create,
                onClick = { navigateTo(Screen.BuatPdf) }
            )
        }
    }
}

@Composable
private fun AlatCard(judul: String, deskripsi: String, @DrawableRes ikonRes: Int, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(ikonRes),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(16.dp))
            Column {
                Text(judul, style = MaterialTheme.typography.titleMedium)
                Text(deskripsi, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
