package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.BusinessSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "cable_khata_prefs")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val BUSINESS_ADDRESS = stringPreferencesKey("business_address")
        val RECEIPT_FOOTER = stringPreferencesKey("receipt_footer")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val settings: Flow<BusinessSettings> = context.settingsDataStore.data.map { prefs ->
        BusinessSettings(
            businessName = prefs[Keys.BUSINESS_NAME]?.takeIf { it.isNotBlank() } ?: "Khancable Billing book",
            businessPhone = prefs[Keys.BUSINESS_PHONE].orEmpty(),
            businessAddress = prefs[Keys.BUSINESS_ADDRESS].orEmpty(),
            receiptFooter = prefs[Keys.RECEIPT_FOOTER]?.takeIf { it.isNotBlank() } ?: "Thank you for your timely payment!",
            language = prefs[Keys.APP_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH
        )
    }

    suspend fun updateBusinessSettings(
        businessName: String,
        businessPhone: String,
        businessAddress: String,
        receiptFooter: String
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.BUSINESS_NAME] = businessName.trim().ifBlank { "Khancable Billing book" }
            prefs[Keys.BUSINESS_PHONE] = businessPhone.trim()
            prefs[Keys.BUSINESS_ADDRESS] = businessAddress.trim()
            prefs[Keys.RECEIPT_FOOTER] = receiptFooter.trim().ifBlank { "Thank you for your timely payment!" }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.name
        }
    }
}
