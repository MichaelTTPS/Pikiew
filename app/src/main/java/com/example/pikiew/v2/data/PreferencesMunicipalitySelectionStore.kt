package com.example.pikiew.v2.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pikiew.v2.domain.MunicipalitySelectionStore
import kotlinx.coroutines.flow.first

private val Context.municipalityPreferences by preferencesDataStore(
    name = "pikiew_v2_preferences"
)

class PreferencesMunicipalitySelectionStore(context: Context) : MunicipalitySelectionStore {
    private val dataStore = context.applicationContext.municipalityPreferences
    private val selectionKey = stringPreferencesKey("selected_municipality_id")

    override suspend fun read(): String? = dataStore.data.first()[selectionKey]

    override suspend fun save(id: String) {
        dataStore.edit { it[selectionKey] = id }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(selectionKey) }
    }
}
