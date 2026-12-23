package kz.sozup.app.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

/** Сервер ответил 2xx, но без содержимого. */
class EmptyBodyException : IOException("Response body is empty")

/** MyMemory сообщает о лимите в тексте ответа, а не только кодом 429. */
class QuotaExceededException : IOException("Free translation quota exceeded")

/** Превращает пустое тело ответа в отдельную ошибку до разбора JSON. */
class EmptyBodyInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.isSuccessful && response.peekBody(1).bytes().isEmpty()) {
            response.close()
            throw EmptyBodyException()
        }
        return response
    }
}

fun Throwable.toAppError(): AppError = when (this) {
    is HttpException -> when (code()) {
        404 -> AppError.NOT_FOUND
        408, 504 -> AppError.TIMEOUT
        429 -> AppError.RATE_LIMITED
        in 500..599 -> AppError.SERVER
        else -> AppError.UNKNOWN
    }
    is EmptyBodyException -> AppError.EMPTY_RESPONSE
    is QuotaExceededException -> AppError.RATE_LIMITED
    is SerializationException -> AppError.MALFORMED_RESPONSE
    // SocketTimeoutException наследуется от InterruptedIOException.
    is InterruptedIOException -> AppError.TIMEOUT
    is IOException -> AppError.NO_INTERNET
    else -> AppError.UNKNOWN
}

/** Выполняет сетевой запрос и возвращает ошибку как значение. Отмену корутины не скрывает. */
suspend fun <T> safeApiCall(block: suspend () -> T): DataResult<T> = try {
    DataResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    DataResult.Failure(e.toAppError())
}
