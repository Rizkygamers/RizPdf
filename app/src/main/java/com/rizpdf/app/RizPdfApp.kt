package com.rizpdf.app

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.rizpdf.app.create.CreateScreen
import com.rizpdf.app.home.HomeScreen
import com.rizpdf.app.imagetopdf.ImageToPdfScreen
import com.rizpdf.app.pdftoimages.PdfToImagesScreen
import com.rizpdf.app.reader.ReaderScreen
import com.rizpdf.app.ui.ToolsScreen

@Composable
fun RizPdfApp(
    currentScreen: Screen,
    onNavigate: (Screen) -> Unit
) {
    val showNav = currentScreen is Screen.Beranda || currentScreen is Screen.Alat

    Scaffold(
        bottomBar = {
            if (showNav) {
                NavigationBar {
                    NavigationBarItem(
                        selected = currentScreen is Screen.Beranda,
                        onClick = { onNavigate(Screen.Beranda) },
                        icon = { Icon(painterResource(R.drawable.ic_home), contentDescription = null) },
                        label = { Text("Beranda") }
                    )
                    NavigationBarItem(
                        selected = currentScreen is Screen.Alat,
                        onClick = { onNavigate(Screen.Alat) },
                        icon = { Icon(painterResource(R.drawable.ic_tools), contentDescription = null) },
                        label = { Text("Alat") }
                    )
                }
            }
        }
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (currentScreen) {
            is Screen.Beranda -> HomeScreen(
                modifier = modifier,
                navigateTo = onNavigate
            )
            is Screen.Alat -> ToolsScreen(
                modifier = modifier,
                navigateTo = onNavigate
            )
            is Screen.Reader -> ReaderScreen(
                uri = currentScreen.uri,
                nama = currentScreen.nama,
                halamanAwal = currentScreen.halamanAwal,
                onKembali = { onNavigate(Screen.Beranda) },
                navigateTo = onNavigate
            )
            is Screen.GambarKePdf -> ImageToPdfScreen(
                onKembali = { onNavigate(Screen.Alat) }
            )
            is Screen.PdfKeGambar -> PdfToImagesScreen(
                navigateBack = { onNavigate(Screen.Alat) },
                initUri = currentScreen.uri,
                initNama = currentScreen.nama,
                initJumlah = currentScreen.jumlahHalaman,
                initHalamanSaat = if (currentScreen.uri.isEmpty()) -1 else currentScreen.halamanSaat
            )
            is Screen.BuatPdf -> CreateScreen(
                onKembali = { onNavigate(Screen.Alat) }
            )
        }
    }
}
