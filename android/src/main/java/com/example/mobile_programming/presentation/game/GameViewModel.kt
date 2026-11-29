package com.example.mobile_programming.presentation.game

import androidx.lifecycle.ViewModel
import com.example.mobile_programming.data.local.GameSettings
import com.example.mobile_programming.data.local.SessionManager
import com.example.mobile_programming.domain.repository.ScoreRepository
import com.example.mygame.world.RoundStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class GameViewModel(
    private val scores: ScoreRepository,
    session: SessionManager,
    settings: GameSettings
) : ViewModel() {
    val roundDurationSeconds = settings.roundDurationSeconds
    private val playerId = session.getUserId()
    private val sessionId = UUID.randomUUID().toString()
    private val roundStatus = MutableStateFlow<RoundStatus?>(null)
    val state = roundStatus.asStateFlow()
    private var leavingArena = false

    // Вызывается потоком рендера после шага симуляции.
    @Synchronized
    fun onRoundChanged(round: RoundStatus) {
        if (leavingArena) return
        val previous = state.value
        roundStatus.value = round
        if (!round.finished) return
        if (previous?.finished == true && previous.roundNumber == round.roundNumber) return
        saveRound(round)
    }

    @Synchronized
    fun saveOnExit() {
        if (leavingArena) return
        leavingArena = true
        state.value?.let(::saveRound)
    }

    private fun saveRound(round: RoundStatus) {
        if (playerId <= 0) return
        scores.save(
            roundId = "$sessionId-${round.roundNumber}",
            userId = playerId,
            score = round.score,
            deaths = round.deaths,
            roundTime = round.durationSeconds - round.remainingSeconds
        )
    }
}
