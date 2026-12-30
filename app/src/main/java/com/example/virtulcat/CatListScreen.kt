
package com.example.virtulcat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun CatListScreen(
    cats: List<Cat>,
    totalCatsCount: Int,
    catSummary: CatSummary,
    filter: CatFilter,
    sort: CatSort,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onFilterChange: (CatFilter) -> Unit,
    onSortChange: (CatSort) -> Unit,
    onCatClick: (Int) -> Unit,
    onAddCat: () -> Unit,
    onRemoveCat: (Int) -> Unit,
    catFactState: CatFactState = CatFactState.Idle,
    factUpdatedAt: Long? = null,
    isFactStale: Boolean = false,
    isFactLoading: Boolean = false,
    factErrorMessage: String? = null
) {
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(factUpdatedAt) {
        while (true) {
            currentTime = System.currentTimeMillis()
            delay(30_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Мои коты")

        Text("📊 Общая сводка")
        Text("Всего котиков: ${catSummary.totalCats}")
        Text("Голодных котиков: ${catSummary.hungryCats}")

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isFactStale) {
                    Color(0xFFFFF0D6)
                } else {
                    Color(0xFFE0F2E9)
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Обновление данных сервера")

                Text(
                    text = if (factUpdatedAt != null) {
                        "Последнее обновление: ${formatUpdateTime(factUpdatedAt, currentTime)}"
                    } else {
                        "Данные ещё не загружались с сервера"
                    }
                )

                when {
                    isFactLoading -> {
                        Text("Получаем новые данные...")
                    }

                    isFactStale -> {
                        Text("Нет свежих данных. Показана последняя сохранённая информация.")
                        if (!factErrorMessage.isNullOrBlank()) {
                            Text("Причина: $factErrorMessage")
                        }
                    }

                    else -> {
                        Text("Данные актуальны.")
                    }
                }

                Text("Автообновление: раз в минуту, пока открыт этот экран.")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            label = { Text("Поиск котика") },
            placeholder = { Text("Введите имя котика") },
            singleLine = true
        )

        Button(
            onClick = onAddCat,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Text("Добавить кота")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Button(
                    onClick = { filterMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Фильтр: ${filter.title()}")
                }

                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { filterMenuExpanded = false }
                ) {
                    CatFilter.values().forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.title()) },
                            onClick = {
                                onFilterChange(option)
                                filterMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Button(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Сортировка: ${sort.title()}")
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    CatSort.values().forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.title()) },
                            onClick = {
                                onSortChange(option)
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        Text(
            text = "Найдено котиков: ${cats.size}",
            modifier = Modifier.padding(vertical = 8.dp)
        )

        if (cats.isEmpty()) {
            Text("По вашему запросу котики не найдены.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = cats,
                    key = { it.id }
                ) { cat ->
                    val state = getCatState(cat)
                    val isBadState = state == CatState.Bad ||
                            state == CatState.Hungry ||
                            state == CatState.Tired ||
                            state == CatState.Sad

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onCatClick(cat.id) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isBadState) {
                                Color(0xFFFFE0E0)
                            } else {
                                Color(0xFFE0F2E9)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("🐱 ${cat.name}")
                                Text("Состояние: $state")
                                Text("Сытость: ${cat.hunger}/100")
                                Text("Энергия: ${cat.energy}/100")
                                Text("Счастье: ${cat.happiness}/100")

                                if (cat.note.isNotBlank()) {
                                    Text("Заметка: ${cat.note}")
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Button(
                                    enabled = totalCatsCount > 1,
                                    onClick = { onRemoveCat(cat.id) }
                                ) {
                                    Text("Удалить")
                                }

                                if (totalCatsCount <= 1) {
                                    Text("Нельзя удалить последнего котика")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatUpdateTime(updatedAt: Long, currentTime: Long): String {
    val difference = (currentTime - updatedAt).coerceAtLeast(0L)
    val minutes = difference / 60_000L
    val hours = difference / 3_600_000L

    return when {
        minutes < 1 -> "только что"
        minutes < 60 -> "$minutes мин. назад"
        hours < 24 -> "$hours ч. назад"
        hours < 48 -> "вчера"
        else -> "${difference / 86_400_000L} дн. назад"
    }
}

private fun CatFilter.title(): String {
    return when (this) {
        CatFilter.ALL -> "Все"
        CatFilter.HAPPY -> "Счастливые"
        CatFilter.HUNGRY -> "Голодные"
        CatFilter.TIRED -> "Уставшие"
        CatFilter.SAD -> "Грустные"
        CatFilter.BAD -> "Плохое состояние"
    }
}

private fun CatSort.title(): String {
    return when (this) {
        CatSort.NAME -> "По имени"
        CatSort.HUNGER -> "По сытости"
        CatSort.ENERGY -> "По энергии"
        CatSort.HAPPINESS -> "По счастью"
    }
}
