package pl.cuyer.rusthub.domain.model.ads

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val adPolicyJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

val DEFAULT_AD_REMOTE_POLICY_JSON: String = """
    {
      "feed": {
        "inline": {
          "insertAfter": $MIN_INLINE_AD_ORGANIC_ITEMS,
          "interval": $DEFAULT_INLINE_AD_INTERVAL,
          "maxCount": $DEFAULT_INLINE_AD_MAX_COUNT
        }
      }
    }
""".trimIndent()

@Serializable
data class AdRemotePolicy(
    val feed: FeedAdPolicy = FeedAdPolicy(),
)

@Serializable
data class FeedAdPolicy(
    val inline: InlineAdPolicy = InlineAdPolicy(),
)

@Serializable
data class InlineAdPolicy(
    val insertAfter: Int = MIN_INLINE_AD_ORGANIC_ITEMS,
    val interval: Int = DEFAULT_INLINE_AD_INTERVAL,
    val maxCount: Int = DEFAULT_INLINE_AD_MAX_COUNT,
)

fun InlineAdPolicy.resolvedInsertAfter(): Int {
    return positiveOrDefault(insertAfter, MIN_INLINE_AD_ORGANIC_ITEMS)
        .coerceAtLeast(1)
}

fun InlineAdPolicy.resolvedInterval(): Int {
    return positiveOrDefault(interval, DEFAULT_INLINE_AD_INTERVAL)
        .coerceAtLeast(MIN_INLINE_AD_ORGANIC_ITEMS)
}

fun InlineAdPolicy.resolvedMaxCount(): Int {
    return positiveOrDefault(maxCount, DEFAULT_INLINE_AD_MAX_COUNT)
        .coerceIn(1, MAX_INLINE_AD_MAX_COUNT)
}

fun decodeAdRemotePolicy(rawPolicy: String): AdRemotePolicy {
    val policy = rawPolicy.takeIf { it.isNotBlank() } ?: DEFAULT_AD_REMOTE_POLICY_JSON
    return runCatching {
        adPolicyJson.decodeFromString<AdRemotePolicy>(policy)
    }.getOrDefault(AdRemotePolicy())
}

private fun positiveOrDefault(value: Int, defaultValue: Int): Int {
    return if (value <= 0) defaultValue else value
}
