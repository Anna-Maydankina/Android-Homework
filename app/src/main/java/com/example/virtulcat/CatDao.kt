package com.example.virtulcat

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CatDao {

    @Query(
        """
        SELECT * FROM cats
        WHERE
            (:searchQuery = '' OR LOWER(name) LIKE '%' || LOWER(:searchQuery) || '%')
            AND (
                (:filter = 'ALL')
                OR (
                    :filter = 'HAPPY'
                    AND hunger >= 70
                    AND energy >= 70
                    AND happiness >= 70
                )
                OR (
                    :filter = 'HUNGRY'
                    AND hunger < 30
                    AND energy >= 30
                    AND happiness >= 30
                )
                OR (
                    :filter = 'TIRED'
                    AND energy < 30
                    AND hunger >= 30
                    AND happiness >= 30
                )
                OR (
                    :filter = 'SAD'
                    AND happiness < 30
                    AND hunger >= 30
                    AND energy >= 30
                )
                OR (
                    :filter = 'BAD'
                    AND (
                        (hunger < 30 AND energy < 30)
                        OR (hunger < 30 AND happiness < 30)
                        OR (energy < 30 AND happiness < 30)
                    )
                )
            )
        ORDER BY
            CASE WHEN :sort = 'NAME' THEN name END COLLATE NOCASE ASC,
            CASE WHEN :sort = 'HUNGER' THEN hunger END DESC,
            CASE WHEN :sort = 'ENERGY' THEN energy END DESC,
            CASE WHEN :sort = 'HAPPINESS' THEN happiness END DESC,
            id ASC
        """
    )
    abstract fun observeCats(
        searchQuery: String,
        filter: String,
        sort: String
    ): Flow<List<CatEntity>>

    @Query("SELECT * FROM cats ORDER BY id ASC")
    abstract fun observeAllCats(): Flow<List<CatEntity>>

    @Query("SELECT * FROM cats WHERE id = :id LIMIT 1")
    abstract fun observeCat(id: Int): Flow<CatEntity?>

    @Query(
        """
        SELECT
            COUNT(*) AS totalCats,
            COALESCE(
                SUM(
                    CASE
                        WHEN hunger < 30
                        AND energy >= 30
                        AND happiness >= 30
                        THEN 1
                        ELSE 0
                    END
                ), 0
            ) AS hungryCats
        FROM cats
        """
    )
    abstract fun observeCatSummary(): Flow<CatSummary>

    @Query("SELECT * FROM cats WHERE id = :id")
    abstract suspend fun getCatById(id: Int): CatEntity?

    @Query("SELECT COUNT(*) FROM cats")
    abstract suspend fun getCatCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertCats(cats: List<CatEntity>)

    @Insert
    abstract suspend fun insertCat(cat: CatEntity): Long

    @Update
    abstract suspend fun updateCat(cat: CatEntity)

    @Query("UPDATE cats SET note = :note WHERE id = :catId")
    abstract suspend fun updateCatNote(catId: Int, note: String)

    @Query("UPDATE cats SET name = :name WHERE id = :catId")
    abstract suspend fun updateCatName(catId: Int, name: String)

    @Query("DELETE FROM cats WHERE id = :id")
    abstract suspend fun deleteCat(id: Int)

    @Insert
    abstract suspend fun insertCareEvent(event: CatCareEventEntity)

    @Transaction
    open suspend fun insertCatWithGeneratedName(cat: CatEntity): Int {
        val id = insertCat(cat).toInt()
        updateCatName(id, "Котик $id")
        return id
    }

    @Transaction
    open suspend fun updateCatAndAddEvent(
        catId: Int,
        actionName: String,
        createdAt: Long,
        transform: (CatEntity) -> CatEntity
    ) {
        val oldCat = getCatById(catId) ?: return
        val updatedCat = transform(oldCat)

        updateCat(updatedCat)

        insertCareEvent(
            CatCareEventEntity(
                catId = catId,
                action = actionName,
                createdAt = createdAt,
                hungerAfter = updatedCat.hunger,
                energyAfter = updatedCat.energy,
                happinessAfter = updatedCat.happiness
            )
        )
    }
}