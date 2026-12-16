package pl.cuyer.rusthub.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.electricityInterstitialDataStore: DataStore<Preferences>
    by preferencesDataStore(name = "electricity_interstitial_pacing")

private val KEY_COMPLETED_SESSIONS = longPreferencesKey("completed_sessions")
private val KEY_RECENT_SHOWS = stringPreferencesKey("recent_shows")

actual class ElectricityInterstitialPacingStorage(private val context: Context) {

    actual suspend fun getCompletedSessions(): Long =
        context.electricityInterstitialDataStore.data.first()[KEY_COMPLETED_SESSIONS] ?: 0L

    actual suspend fun addCompletedSession(): Long {
        var total = 0L
        context.electricityInterstitialDataStore.edit { prefs ->
            total = (prefs[KEY_COMPLETED_SESSIONS] ?: 0L) + 1L
            prefs[KEY_COMPLETED_SESSIONS] = total
        }
        return total
    }

    actual suspend fun getRecentShows(): List<Long> =
        context.electricityInterstitialDataStore.data.first()[KEY_RECENT_SHOWS]
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()

    actual suspend fun setRecentShows(epochMillis: List<Long>) {
        context.electricityInterstitialDataStore.edit { prefs ->
            prefs[KEY_RECENT_SHOWS] = epochMillis.joinToString(",")
        }
    }
}
