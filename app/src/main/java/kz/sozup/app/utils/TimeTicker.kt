package kz.sozup.app.utils

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

/** Периодический сигнал, по которому обновляются показатели, зависящие от времени. */
fun interface TimeTicker {
    fun ticks(): Flow<Unit>
}

class DefaultTimeTicker @Inject constructor() : TimeTicker {
    override fun ticks(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(PERIOD_MS)
        }
    }

    private companion object {
        const val PERIOD_MS = 30_000L
    }
}
