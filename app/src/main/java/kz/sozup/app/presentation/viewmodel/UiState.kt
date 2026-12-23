package kz.sozup.app.presentation.viewmodel

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kz.sozup.app.domain.model.AppError
import kz.sozup.app.domain.model.DataResult

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Error(val error: AppError) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}

/** Подписка живёт ещё 5 секунд после ухода с экрана и переживает поворот. */
val WhileUiSubscribed = SharingStarted.WhileSubscribed(5_000)

/** Превращает поток данных в состояния экрана и умеет перезапускать его после ошибки. */
class RetryableSource {
    private val attempts = MutableStateFlow(0)

    fun retry() = attempts.update { it + 1 }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun <T> states(source: () -> Flow<T>): Flow<UiState<T>> = attempts.flatMapLatest {
        source()
            .map<T, UiState<T>> { UiState.Success(it) }
            .onStart { emit(UiState.Loading) }
            .catch { emit(UiState.Error(AppError.STORAGE)) }
    }
}

/** Операция с локальным хранилищем: сбой диска становится сообщением, а не падением. */
suspend fun <T> storageCall(block: suspend () -> T): DataResult<T> = try {
    DataResult.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    DataResult.Failure(AppError.STORAGE)
}
