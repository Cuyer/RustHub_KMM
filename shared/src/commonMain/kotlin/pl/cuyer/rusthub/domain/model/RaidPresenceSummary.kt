package pl.cuyer.rusthub.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class RaidPresenceSummary(
    val onlineCount: Int,
    val offlineCount: Int,
    val totalCount: Int,
)
