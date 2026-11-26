package com.rizpdf.app.data

import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.recentDataStore by preferencesDataStore(name = "recent")
private val KEY_RECENT = stringPreferencesKey("recent_list")

class RecentStore(private val context: Context) {

    val recent: Flow<List<RecentEntry>> = context.recentDataStore.data.map { prefs ->
        val raw = prefs[KEY_RECENT] ?: return@map emptyList()
        runCatching {
            Json.decodeFromString<List<RecentEntry>>(raw)
                .sortedByDescending { it.terakhirDibuka }
                .take(50)
        }.getOrDefault(emptyList())
    }

    suspend fun upsert(entry: RecentEntry) {
        context.recentDataStore.edit { prefs ->
            val raw = prefs[KEY_RECENT] ?: "[]"
            val list = runCatching { Json.decodeFromString<List<RecentEntry>>(raw) }.getOrDefault(emptyList())
            val updated = list.filter { it.uri != entry.uri }.toMutableList()
            updated.add(0, entry)
            prefs[KEY_RECENT] = Json.encodeToString(updated.take(50))
        }
    }

    suspend fun hapus(uri: String) {
        context.recentDataStore.edit { prefs ->
            val raw = prefs[KEY_RECENT] ?: return@edit
            val list = runCatching { Json.decodeFromString<List<RecentEntry>>(raw) }.getOrDefault(emptyList())
            prefs[KEY_RECENT] = Json.encodeToString(list.filter { it.uri != uri })
        }
    }

    fun releasePersistablePermission(context: Context, uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(uri),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }
}
