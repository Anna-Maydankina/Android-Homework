package com.example.virtulcat

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CatCareEventDao {

    @Query(
        """
        SELECT * FROM cat_care_events
        WHERE catId = :catId
        ORDER BY createdAt DESC
        """
    )
    fun observeEvents(
        catId: Int
    ): Flow<List<CatCareEventEntity>>
}