package com.example.virtulcat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

sealed class CatFactState {
    data object Idle : CatFactState()
    data object Loading : CatFactState()
    data class Success(val fact: String) : CatFactState()
    data class Error(val message: String) : CatFactState()
}

data class CatUiState(
    val cats: List<Cat> = emptyList(),
    val allCats: List<Cat> = emptyList(),
    val selectedCatId: Int = 0,
    val careEvents: List<CatCareEventEntity> = emptyList(),
    val catFactState: CatFactState = CatFactState.Idle,
    val factUpdatedAt: Long? = null,
    val isFactStale: Boolean = false,
    val isFactLoading: Boolean = false,
    val factErrorMessage: String? = null,
    val filter: CatFilter = CatFilter.ALL,
    val sort: CatSort = CatSort.NAME
) {
    val selectedCatIndex: Int
        get() = allCats.indexOfFirst { it.id == selectedCatId }.coerceAtLeast(0)
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CatViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val repository: CatRepository
) : ViewModel() {

    private var factJob: Job? = null
    private var receivedFreshFact = false

    private val catQuery = MutableStateFlow(CatFilter.ALL to CatSort.NAME)

    private val _uiState = MutableStateFlow(
        CatUiState(selectedCatId = savedStateHandle["selectedCatId"] ?: 0)
    )

    val uiState: StateFlow<CatUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.createInitialCats()

            repository.observeAllCats().collect { allCats ->
                val currentId = _uiState.value.selectedCatId
                val selectedId = if (allCats.any { it.id == currentId }) {
                    currentId
                } else {
                    allCats.firstOrNull()?.id ?: 0
                }

                savedStateHandle["selectedCatId"] = selectedId

                _uiState.value = _uiState.value.copy(
                    allCats = allCats,
                    selectedCatId = selectedId
                )
            }
        }

        viewModelScope.launch {
            catQuery
                .flatMapLatest { (filter, sort) ->
                    repository.observeCats(filter, sort)
                }
                .collect { cats ->
                    _uiState.value = _uiState.value.copy(cats = cats)
                }
        }

        viewModelScope.launch {
            repository.observeCachedFact().collect { cachedFact ->
                if (cachedFact != null) {
                    _uiState.value = _uiState.value.copy(
                        catFactState = CatFactState.Success(cachedFact.fact),
                        factUpdatedAt = cachedFact.updatedAt,
                        isFactStale = !receivedFreshFact
                    )
                }
            }
        }

        viewModelScope.launch {
            uiState
                .map { it.selectedCatId }
                .distinctUntilChanged()
                .flatMapLatest { catId ->
                    if (catId == 0) {
                        flowOf(emptyList())
                    } else {
                        repository.observeCareEvents(catId)
                    }
                }
                .collect { events ->
                    _uiState.value = _uiState.value.copy(
                        careEvents = events
                    )
                }
        }
    }

    fun selectCat(catId: Int) {
        if (_uiState.value.allCats.any { it.id == catId }) {
            savedStateHandle["selectedCatId"] = catId
            _uiState.value = _uiState.value.copy(selectedCatId = catId)
        }
    }

    fun setFilter(filter: CatFilter) {
        _uiState.value = _uiState.value.copy(filter = filter)
        catQuery.value = filter to catQuery.value.second
    }

    fun setSort(sort: CatSort) {
        _uiState.value = _uiState.value.copy(sort = sort)
        catQuery.value = catQuery.value.first to sort
    }

    fun addCat() {
        viewModelScope.launch {
            repository.addCat()
        }
    }

    fun removeCat(catId: Int) {
        viewModelScope.launch {
            repository.removeCat(catId)
        }
    }

    fun updateCatNote(catId: Int, note: String) {
        viewModelScope.launch {
            repository.updateCatNote(catId, note)
        }
    }

    fun selectPreviousCat() {
        val state = _uiState.value
        val index = state.selectedCatIndex

        if (index > 0) {
            selectCat(state.allCats[index - 1].id)
        }
    }

    fun selectNextCat() {
        val state = _uiState.value
        val index = state.selectedCatIndex

        if (index < state.allCats.lastIndex) {
            selectCat(state.allCats[index + 1].id)
        }
    }

    fun feedSelectedCat() {
        updateSelectedCat("Кормление") { feedCat(it) }
    }

    fun playWithSelectedCat() {
        updateSelectedCat("Игра") { playWithCat(it) }
    }

    fun sleepSelectedCat() {
        updateSelectedCat("Сон") { sleepCat(it) }
    }

    fun resetSelectedCat() {
        updateSelectedCat("Сброс характеристик") {
            Cat(
                id = it.id,
                name = it.name,
                hunger = start_hunger,
                energy = start_energy,
                happiness = start_happiness,
                note = it.note
            )
        }
    }

    private fun updateSelectedCat(
        actionName: String,
        action: (Cat) -> Cat
    ) {
        val catId = _uiState.value.selectedCatId
        if (catId == 0) return

        viewModelScope.launch {
            repository.updateCat(catId, actionName, action)
        }
    }

    fun loadCatFact() {
        if (factJob?.isActive == true) return

        factJob = viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isFactLoading = true,
                factErrorMessage = null,
                catFactState = if (_uiState.value.catFactState is CatFactState.Success) {
                    _uiState.value.catFactState
                } else {
                    CatFactState.Loading
                }
            )

            try {
                repository.refreshCatFact()
                receivedFreshFact = true

                _uiState.value = _uiState.value.copy(
                    isFactStale = false,
                    factErrorMessage = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                handleFactError("Ошибка сервера: ${e.code()}")
            } catch (e: IOException) {
                handleFactError("Не удалось подключиться к серверу. Проверьте интернет.")
            } catch (e: Exception) {
                handleFactError("Произошла ошибка при загрузке факта.")
            } finally {
                _uiState.value = _uiState.value.copy(isFactLoading = false)
            }
        }
    }

    private fun handleFactError(message: String) {
        val hasCachedFact = _uiState.value.catFactState is CatFactState.Success

        _uiState.value = _uiState.value.copy(
            catFactState = if (hasCachedFact) {
                _uiState.value.catFactState
            } else {
                CatFactState.Error(message)
            },
            isFactStale = hasCachedFact,
            factErrorMessage = message
        )
    }

    fun cancelFactLoading() {
        factJob?.cancel()
        factJob = null

        _uiState.value = _uiState.value.copy(isFactLoading = false)

        if (_uiState.value.catFactState == CatFactState.Loading) {
            _uiState.value = _uiState.value.copy(
                catFactState = CatFactState.Idle
            )
        }
    }
}