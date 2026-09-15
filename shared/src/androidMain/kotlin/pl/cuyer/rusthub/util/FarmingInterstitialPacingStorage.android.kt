package pl.cuyer.rusthub.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.farmingInterstitialDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "farming_interstitial_pacing",
)

private val KEY_COMPLETED_SOLVES = longPreferencesKey("completed_solves")
private val KEY_RECENT_SHOWS = stringPreferencesKey("recent_shows")

actual class FarmingInterstitialPacingStorage(private val context: Context) {

    actual suspend fun getCompletedSolves(): Long =
        context.farmingInterstitialDataStore.data.first()[KEY_COMPLETED_SOLVES] ?: 0L

    actual suspend fun addCompletedSolve(): Long {
        var total = 0L
        context.farmingInterstitialDataStore.edit { prefs ->
            total = (prefs[KEY_COMPLETED_SOLVES] ?: 0L) + 1L
            prefs[KEY_COMPLETED_SOLVES] = total
        }
        return total
    }

    actual suspend fun getRecentShows(): List<Long> =
        context.farmingInterstitialDataStore.data.first()[KEY_RECENT_SHOWS]
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            .orEmpty()

    actual suspend fun setRecentShows(epochMillis: List<Long>) {
        context.farmingInterstitialDataStore.edit { prefs ->
            prefs[KEY_RECENT_SHOWS] = epochMillis.joinToString(",")
        }
    }
}
