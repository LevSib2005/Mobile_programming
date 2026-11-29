package com.example.mobile_programming

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.mobile_programming.data.entity.ScoreEntity
import com.example.mobile_programming.data.entity.UserEntity
import com.example.mobile_programming.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScoreDaoTest {
    private lateinit var database: AppDatabase
    private var firstPlayer = 0L
    private var secondPlayer = 0L

    @Before
    fun setup(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        firstPlayer = createPlayer("first")
        secondPlayer = createPlayer("second")
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun returnsThreeBestRoundsForEachRanking() = runBlocking {
        insert("a", firstPlayer, 4, 0)
        insert("b", firstPlayer, 12, 2)
        insert("c", firstPlayer, 7, 1)
        insert("d", firstPlayer, 6, 1)
        insert("e", secondPlayer, 15, 3)

        val dao = database.scoreDao()
        assertEquals(listOf(15, 12, 7), dao.observeTop(null, false).first().map { it.score })
        assertEquals(listOf(12, 7, 6), dao.observeTop(firstPlayer, false).first().map { it.score })
        assertEquals(listOf(4, 7, 6), dao.observeTop(null, true).first().map { it.score })
    }

    @Test
    fun savingSameRoundTwiceKeepsFirstResult() = runBlocking {
        insert("round", firstPlayer, 10, 1)
        insert("round", firstPlayer, 99, 0)

        assertEquals(listOf(10), database.scoreDao().observeTop(null, false).first().map { it.score })
    }

    private suspend fun createPlayer(login: String): Long =
        database.userDao().insert(UserEntity(
            login = login,
            password = "test",
            fio = login,
            gender = "test",
            course = 1,
            birthDate = "2000-01-01",
            zodiac = "test"
        ))

    private suspend fun insert(id: String, player: Long, score: Int, deaths: Int) {
        database.scoreDao().insert(ScoreEntity(id, player, score, deaths, 60, 1))
    }
}
