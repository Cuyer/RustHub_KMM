package pl.cuyer.rusthub.data.network.config

import kotlinx.serialization.Serializable
import pl.cuyer.rusthub.domain.model.AppLimits

@Serializable
data class AppLimitsDto(
    val favourites: Int,
    val subscriptions: Int,
    val raids: Int,
)

fun AppLimitsDto.toDomain(): AppLimits = AppLimits(
    favourites = favourites,
    subscriptions = subscriptions,
    raids = raids,
)
