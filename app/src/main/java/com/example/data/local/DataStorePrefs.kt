package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dairyDataStore: DataStore<Preferences> by preferencesDataStore(name = "dairy_sathi_prefs")

@Serializable
data class SearchHistoryEntry(
    val query: String,
    val scope: String = "ALL",
    val savedAtMs: Long = System.currentTimeMillis()
)

class DataStorePrefs(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private val KEY_ACTIVE_FARMER_ID = stringPreferencesKey("active_farmer_id")
    private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
    private val KEY_SPOTLIGHT_DONE = booleanPreferencesKey("spotlight_done")
    private val KEY_SEARCH_HISTORY = stringPreferencesKey("search_history_json")
    private val KEY_AI_DAILY_REQ_COUNT = intPreferencesKey("ai_daily_req_count")
    private val KEY_AI_DAILY_TOK_COUNT = intPreferencesKey("ai_daily_tok_count")
    private val KEY_AI_QUOTA_DAY = stringPreferencesKey("ai_quota_day")
    private val KEY_LAST_SYNC_MS = longPreferencesKey("last_sync_ms")
    private val KEY_LAST_NIGHTLY_MS = longPreferencesKey("last_nightly_ms")
    private val KEY_PIN_HASH = stringPreferencesKey("pin_pbkdf2_hash")
    private val KEY_PIN_SALT = stringPreferencesKey("pin_pbkdf2_salt")
    private val KEY_PIN_FAIL_COUNT = intPreferencesKey("pin_fail_count")
    private val KEY_PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
    private val KEY_LAST_ACTIVE_MS = longPreferencesKey("last_app_active_ms")
    private val KEY_DEV_UNLOCKED = booleanPreferencesKey("dev_options_unlocked")
    private val KEY_FIRST_LAUNCH_MS = longPreferencesKey("first_launch_ms")
    private val KEY_NAME_BANK_REFRESH_MS = longPreferencesKey("name_bank_refresh_ms")

    val activeFarmerIdFlow: Flow<String> = context.dairyDataStore.data.map {
        it[KEY_ACTIVE_FARMER_ID] ?: LOCAL_DEFAULT_FARMER_ID
    }

    val onboardingDoneFlow: Flow<Boolean> = context.dairyDataStore.data.map {
        it[KEY_ONBOARDING_DONE] ?: false
    }

    val spotlightDoneFlow: Flow<Boolean> = context.dairyDataStore.data.map {
        it[KEY_SPOTLIGHT_DONE] ?: false
    }

    val devUnlockedFlow: Flow<Boolean> = context.dairyDataStore.data.map {
        it[KEY_DEV_UNLOCKED] ?: false
    }

    val lastSyncMsFlow: Flow<Long> = context.dairyDataStore.data.map {
        it[KEY_LAST_SYNC_MS] ?: 0L
    }

    suspend fun getActiveFarmerId(): String = activeFarmerIdFlow.first()

    suspend fun setActiveFarmerId(farmerId: String) {
        context.dairyDataStore.edit { it[KEY_ACTIVE_FARMER_ID] = farmerId }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dairyDataStore.edit {
            it[KEY_ONBOARDING_DONE] = done
            if ((it[KEY_FIRST_LAUNCH_MS] ?: 0L) == 0L) {
                it[KEY_FIRST_LAUNCH_MS] = System.currentTimeMillis()
            }
        }
    }

    suspend fun setSpotlightDone(done: Boolean) {
        context.dairyDataStore.edit { it[KEY_SPOTLIGHT_DONE] = done }
    }

    suspend fun unlockDeveloperOptions() {
        context.dairyDataStore.edit { it[KEY_DEV_UNLOCKED] = true }
    }

    suspend fun recordSyncSuccess(nowMs: Long = System.currentTimeMillis()) {
        context.dairyDataStore.edit { it[KEY_LAST_SYNC_MS] = nowMs }
    }

    suspend fun getLastNightlyMaintenanceMs(): Long = context.dairyDataStore.data.first()[KEY_LAST_NIGHTLY_MS] ?: 0L

    suspend fun setLastNightlyMaintenanceMs(ms: Long) {
        context.dairyDataStore.edit { it[KEY_LAST_NIGHTLY_MS] = ms }
    }

    suspend fun addSearchQuery(query: String, scope: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        val cutoff = System.currentTimeMillis() - 30L * 86_400_000L
        context.dairyDataStore.edit { prefs ->
            val current = prefs[KEY_SEARCH_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<SearchHistoryEntry>>(it) }.getOrNull() }
                .orEmpty()
                .filter { it.savedAtMs >= cutoff && !it.query.equals(clean, ignoreCase = true) }
            val updated = (listOf(SearchHistoryEntry(clean, scope)) + current).take(10)
            prefs[KEY_SEARCH_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun getRecentSearches(): List<SearchHistoryEntry> {
        val cutoff = System.currentTimeMillis() - 30L * 86_400_000L
        val raw = context.dairyDataStore.data.first()[KEY_SEARCH_HISTORY] ?: return emptyList()
        return runCatching { json.decodeFromString<List<SearchHistoryEntry>>(raw) }
            .getOrDefault(emptyList())
            .filter { it.savedAtMs >= cutoff }
    }

    suspend fun savePinHash(saltHex: String, hashHex: String) {
        context.dairyDataStore.edit {
            it[KEY_PIN_SALT] = saltHex
            it[KEY_PIN_HASH] = hashHex
            it[KEY_PIN_FAIL_COUNT] = 0
            it[KEY_PIN_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    suspend fun getPinCredentials(): Pair<String, String>? {
        val prefs = context.dairyDataStore.data.first()
        val salt = prefs[KEY_PIN_SALT] ?: return null
        val hash = prefs[KEY_PIN_HASH] ?: return null
        return salt to hash
    }

    suspend fun getPinFailState(): Pair<Int, Long> {
        val prefs = context.dairyDataStore.data.first()
        return (prefs[KEY_PIN_FAIL_COUNT] ?: 0) to (prefs[KEY_PIN_LOCKOUT_UNTIL_MS] ?: 0L)
    }

    suspend fun updatePinFailState(fails: Int, lockoutUntilMs: Long) {
        context.dairyDataStore.edit {
            it[KEY_PIN_FAIL_COUNT] = fails
            it[KEY_PIN_LOCKOUT_UNTIL_MS] = lockoutUntilMs
        }
    }

    suspend fun updateLastActiveMs(ms: Long = System.currentTimeMillis()) {
        context.dairyDataStore.edit { it[KEY_LAST_ACTIVE_MS] = ms }
    }

    suspend fun getLastActiveMs(): Long = context.dairyDataStore.data.first()[KEY_LAST_ACTIVE_MS] ?: 0L

    suspend fun incrementAiQuota(dayKey: String, deltaTokens: Int): Pair<Int, Int> {
        var outReq = 0
        var outTok = 0
        context.dairyDataStore.edit { prefs ->
            val currentDay = prefs[KEY_AI_QUOTA_DAY] ?: ""
            if (currentDay != dayKey) {
                prefs[KEY_AI_QUOTA_DAY] = dayKey
                outReq = 1
                outTok = deltaTokens
            } else {
                outReq = (prefs[KEY_AI_DAILY_REQ_COUNT] ?: 0) + 1
                outTok = (prefs[KEY_AI_DAILY_TOK_COUNT] ?: 0) + deltaTokens
            }
            prefs[KEY_AI_DAILY_REQ_COUNT] = outReq
            prefs[KEY_AI_DAILY_TOK_COUNT] = outTok
        }
        return outReq to outTok
    }

    suspend fun getAiQuota(dayKey: String): Pair<Int, Int> {
        val prefs = context.dairyDataStore.data.first()
        return if ((prefs[KEY_AI_QUOTA_DAY] ?: "") == dayKey) {
            (prefs[KEY_AI_DAILY_REQ_COUNT] ?: 0) to (prefs[KEY_AI_DAILY_TOK_COUNT] ?: 0)
        } else {
            0 to 0
        }
    }

    suspend fun getNameBankRefreshMs(): Long = context.dairyDataStore.data.first()[KEY_NAME_BANK_REFRESH_MS] ?: 0L

    suspend fun setNameBankRefreshMs(ms: Long) {
        context.dairyDataStore.edit { it[KEY_NAME_BANK_REFRESH_MS] = ms }
    }

    companion object {
        const val LOCAL_DEFAULT_FARMER_ID = "local_default_farmer"
    }
}
