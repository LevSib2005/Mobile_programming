package com.example.mobile_programming.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.mobile_programming.data.entity.ScoreEntity
import com.example.mobile_programming.domain.models.ScoreRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface ScoreDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: ScoreEntity)

    @Query(
        """
        SELECT u.fio AS playerName, s.score, s.deaths, s.roundTime
        FROM platformer_scores AS s
        INNER JOIN users AS u ON u.id = s.userId
        WHERE :userId IS NULL OR s.userId = :userId
        ORDER BY CASE WHEN :byDeaths THEN s.deaths ELSE 0 END ASC,
                 s.score DESC, s.deaths ASC, s.updatedAt ASC, s.roundId ASC
        LIMIT 3
        """
    )
    fun observeTop(userId: Long?, byDeaths: Boolean): Flow<List<ScoreRecord>>
}
