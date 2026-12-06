
package com.example.virtulcat

import android.os.Bundle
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import kotlinx.serialization.Serializable
import com.example.virtulcat.ui.theme.VirtulCatTheme

@Serializable
data object CatListRoute : NavKey

@Serializable
data class CatDetailRoute(val catId: Int) : NavKey

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        setContent {
            VirtulCatTheme {

                val catViewModel: CatViewModel = viewModel(
                    factory = CatViewModelFactory(CatRepository())
                )

                val uiState by catViewModel.uiState.collectAsState()

                val backStack = rememberNavBackStack(CatListRoute)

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

                                onCatClick = { catId ->
                                    catViewModel.selectCat(catId)
                                    backStack.add(CatDetailRoute(catId))
                                },

                                onAddCat = {
                                    catViewModel.addCat()
                                },

                                onRemoveCat = { catId ->
                                    catViewModel.removeCat(catId)
                                }
                            )
                        }

                        entry<CatDetailRoute> { route ->

                            LaunchedEffect(route.catId) {
                                catViewModel.selectCat(route.catId)

                                if (catViewModel.uiState.value.catFactState
                                    == CatFactState.Idle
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

                                onFeed = {
                                    catViewModel.feedSelectedCat()
                                },

                                onPlay = {
                                    catViewModel.playWithSelectedCat()
                                },

                                onSleep = {
                                    catViewModel.sleepSelectedCat()
                                },

                                onReset = {
                                    catViewModel.resetSelectedCat()
                                },

                                onBack = handleBack,

                                onReloadFact = {
                                    catViewModel.loadCatFact()
                                }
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
    onReloadFact: () -> Unit
) {
    val cat = uiState.cats.firstOrNull {
        it.id == catId
    }

    if (cat == null) {
        Text("Котик не найден")
        return
    }

    val index = uiState.cats.indexOfFirst {
        it.id == catId
    }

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

        Image(
            painter = painterResource(catImage),
            contentDescription = "Кот в состоянии $state"
        )

        Text(text = "🐱 ${cat.name}")

        Spacer(modifier = Modifier.height(16.dp))

        Text(text = "🍗 Сытость: ${cat.hunger}/100")
        Text(text = "⚡ Энергия: ${cat.energy}/100")
        Text(text = "💕 Счастье: ${cat.happiness}/100")

        Spacer(modifier = Modifier.height(16.dp))

        Text(text = "Состояние: $state")

        val message = getStateMessage(state)

        if (message.isNotEmpty()) {
            Text(text = message)
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            enabled = index > 0,
            onClick = onPrevious
        ) {
            Text("⬅️ Предыдущий")
        }

        Button(
            enabled = index < uiState.cats.lastIndex,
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

        Spacer(modifier = Modifier.height(24.dp))

        Text("🐾 Факт о котиках")

        Spacer(modifier = Modifier.height(8.dp))

        when (val factState = uiState.catFactState) {

            is CatFactState.Idle -> {
                Text("Нажмите кнопку, чтобы получить факт.")
            }

            is CatFactState.Loading -> {
                Text("Загружаем интересный факт...")
            }

            is CatFactState.Success -> {
                Text(
                    text = factState.fact,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is CatFactState.Error -> {
                Text(factState.message)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onReloadFact,
            enabled = uiState.catFactState !is CatFactState.Loading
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
