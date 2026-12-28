
package com.example.virtulcat

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatDaoTest {

    private lateinit var database: VirtualCatDatabase
    private lateinit var catDao: CatDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            VirtualCatDatabase::class.java
        ).allowMainThreadQueries().build()

        catDao = database.catDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun filtersAndSortsSeveralDozenCatsInDatabase() = runBlocking {
        val cats = (1..fortyCats).map { number ->
            CatEntity(
                id = number,
                name = "Котик $number",
                hunger = number,
                energy = 80,
                happiness = 80
            )
        }

        catDao.insertCats(cats)

        val allCats = catDao.observeCats(
            searchQuery = "",
            filter = CatFilter.ALL.name,
            sort = CatSort.NAME.name
        ).first()

        assertEquals(40, allCats.size)

        val hungryCats = catDao.observeCats(
            searchQuery = "",
            filter = CatFilter.HUNGRY.name,
            sort = CatSort.NAME.name
        ).first()

        assertEquals(29, hungryCats.size)
        assertTrue(hungryCats.all { it.hunger < 30 })

        val sortedByHunger = catDao.observeCats(
            searchQuery = "",
            filter = CatFilter.ALL.name,
            sort = CatSort.HUNGER.name
        ).first()

        assertEquals(40, sortedByHunger.first().hunger)
        assertEquals(1, sortedByHunger.last().hunger)
    }

    private companion object {
        const val fortyCats = 40
    }
}