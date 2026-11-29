package com.example.mobile_programming.domain.repository

import com.example.mobile_programming.domain.models.ScoreRecord
import kotlinx.coroutines.flow.Flow

interface ScoreRepository {
    fun save(roundId: String, userId: Long, score: Int, deaths: Int, roundTime: Int)
    fun observeTop(userId: Long?, byDeaths: Boolean): Flow<List<ScoreRecord>>
}
