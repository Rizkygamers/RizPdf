package com.rizpdf.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class TemaBaca { NORMAL, SEPIA, GELAP, HITAM }

private val Context.settingsDataStore by preferencesDataStore(name = "settings")
private val KEY_TEMA = stringPreferencesKey("tema_baca")
private val KEY_KECERAHAN = floatPreferencesKey("kecerahan")
private val KEY_HORIZONTAL = booleanPreferencesKey("mode_horizontal")

class SettingsStore(private val context: Context) {

    val temaBaca: Flow<TemaBaca> = context.settingsDataStore.data.map { prefs ->
        runCatching { TemaBaca.valueOf(prefs[KEY_TEMA] ?: "") }.getOrDefault(TemaBaca.NORMAL)
    }

    val kecerahan: Flow<Float> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_KECERAHAN] ?: -1f
    }

    val modeHorizontal: Flow<Boolean> = context.settingsDataStore.data.map { prefs ->
        prefs[KEY_HORIZONTAL] ?: false
    }

    suspend fun setTemaBaca(tema: TemaBaca) {
        context.settingsDataStore.edit { it[KEY_TEMA] = tema.name }
    }

    suspend fun setKecerahan(value: Float) {
        context.settingsDataStore.edit { it[KEY_KECERAHAN] = value }
    }

    suspend fun setModeHorizontal(value: Boolean) {
        context.settingsDataStore.edit { it[KEY_HORIZONTAL] = value }
    }
}
