package com.rizpdf.app.data

import kotlinx.serialization.Serializable

@Serializable
data class RecentEntry(
    val uri: String,
    val nama: String,
    val jumlahHalaman: Int,
    val halamanTerakhir: Int = 0,
    val offsetHalaman: Float = 0f,
    val terakhirDibuka: Long = 0L,
    val bisaDibukaUlang: Boolean = true
)
