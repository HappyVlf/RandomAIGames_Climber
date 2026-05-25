package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RecordDao {
    @Insert
    suspend fun insertRecord(record: RecordEntity)

    @Query("SELECT * FROM records ORDER BY score DESC LIMIT 10")
    fun getTopRecords(): Flow<List<RecordEntity>>
}
