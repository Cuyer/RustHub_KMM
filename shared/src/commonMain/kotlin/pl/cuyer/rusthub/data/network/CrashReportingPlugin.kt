package pl.cuyer.rusthub.data.network

import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.utils.EmptyContent
import pl.cuyer.rusthub.util.CrashReporter

private val sensitiveHeaders = setOf("Authorization", APP_CHECK_HEADER, APP_CHECK_BYPASS_HEADER)
private const val REDACTED = "<redacted>"

private fun isSensitive(header: String): Boolean {
    val key = header.lowercase()
    return sensitiveHeaders.any { it.lowercase() == key } ||
        key.contains("secret") ||
        key.contains("token")
}

val CrashReportingPlugin = createClientPlugin("CrashReportingPlugin") {
    onRequest { request, _ ->
        val message = buildString {
            appendLine("Request ${request.method.value} ${request.url}")
            appendLine("Headers:")
            request.headers.entries().forEach { (key, values) ->
                values.forEach { value ->
                    val loggedValue = if (isSensitive(key)) REDACTED else value
                    appendLine("$key: $loggedValue")
                }
            }
            val body = request.body
            if (body !is EmptyContent) {
                val bodyType = body::class.simpleName ?: "unknown"
                appendLine("Body: <$bodyType omitted>")
            }
        }
        CrashReporter.log(message)
    }
}
