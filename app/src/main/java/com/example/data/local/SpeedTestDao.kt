package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedTestDao {
    @Query("SELECT * FROM speed_tests ORDER BY timestamp DESC")
    fun observeAllTests(): Flow<List<SpeedTestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTest(test: SpeedTestEntity)

    @Query("DELETE FROM speed_tests WHERE id = :id")
    suspend fun deleteTestById(id: Long)

    @Query("DELETE FROM speed_tests")
    suspend fun clearAll()
}
