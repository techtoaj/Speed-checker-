package com.example.data.local

import kotlinx.coroutines.flow.Flow

class SpeedTestRepository(private val dao: SpeedTestDao) {
    val allTests: Flow<List<SpeedTestEntity>> = dao.observeAllTests()

    suspend fun saveTest(entity: SpeedTestEntity) {
        dao.insertTest(entity)
    }

    suspend fun deleteById(id: Long) {
        dao.deleteTestById(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}
