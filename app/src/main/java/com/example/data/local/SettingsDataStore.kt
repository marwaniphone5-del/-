package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppSettings
import com.example.domain.CurrencyCode
import com.example.domain.YerRoundingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.taseerahDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "taseerah_settings"
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val STORE_ID = stringPreferencesKey("store_id")
        val ACTIVE_CURRENCY = stringPreferencesKey("active_currency")
        val SAR_TO_YER = doublePreferencesKey("sar_to_yer")
        val USD_TO_YER = doublePreferencesKey("usd_to_yer")
        val YER_ROUNDING = stringPreferencesKey("yer_rounding")
        val OWNER_PIN = stringPreferencesKey("owner_pin")
        val IS_SEEDED = booleanPreferencesKey("is_seeded")
    }

    val settingsFlow: Flow<AppSettings> = context.taseerahDataStore.data.map { prefs ->
        AppSettings(
            storeId = prefs[Keys.STORE_ID] ?: AppSettings.DEFAULT_STORE_ID,
            activeCurrency = CurrencyCode.fromString(prefs[Keys.ACTIVE_CURRENCY]),
            sarToYerRate = prefs[Keys.SAR_TO_YER] ?: 430.0,
            usdToYerRate = prefs[Keys.USD_TO_YER] ?: 1620.0,
            yerRounding = YerRoundingMode.fromString(prefs[Keys.YER_ROUNDING]),
            ownerPin = prefs[Keys.OWNER_PIN] ?: "1234"
        )
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun isSeeded(): Boolean {
        return context.taseerahDataStore.data.first()[Keys.IS_SEEDED] ?: false
    }

    suspend fun markSeeded() {
        context.taseerahDataStore.edit { it[Keys.IS_SEEDED] = true }
    }

    suspend fun setActiveCurrency(currency: CurrencyCode) {
        context.taseerahDataStore.edit { it[Keys.ACTIVE_CURRENCY] = currency.name }
    }

    suspend fun updateRates(sarToYer: Double, usdToYer: Double) {
        context.taseerahDataStore.edit {
            it[Keys.SAR_TO_YER] = sarToYer.coerceAtLeast(1.0)
            it[Keys.USD_TO_YER] = usdToYer.coerceAtLeast(1.0)
        }
    }

    suspend fun setYerRounding(mode: YerRoundingMode) {
        context.taseerahDataStore.edit { it[Keys.YER_ROUNDING] = mode.name }
    }

    suspend fun updateOwnerPin(newPin: String) {
        context.taseerahDataStore.edit { it[Keys.OWNER_PIN] = newPin }
    }

    suspend fun updateStoreId(storeId: String) {
        context.taseerahDataStore.edit { it[Keys.STORE_ID] = storeId.trim().ifEmpty { AppSettings.DEFAULT_STORE_ID } }
    }

    suspend fun replaceSettings(settings: AppSettings) {
        context.taseerahDataStore.edit {
            it[Keys.STORE_ID] = settings.storeId
            it[Keys.ACTIVE_CURRENCY] = settings.activeCurrency.name
            it[Keys.SAR_TO_YER] = settings.sarToYerRate
            it[Keys.USD_TO_YER] = settings.usdToYerRate
            it[Keys.YER_ROUNDING] = settings.yerRounding.name
            it[Keys.OWNER_PIN] = settings.ownerPin
        }
    }
}
