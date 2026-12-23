package kz.sozup.app.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kz.sozup.app.domain.model.Dashboard
import kz.sozup.app.domain.usecase.ObserveDashboardUseCase
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    observeDashboard: ObserveDashboardUseCase,
) : ViewModel() {

    private val source = RetryableSource()

    val state: StateFlow<UiState<Dashboard>> = source.states { observeDashboard() }
        .stateIn(viewModelScope, WhileUiSubscribed, UiState.Loading)

    fun retry() = source.retry()
}
