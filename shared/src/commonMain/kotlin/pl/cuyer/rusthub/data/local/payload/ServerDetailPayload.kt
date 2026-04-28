package pl.cuyer.rusthub.data.local.payload

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.Region

/**
 * Pola serwera widoczne wyłącznie na ekranie szczegółów. Trzymane jako blob
 * JSON w kolumnie `serverEntity.detail_payload` — paged query listy serwerów
 * nie musi tego czytać, więc oszczędzamy IO i alokacje przy szybkim scrollu.
 *
 * Pole może być `NULL` w bazie, jeśli backend nie dostarczył detali (np. dla
 * lite responses) — UI poradzi sobie z brakującymi polami tak jak dziś.
 */
@Serializable
data class ServerDetailPayload(
    val maxGroup: Long? = null,
    val region: Region? = null,
    val mapImage: String? = null,
    val description: String? = null,
    val blueprints: Boolean? = null,
    val kits: Boolean? = null,
    val decay: Float? = null,
    val upkeep: Float? = null,
    val rates: Int? = null,
    val seed: Long? = null,
    val mapSize: Int? = null,
    val monuments: Int? = null,
    val averageFps: Long? = null,
    val pve: Boolean? = null,
    val website: String? = null,
    val isPremium: Boolean? = null,
    val mapUrl: String? = null,
    val headerImage: String? = null,
    val nextWipe: String? = null,
    val nextMapWipe: String? = null,
)
