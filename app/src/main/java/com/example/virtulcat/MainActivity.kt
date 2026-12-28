
package com.example.virtulcat

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.virtulcat.ui.theme.VirtulCatTheme

@Serializable
data object CatListRoute : NavKey

@Serializable
data class CatDetailRoute(val catId: Int) : NavKey

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            VirtulCatTheme {
                val catViewModel: CatViewModel = viewModel()
                val uiState by catViewModel.uiState.collectAsState()
                val backStack = rememberNavBackStack(CatListRoute)
                val context = LocalContext.current

                var isAppInForeground by remember {
                    mutableStateOf(
                        lifecycle.currentState.isAtLeast(
                            Lifecycle.State.STARTED
                        )
                    )
                }

                DisposableEffect(lifecycle) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> {
                                isAppInForeground = true
                            }

                            Lifecycle.Event.ON_STOP -> {
                                isAppInForeground = false
                            }

                            else -> Unit
                        }
                    }

                    lifecycle.addObserver(observer)

                    onDispose {
                        lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(Unit) {
                    catViewModel.events.collect { message ->
                        Toast.makeText(
                            context,
                            message,
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                val isListVisible =
                    backStack.lastOrNull() is CatListRoute &&
                            isAppInForeground

                LaunchedEffect(isListVisible) {
                    catViewModel.setListVisible(isListVisible)

                    if (
                        isListVisible &&
                        catViewModel.uiState.value.catFactState is CatFactState.Idle
                    ) {
                        catViewModel.loadCatFact()
                    }
                }

                val handleBack: () -> Unit = {
                    if (backStack.size > 1) {
                        if (backStack.lastOrNull() is CatDetailRoute) {
                            catViewModel.cancelFactLoading()
                        }
                        backStack.removeLastOrNull()
                    }
                }

                NavDisplay(
                    backStack = backStack,
                    onBack = handleBack,
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator()
                    ),
                    entryProvider = entryProvider {
                        entry<CatListRoute> {
                            CatListScreen(
                                cats = uiState.cats,
                                totalCatsCount = uiState.allCats.size,
                                catSummary = uiState.catSummary,
                                filter = uiState.filter,
                                sort = uiState.sort,
                                searchQuery = uiState.searchQuery,
                                onSearchChange = catViewModel::setSearchQuery,
                                onFilterChange = catViewModel::setFilter,
                                onSortChange = catViewModel::setSort,
                                onCatClick = { catId ->
                                    catViewModel.selectCat(catId)
                                    backStack.add(CatDetailRoute(catId))
                                },
                                onAddCat = catViewModel::addCat,
                                onRemoveCat = catViewModel::removeCat,
                                catFactState = uiState.catFactState,
                                factUpdatedAt = uiState.factUpdatedAt,
                                isFactStale = uiState.isFactStale,
                                isFactLoading = uiState.isFactLoading,
                                factErrorMessage = uiState.factErrorMessage
                            )
                        }

                        entry<CatDetailRoute> { route ->
                            LaunchedEffect(route.catId) {
                                catViewModel.selectCat(route.catId)

                                if (
                                    catViewModel.uiState.value.catFactState is CatFactState.Idle
                                ) {
                                    catViewModel.loadCatFact()
                                }
                            }

                            CatScreen(
                                uiState = uiState,
                                catId = route.catId,
                                onPrevious = {
                                    catViewModel.selectPreviousCat()
                                    val newCatId =
                                        catViewModel.uiState.value.selectedCatId
                                    backStack[backStack.lastIndex] =
                                        CatDetailRoute(newCatId)
                                },
                                onNext = {
                                    catViewModel.selectNextCat()
                                    val newCatId =
                                        catViewModel.uiState.value.selectedCatId
                                    backStack[backStack.lastIndex] =
                                        CatDetailRoute(newCatId)
                                },
                                onFeed = catViewModel::feedSelectedCat,
                                onPlay = catViewModel::playWithSelectedCat,
                                onSleep = catViewModel::sleepSelectedCat,
                                onReset = catViewModel::resetSelectedCat,
                                onBack = handleBack,
                                onReloadFact = catViewModel::loadCatFact,
                                onNoteSave = catViewModel::updateCatNote
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun CatScreen(
    uiState: CatUiState,
    catId: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onSleep: () -> Unit,
    onReset: () -> Unit,
    onBack: () -> Unit,
    onReloadFact: () -> Unit,
    onNoteSave: (Int, String) -> Unit
) {
    val cat = uiState.selectedCat?.takeIf { it.id == catId }

    if (cat == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Котик не найден или был удалён.")

            Spacer(modifier = Modifier.height(16.dp))

            Button(onClick = onBack) {
                Text("⬅️ Вернуться к списку")
            }
        }
        return
    }

    var noteText by remember(cat.id, cat.note) {
        mutableStateOf(cat.note)
    }

    var showCareHistory by remember(cat.id) {
        mutableStateOf(false)
    }

    val index = uiState.allCats.indexOfFirst { it.id == catId }
    val state = getCatState(cat)
    val catImage = getCatImage(state)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Button(onClick = onBack) {
            Text("⬅️ Назад к списку")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text("📊 Общая сводка")
        Text("Всего котиков: ${uiState.catSummary.totalCats}")
        Text("Голодных котиков: ${uiState.catSummary.hungryCats}")

        Spacer(modifier = Modifier.height(16.dp))

        Image(
            painter = painterResource(catImage),
            contentDescription = "Кот в состоянии $state"
        )

        Text("🐱 ${cat.name}")
        Spacer(modifier = Modifier.height(16.dp))

        Text("🍗 Сытость: ${cat.hunger}/100")
        Text("⚡ Энергия: ${cat.energy}/100")
        Text("💕 Счастье: ${cat.happiness}/100")
        Spacer(modifier = Modifier.height(16.dp))

        Text("Состояние: $state")

        val message = getStateMessage(state)
        if (message.isNotEmpty()) {
            Text(message)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            enabled = index > 0,
            onClick = onPrevious
        ) {
            Text("⬅️ Предыдущий")
        }

        Button(
            enabled = index >= 0 && index < uiState.allCats.lastIndex,
            onClick = onNext
        ) {
            Text("Следующий ➡️")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            enabled = cat.hunger < 100,
            onClick = onFeed
        ) {
            Text("🍚 Покормить")
        }

        Button(
            enabled = cat.energy >= 20 && cat.hunger >= 30,
            onClick = onPlay
        ) {
            Text("🧶 Поиграть")
        }

        Button(
            enabled = cat.energy < 100,
            onClick = onSleep
        ) {
            Text("😴 Поспать")
        }

        Button(onClick = onReset) {
            Text("Сброс")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = { showCareHistory = !showCareHistory },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                if (showCareHistory) {
                    "Скрыть историю ухода"
                } else {
                    "📋 История ухода"
                }
            )
        }

        if (showCareHistory) {
            if (uiState.careEvents.isEmpty()) {
                Text("История ухода пока пуста.")
            } else {
                uiState.careEvents.forEach { event ->
                    val eventDate = SimpleDateFormat(
                        "dd.MM.yyyy HH:mm",
                        Locale.getDefault()
                    ).format(Date(event.createdAt))

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("🐾 ${event.action}")
                    Text(eventDate)
                    Text("Сытость: ${event.hungerAfter}/100")
                    Text("Энергия: ${event.energyAfter}/100")
                    Text("Счастье: ${event.happinessAfter}/100")
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text("Заметка о котике")

        OutlinedTextField(
            value = noteText,
            onValueChange = { noteText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Напишите заметку") }
        )

        Button(
            onClick = { onNoteSave(cat.id, noteText) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Сохранить заметку")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("🐾 Факт о котиках")
        Spacer(modifier = Modifier.height(8.dp))

        if (
            uiState.isFactLoading &&
            uiState.catFactState is CatFactState.Success
        ) {
            Text("Загружаем новый факт...")
        }

        when (val factState = uiState.catFactState) {
            is CatFactState.Idle -> Text("Нажмите кнопку, чтобы получить факт.")
            is CatFactState.Loading -> Text("Загружаем интересный факт.")
            is CatFactState.Success -> {
                Text(
                    text = factState.fact,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            is CatFactState.Error -> Text(factState.message)
        }

        if (uiState.factUpdatedAt != null) {
            val formattedDate = SimpleDateFormat(
                "dd.MM.yyyy HH:mm",
                Locale.getDefault()
            ).format(Date(uiState.factUpdatedAt))

            Text("Последнее обновление: $formattedDate")
        }

        if (uiState.isFactStale) {
            Text("Данные могут быть устаревшими.")
        }

        uiState.factErrorMessage?.let {
            Text(it)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onReloadFact,
            enabled = !uiState.isFactLoading
        ) {
            Text("🐈 Новый факт")
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

fun getCatImage(state: CatState): Int {
    return when (state) {
        CatState.Happy -> R.drawable.cathappy
        CatState.Sad -> R.drawable.catsad
        CatState.Bad -> R.drawable.catbad
        CatState.Normal -> R.drawable.catnormal
        CatState.Hungry -> R.drawable.cathungry
        CatState.Tired -> R.drawable.catsleep
    }
}

fun getStateMessage(state: CatState): String {
    return when (state) {
        CatState.Tired -> "⚠️ Котик устал!"
        CatState.Hungry -> "⚠️ Котик голоден!"
        CatState.Sad -> "💔 Котик грустит!"
        CatState.Bad -> "🚨 Котику плохо!"
        else -> ""
    }
}