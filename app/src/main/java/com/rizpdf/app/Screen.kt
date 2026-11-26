package com.rizpdf.app

sealed class Screen {
    object Beranda : Screen()
    object Alat : Screen()
    data class Reader(val uri: String, val nama: String, val halamanAwal: Int = 0) : Screen()
    object GambarKePdf : Screen()
    data class PdfKeGambar(
        val uri: String = "",
        val nama: String = "",
        val jumlahHalaman: Int = 0,
        val halamanSaat: Int = 0
    ) : Screen()
    object BuatPdf : Screen()
}
