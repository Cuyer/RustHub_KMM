package pl.cuyer.rusthub.data.network.util

import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import pl.cuyer.rusthub.common.Result
import pl.cuyer.rusthub.data.network.model.ErrorResponse
import pl.cuyer.rusthub.util.recordIfWorthReporting
import pl.cuyer.rusthub.util.rethrowIfCancellation

abstract class BaseApiResponse(
    val json: Json
) {

    inline fun <reified T> safeApiCall(crossinline apiCall: suspend () -> HttpResponse): Flow<Result<T>> =
        flow {
            currentCoroutineContext().ensureActive()
            val response = apiCall()
            if (response.status.isSuccess()) {
                val data: T = response.body()
                emit(success(data))
            } else {
                emit(Result.Error(exceptionFromResponse(response)))
            }
        }.catch { e ->
            e.rethrowIfCancellation()
            // The original throwable, not the mapped one: the mapped domain
            // exception is constructed here, so its stack points at the mapper
            // rather than at the call that failed. What gets filtered is
            // decided in isWorthReporting, which knows both shapes.
            e.recordIfWorthReporting()
            emit(error(exceptionFromThrowable(e)))
        }

    fun <T> success(success: T): Result.Success<T> = Result.Success(success)
    fun <T> error(exception: Throwable): Result<T> =
        Result.Error(exception = exception)

    suspend fun exceptionFromThrowable(throwable: Throwable): Throwable {
        throwable.rethrowIfCancellation()
        return when (throwable) {
            is ResponseException -> exceptionFromResponse(throwable.response)
            else -> ApiExceptionMapper.fromThrowable(throwable)
        }
    }

    suspend fun exceptionFromResponse(response: HttpResponse): Throwable {
        val contentType = response.headers["Content-Type"]
        val body = runCatching { response.bodyAsText() }.getOrDefault("")
        return exceptionFromErrorBody(
            statusCode = response.status.value,
            contentType = contentType,
            body = body,
        )
    }

    private fun exceptionFromErrorBody(
        statusCode: Int,
        contentType: String?,
        body: String,
    ): Throwable {
        val trimmedBody = body.trimStart()
        val mayBeJson = contentType?.contains("application/json", ignoreCase = true) == true ||
            trimmedBody.startsWith("{")
        if (mayBeJson && body.isNotBlank()) {
            try {
                val errorResponse = json.decodeFromString<ErrorResponse>(body)
                return ApiExceptionMapper.fromErrorResponse(errorResponse, statusCode)
            } catch (_: SerializationException) {
                // Fall through to status mapping below; malformed error bodies should not
                // hide the original HTTP status from the UI layer.
            }
        }
        return ApiExceptionMapper.fromStatusCode(statusCode)
    }
}
