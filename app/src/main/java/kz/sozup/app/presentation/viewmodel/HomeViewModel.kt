package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kz.sozup.app.domain.model.Dashboard
import kz.sozup.app.domain.usecase.ObserveDashboardUseCase
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeDashboard: ObserveDashboardUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val source = RetryableSource()

    val state: StateFlow<UiState<Dashboard>> = source.states { observeDashboard() }
        .stateIn(viewModelScope, WhileUiSubscribed, UiState.Loading)

    val greeting: String
        get() = when (Instant.ofEpochMilli(clock.millis()).atZone(clock.zone).hour) {
            in 5..11 -> "Доброе утро"
            in 12..17 -> "Добрый день"
            in 18..22 -> "Добрый вечер"
            else -> "Доброй ночи"
        }

    fun retry() = source.retry()
}
