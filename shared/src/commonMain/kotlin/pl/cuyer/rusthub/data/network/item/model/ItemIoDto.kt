package pl.cuyer.rusthub.data.network.item.model

import kotlinx.serialization.Serializable

/**
 * Power and fluid in and out.
 *
 * [types] is deliberately a list of raw strings and not an enum: upstream keeps
 * adding types (`Electric` is merely the common one) and an exhaustive enum
 * would turn the next one into a deserialization failure for the whole item —
 * the bug item attributes already shipped once.
 */
@Serializable
data class ItemIoDto(
    val types: List<String>? = null,
    val consumption: IoRateDto? = null,
    val generation: IoRateDto? = null,
    val connections: List<IoConnectionDto>? = null,
)

@Serializable
data class IoRateDto(
    val type: String? = null,
    val value: Double? = null,
    val unit: String? = null,
)

@Serializable
data class IoConnectionDto(
    val type: String? = null,
    val direction: String? = null,
    val name: String? = null,
)
