package com.example.mobile_programming.data.repository

import android.util.Log
import com.example.mobile_programming.data.dao.ScoreDao
import com.example.mobile_programming.data.entity.ScoreEntity
import com.example.mobile_programming.domain.repository.ScoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ScoreRepositoryImpl(private val dao: ScoreDao) : ScoreRepository {
    // Запись завершённого раунда переживает закрытие экрана арены.
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun save(roundId: String, userId: Long, score: Int, deaths: Int, roundTime: Int) {
        val result = ScoreEntity(roundId, userId, score, deaths, roundTime, System.currentTimeMillis())
        writes.launch {
            try {
                dao.insert(result)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("ScoreRepository", "Не удалось сохранить результат раунда", error)
            }
        }
    }

    override fun observeTop(userId: Long?, byDeaths: Boolean) = dao.observeTop(userId, byDeaths)
}
