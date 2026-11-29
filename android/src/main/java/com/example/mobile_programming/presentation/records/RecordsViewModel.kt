package com.example.mobile_programming.presentation.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mobile_programming.data.local.SessionManager
import com.example.mobile_programming.domain.models.ScoreRecord
import com.example.mobile_programming.domain.repository.ScoreRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

data class Rankings(
    val overall: List<ScoreRecord> = emptyList(),
    val personal: List<ScoreRecord> = emptyList()
)

class RecordsViewModel(
    private val scores: ScoreRepository,
    session: SessionManager
) : ViewModel() {
    private val playerId = session.getUserId()
    private val sortByDeaths = MutableStateFlow(false)
    val byDeaths = sortByDeaths.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val rankings = byDeaths.flatMapLatest { deaths ->
        combine(scores.observeTop(null, deaths), scores.observeTop(playerId, deaths), ::Rankings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Rankings())

    fun setSortByDeaths(enabled: Boolean) {
        sortByDeaths.value = enabled
    }
}
