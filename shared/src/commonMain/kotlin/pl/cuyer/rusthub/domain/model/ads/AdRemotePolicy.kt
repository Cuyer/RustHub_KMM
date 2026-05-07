package pl.cuyer.rusthub.domain.model.ads

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val DEFAULT_FEED_NATIVE_TARGET_POOL_SIZE = 2
const val DEFAULT_FEED_NATIVE_MAX_ADS_PER_LOAD = 2
const val MAX_FEED_NATIVE_TARGET_POOL_SIZE = 4
const val DEFAULT_DETAIL_NATIVE_TARGET_POOL_SIZE = 1
const val DEFAULT_DETAIL_NATIVE_MAX_ADS_PER_LOAD = 1
const val MAX_DETAIL_NATIVE_TARGET_POOL_SIZE = 1
const val DEFAULT_NATIVE_CACHE_TTL_MINUTES = 50L
const val MIN_NATIVE_CACHE_TTL_MINUTES = 1L
const val MAX_NATIVE_CACHE_TTL_MINUTES = 60L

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
        },
        "native": {
          "targetPoolSize": $DEFAULT_FEED_NATIVE_TARGET_POOL_SIZE,
          "maxAdsPerLoad": $DEFAULT_FEED_NATIVE_MAX_ADS_PER_LOAD,
          "cacheTtlMinutes": $DEFAULT_NATIVE_CACHE_TTL_MINUTES,
          "startMuted": true
        }
      },
      "detail": {
        "native": {
          "targetPoolSize": $DEFAULT_DETAIL_NATIVE_TARGET_POOL_SIZE,
          "maxAdsPerLoad": $DEFAULT_DETAIL_NATIVE_MAX_ADS_PER_LOAD,
          "cacheTtlMinutes": $DEFAULT_NATIVE_CACHE_TTL_MINUTES,
          "startMuted": true
        }
      }
    }
""".trimIndent()

@Serializable
data class AdRemotePolicy(
    val feed: FeedAdPolicy = FeedAdPolicy(),
    val detail: DetailAdPolicy = DetailAdPolicy(),
)

@Serializable
data class FeedAdPolicy(
    val inline: InlineAdPolicy = InlineAdPolicy(),
    val native: NativeCachePolicy = NativeCachePolicy(
        targetPoolSize = DEFAULT_FEED_NATIVE_TARGET_POOL_SIZE,
        maxAdsPerLoad = DEFAULT_FEED_NATIVE_MAX_ADS_PER_LOAD,
    ),
)

@Serializable
data class DetailAdPolicy(
    val native: NativeCachePolicy = NativeCachePolicy(
        targetPoolSize = DEFAULT_DETAIL_NATIVE_TARGET_POOL_SIZE,
        maxAdsPerLoad = DEFAULT_DETAIL_NATIVE_MAX_ADS_PER_LOAD,
    ),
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

// Numeric zero means "use the placement default", which keeps partial JSON updates safe.
@Serializable
data class NativeCachePolicy(
    val targetPoolSize: Int = 0,
    val maxAdsPerLoad: Int = 0,
    val cacheTtlMinutes: Long = 0,
    val startMuted: Boolean = true,
)

fun decodeAdRemotePolicy(rawPolicy: String): AdRemotePolicy {
    val policy = rawPolicy.takeIf { it.isNotBlank() } ?: DEFAULT_AD_REMOTE_POLICY_JSON
    return runCatching {
        adPolicyJson.decodeFromString<AdRemotePolicy>(policy)
    }.getOrDefault(AdRemotePolicy())
}

private fun positiveOrDefault(value: Int, defaultValue: Int): Int {
    return if (value <= 0) defaultValue else value
}
