package com.example.virtulcat

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatFactDao {

    @Query("SELECT * FROM cat_facts WHERE id = 1")
    fun observeFact(): Flow<CatFactCacheEntity?>

    @Query("SELECT * FROM cat_facts WHERE id = 1")
    suspend fun getFact(): CatFactCacheEntity?

    @Upsert
    suspend fun saveFact(fact: CatFactCacheEntity)
}