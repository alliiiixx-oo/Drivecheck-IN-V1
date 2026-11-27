package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.pdf.PdfReportLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.drivecheckDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "drivecheck_preferences"
)

enum class ThemePreference {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class TechnicianPrefs(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultInspectorName: String = "",
    val defaultCity: String = "",
    val pdfReportLayout: PdfReportLayout = PdfReportLayout.DETAILED
)

class AppPreferences(private val context: Context) {
    private val keyTheme = stringPreferencesKey("theme_preference")
    private val keyInspectorName = stringPreferencesKey("default_inspector_name")
    private val keyCity = stringPreferencesKey("default_city")
    private val keyPdfLayout = stringPreferencesKey("pdf_report_layout")

    val prefsFlow: Flow<TechnicianPrefs> = context.applicationContext.drivecheckDataStore.data.map { prefs ->
        TechnicianPrefs(
            themePreference = ThemePreference.fromRaw(prefs[keyTheme]),
            defaultInspectorName = prefs[keyInspectorName].orEmpty(),
            defaultCity = prefs[keyCity].orEmpty(),
            pdfReportLayout = PdfReportLayout.fromRaw(prefs[keyPdfLayout])
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.applicationContext.drivecheckDataStore.edit { prefs ->
            prefs[keyTheme] = theme.name
        }
    }

    suspend fun setPdfReportLayout(layout: PdfReportLayout) {
        context.applicationContext.drivecheckDataStore.edit { prefs ->
            prefs[keyPdfLayout] = layout.name
        }
    }

    suspend fun saveTechnicianDefaults(inspectorName: String, city: String) {
        context.applicationContext.drivecheckDataStore.edit { prefs ->
            if (inspectorName.isNotBlank()) prefs[keyInspectorName] = inspectorName.trim()
            if (city.isNotBlank()) prefs[keyCity] = city.trim()
        }
    }
}
