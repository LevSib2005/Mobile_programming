package com.example.mobile_programming.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.mobile_programming.data.dao.ScoreDao
import com.example.mobile_programming.data.dao.UserDao
import com.example.mobile_programming.data.entity.ScoreEntity
import com.example.mobile_programming.data.entity.UserEntity

@Database(
    entities = [UserEntity::class, ScoreEntity::class],
    version = 2,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun scoreDao(): ScoreDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE platformer_scores (
                        roundId TEXT NOT NULL PRIMARY KEY,
                        userId INTEGER NOT NULL,
                        score INTEGER NOT NULL,
                        deaths INTEGER NOT NULL,
                        roundTime INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(userId) REFERENCES users(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX index_platformer_scores_userId ON platformer_scores(userId)")
            }
        }
    }
}
