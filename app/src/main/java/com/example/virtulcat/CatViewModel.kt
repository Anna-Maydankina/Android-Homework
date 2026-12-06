
package com.example.virtulcat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import retrofit2.HttpException

sealed class CatFactState {
    data object Idle : CatFactState()
    data object Loading : CatFactState()
    data class Success(val fact: String) : CatFactState()
    data class Error(val message: String) : CatFactState()
}

data class CatUiState(
    val cats: List<Cat>,
    val selectedCatId: Int,
    val catFactState: CatFactState = CatFactState.Idle
) {
    val selectedCatIndex: Int
        get() = cats.indexOfFirst { it.id == selectedCatId }
            .coerceAtLeast(0)
}

class CatViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: CatRepository
) : ViewModel() {

    private var factJob: Job? = null

    private val initialCats = listOf(
        Cat(1, "Нагломорд", 70, 80, 90),
        Cat(2, "Пушистик", 50, 60, 70),
        Cat(3, "Мурчальник", 90, 40, 50),
        Cat(4, "Барсик", 20, 80, 90),
        Cat(5, "Снежок", 80, 20, 75),
        Cat(6, "Уголёк", 70, 70, 15),
        Cat(7, "Персик", 20, 20, 80),
        Cat(8, "Пончик", 85, 90, 95),
        Cat(9, "Клякса", 45, 55, 60),
        Cat(10, "Кексик", 60, 35, 50)
    )

    private var nextCatNumber = 11

    private val _uiState = MutableStateFlow(
        CatUiState(
            cats = initialCats,
            selectedCatId = savedStateHandle["selectedCatId"]
                ?: initialCats.first().id
        )
    )

    val uiState: StateFlow<CatUiState> = _uiState.asStateFlow()

    fun selectCat(catId: Int) {
        val currentState = _uiState.value

        if (currentState.cats.any { it.id == catId }) {
            savedStateHandle["selectedCatId"] = catId

            _uiState.value = currentState.copy(
                selectedCatId = catId
            )
        }
    }

    fun addCat() {
        val currentState = _uiState.value

        val newCat = Cat(
            id = nextCatNumber,
            name = "Котик $nextCatNumber",
            hunger = start_hunger,
            energy = start_energy,
            happiness = start_happiness
        )

        nextCatNumber++

        _uiState.value = currentState.copy(
            cats = currentState.cats + newCat
        )
    }

    fun removeCat(catId: Int) {
        val currentState = _uiState.value

        if (currentState.cats.size <= 1) {
            return
        }

        val updatedCats = currentState.cats.filterNot {
            it.id == catId
        }

        val newSelectedId = if (currentState.selectedCatId == catId) {
            updatedCats.first().id
        } else {
            currentState.selectedCatId
        }

        savedStateHandle["selectedCatId"] = newSelectedId

        _uiState.value = currentState.copy(
            cats = updatedCats,
            selectedCatId = newSelectedId
        )
    }

    fun selectPreviousCat() {
        val currentState = _uiState.value
        val index = currentState.selectedCatIndex

        if (index > 0) {
            selectCat(currentState.cats[index - 1].id)
        }
    }

    fun selectNextCat() {
        val currentState = _uiState.value
        val index = currentState.selectedCatIndex

        if (index < currentState.cats.lastIndex) {
            selectCat(currentState.cats[index + 1].id)
        }
    }

    fun feedSelectedCat() {
        updateSelectedCat { cat ->
            feedCat(cat)
        }
    }

    fun playWithSelectedCat() {
        updateSelectedCat { cat ->
            playWithCat(cat)
        }
    }

    fun sleepSelectedCat() {
        updateSelectedCat { cat ->
            sleepCat(cat)
        }
    }

    fun resetSelectedCat() {
        updateSelectedCat { cat ->
            Cat(
                id = cat.id,
                name = cat.name,
                hunger = start_hunger,
                energy = start_energy,
                happiness = start_happiness
            )
        }
    }

    private fun updateSelectedCat(action: (Cat) -> Cat) {
        val currentState = _uiState.value
        val index = currentState.selectedCatIndex

        if (currentState.cats.isEmpty()) return

        val updatedCats = currentState.cats.toMutableList()
        val selectedCat = updatedCats[index]

        updatedCats[index] = action(selectedCat)

        _uiState.value = currentState.copy(
            cats = updatedCats
        )
    }

    fun loadCatFact() {
        if (factJob?.isActive == true) return

        factJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                catFactState = CatFactState.Loading
            )

            try {
                val result = repository.getRandomFact()

                _uiState.value = _uiState.value.copy(
                    catFactState = CatFactState.Success(result.fact)
                )

            } catch (e: CancellationException) {
                throw e

            } catch (e: IOException) {
                _uiState.value = _uiState.value.copy(
                    catFactState = CatFactState.Error(
                        "Не удалось подключиться к серверу. Проверьте интернет."
                    )
                )

            } catch (e: HttpException) {
                _uiState.value = _uiState.value.copy(
                    catFactState = CatFactState.Error(
                        "Ошибка сервера: ${e.code()}"
                    )
                )

            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    catFactState = CatFactState.Error(
                        "Произошла ошибка при загрузке факта."
                    )
                )
            }
        }
    }

    fun cancelFactLoading() {
        factJob?.cancel()
        factJob = null

        if (_uiState.value.catFactState == CatFactState.Loading) {
            _uiState.value = _uiState.value.copy(
                catFactState = CatFactState.Idle
            )
        }
    }
}
