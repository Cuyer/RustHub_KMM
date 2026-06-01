package pl.cuyer.rusthub.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.adSuppressionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ad_suppression",
)

private val KEY_EXPIRES_AT = longPreferencesKey("expires_at")

actual class AdSuppressionStorage(private val context: Context) {

    actual suspend fun getExpiresAt(): Long =
        context.adSuppressionDataStore.data
            .map { it[KEY_EXPIRES_AT] ?: 0L }
            .first()

    actual suspend fun setExpiresAt(epochMillis: Long) {
        context.adSuppressionDataStore.edit { prefs ->
            prefs[KEY_EXPIRES_AT] = epochMillis
        }
    }
}
