package com.example.virtulcat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatRepository @Inject constructor(
    private val catDao: CatDao,
    private val catFactDao: CatFactDao,
    private val catCareEventDao: CatCareEventDao,
    private val catApiSource: CatApiSource
) {

    companion object {
        private const val MAX_ATTEMPTS = 3
        private const val MAX_RETRY_WAIT = 60_000L
    }

    suspend fun createInitialCats() {
        if (catDao.getCatCount() != 0) return

        val initialCats = listOf(
            CatEntity(id = 1, name = "Нагломорд", hunger = 70, energy = 80, happiness = 90),
            CatEntity(id = 2, name = "Пушистик", hunger = 50, energy = 60, happiness = 70),
            CatEntity(id = 3, name = "Мурчальник", hunger = 90, energy = 40, happiness = 50),
            CatEntity(id = 4, name = "Барсик", hunger = 20, energy = 80, happiness = 90),
            CatEntity(id = 5, name = "Снежок", hunger = 80, energy = 20, happiness = 75),
            CatEntity(id = 6, name = "Уголёк", hunger = 70, energy = 70, happiness = 15),
            CatEntity(id = 7, name = "Персик", hunger = 20, energy = 20, happiness = 80),
            CatEntity(id = 8, name = "Пончик", hunger = 85, energy = 90, happiness = 95),
            CatEntity(id = 9, name = "Клякса", hunger = 45, energy = 55, happiness = 60),
            CatEntity(id = 10, name = "Кексик", hunger = 60, energy = 35, happiness = 50)
        )

        catDao.insertCats(initialCats)
    }

    fun observeCats(
        searchQuery: String,
        filter: CatFilter,
        sort: CatSort
    ): Flow<List<Cat>> {
        return catDao.observeCats(
            searchQuery = searchQuery,
            filter = filter.name,
            sort = sort.name
        ).map { entities ->
            entities.map { it.toCat() }
        }
    }

    fun observeAllCats(): Flow<List<Cat>> {
        return catDao.observeAllCats().map { entities ->
            entities.map { it.toCat() }
        }
    }

    fun observeCat(id: Int): Flow<Cat?> {
        return catDao.observeCat(id).map { entity ->
            entity?.toCat()
        }
    }

    fun observeCatSummary(): Flow<CatSummary> {
        return catDao.observeCatSummary()
    }

    fun observeCareEvents(catId: Int): Flow<List<CatCareEventEntity>> {
        return catCareEventDao.observeEvents(catId)
    }

    suspend fun getCatById(id: Int): Cat? {
        return catDao.getCatById(id)?.toCat()
    }

    suspend fun addCat(): Int {
        val newCat = CatEntity(
            name = "",
            hunger = start_hunger,
            energy = start_energy,
            happiness = start_happiness
        )

        return catDao.insertCatWithGeneratedName(newCat)
    }

    suspend fun removeCat(id: Int) {
        if (catDao.getCatCount() > 1) {
            catDao.deleteCat(id)
        }
    }

    suspend fun updateCat(
        catId: Int,
        actionName: String,
        action: (Cat) -> Cat
    ) {
        catDao.updateCatAndAddEvent(
            catId = catId,
            actionName = actionName,
            createdAt = System.currentTimeMillis()
        ) { oldCat ->
            val changedCat = action(oldCat.toCat())

            oldCat.copy(
                name = changedCat.name,
                hunger = changedCat.hunger,
                energy = changedCat.energy,
                happiness = changedCat.happiness
            )
        }
    }

    suspend fun updateCatNote(catId: Int, note: String) {
        catDao.updateCatNote(catId, note)
    }

    fun observeCachedFact(): Flow<CatFactCacheEntity?> {
        return catFactDao.observeFact()
    }

    suspend fun refreshCatFact() {
        val result = getRandomFactWithRetry()
        catFactDao.saveFact(
            CatFactCacheEntity(
                fact = result.fact,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun getRandomFactWithRetry(): CatFactDto {
        var delayTime = 500L

        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                return catApiSource.getRandomCat()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val code = e.code()
                val shouldRetry = code == 429 || code in 500..599

                if (!shouldRetry || attempt == MAX_ATTEMPTS - 1) {
                    throw e
                }

                val retryAfter = if (code == 429 || code == 503) {
                    parseRetryAfter(e.response()?.headers()?.get("Retry-After"))
                } else {
                    null
                }

                if (retryAfter != null && retryAfter > MAX_RETRY_WAIT) {
                    throw e
                }

                delay(retryAfter ?: delayTime)
                delayTime *= 2
            } catch (e: IOException) {
                val isTemporaryError =
                    e is SocketTimeoutException ||
                            e is SocketException ||
                            e is UnknownHostException

                if (!isTemporaryError || attempt == MAX_ATTEMPTS - 1) {
                    throw e
                }

                delay(delayTime)
                delayTime *= 2
            }
        }

        throw IOException("Не удалось получить факт о котиках")
    }

    private fun parseRetryAfter(value: String?): Long? {
        if (value == null) return null

        val seconds = value.toLongOrNull()
        if (seconds != null) {
            if (seconds < 0) return null
            if (seconds > MAX_RETRY_WAIT / 1000) return MAX_RETRY_WAIT + 1
            return seconds * 1000L
        }

        return try {
            val formatter = SimpleDateFormat(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                Locale.US
            )
            formatter.timeZone = TimeZone.getTimeZone("GMT")
            formatter.isLenient = false
            val date = formatter.parse(value) ?: return null
            (date.time - Date().time).coerceAtLeast(0L)
        } catch (e: Exception) {
            null
        }
    }

    private fun CatEntity.toCat(): Cat {
        return Cat(
            id = id,
            name = name,
            hunger = hunger,
            energy = energy,
            happiness = happiness,
            note = note
        )
    }
}