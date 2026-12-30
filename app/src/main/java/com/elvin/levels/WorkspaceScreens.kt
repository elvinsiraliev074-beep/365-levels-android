package com.elvin.levels

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WorkspaceScreen(db: LevelDatabase, refreshKey: Int, onChanged: () -> Unit) {
    var section by remember { mutableIntStateOf(0) }
    var showProject by remember { mutableStateOf(false) }
    var showFinance by remember { mutableStateOf(false) }
    var financeMonth by remember { mutableStateOf(YearMonth.now()) }
    val projects = remember(refreshKey) { db.projects() }
    val finance = remember(refreshKey) { db.financeItems() }
    val monthFinance = finance.filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) }.getOrNull() == financeMonth }
    val income = monthFinance.filter { it.income }.sumOf { it.amount }
    val expense = monthFinance.filter { !it.income }.sumOf { it.amount }
    val money = NumberFormat.getNumberInstance(Locale("ru", "RU"))
    Column(Modifier.fillMaxSize()) {
        Text("Пространство", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(selected = section == 0, onClick = { section = 0 }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Проекты") }
            SegmentedButton(selected = section == 1, onClick = { section = 1 }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Финансы") }
        }
        if (section == 0) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Мои проекты", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { showProject = true }) { Icon(Icons.Default.Add, null); Text("Проект") }
            }
            val labels = listOf("Запланировано", "В работе", "Завершено")
            if (projects.isEmpty()) Text("Создай проект и отслеживай его движение по этапам.", color = Color(0xFF91A4C1), modifier = Modifier.padding(vertical = 18.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(projects, key = { it.id }) { p ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF101A2D))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                IconButton(onClick = { db.deleteProject(p.id); onChanged() }) { Icon(Icons.Default.Delete, "Удалить проект") }
                            }
                            if (p.description.isNotBlank()) Text(p.description, color = Color(0xFF91A4C1))
                            Text("Этап: " + labels[p.status.coerceIn(0, 2)], color = Color(0xFF64D5C2))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                labels.forEachIndexed { index, label ->
                                    FilterChip(selected = p.status == index, onClick = { db.saveProject(p.id, p.name, p.description, index); onChanged() }, label = { Text(label) })
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Учёт денег", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { showFinance = true }) { Icon(Icons.Default.Add, null); Text("Операция") }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF101A2D))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { financeMonth = financeMonth.minusMonths(1) }) { Text("‹") }
                        Text(financeMonth.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { financeMonth = financeMonth.plusMonths(1) }) { Text("›") }
                    }
                    Text("Итоги за месяц", color = Color(0xFF91A4C1))
                    Text(money.format(income - expense) + " ₽", style = MaterialTheme.typography.headlineMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Доходы: " + money.format(income) + " ₽", color = Color(0xFF64D5C2))
                        Text("Расходы: " + money.format(expense) + " ₽", color = Color(0xFFFF9A8B))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (monthFinance.isNotEmpty()) {
                val byCategory = monthFinance.filter { !it.income }.groupBy { it.category }.mapValues { entry -> entry.value.sumOf { it.amount } }.toList().sortedByDescending { it.second }
                if (byCategory.isNotEmpty()) {
                    Text("Расходы по категориям", style = MaterialTheme.typography.titleSmall)
                    byCategory.forEach { (categoryName, total) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(categoryName, color = Color(0xFF91A4C1))
                            Text(money.format(total) + " ₽")
                        }
                    }
                }
            }
            if (monthFinance.isEmpty()) Text("За этот месяц операций нет. Добавь доход или расход.", color = Color(0xFF91A4C1), modifier = Modifier.padding(vertical = 18.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(monthFinance, key = { it.id }) { f ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF101A2D))) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.title)
                                Text(f.category + " · " + f.date, color = Color(0xFF91A4C1), style = MaterialTheme.typography.labelSmall)
                            }
                            Text((if (f.income) "+" else "−") + money.format(f.amount) + " ₽", color = if (f.income) Color(0xFF64D5C2) else Color(0xFFFF9A8B))
                            IconButton(onClick = { db.deleteFinance(f.id); onChanged() }) { Icon(Icons.Default.Delete, "Удалить операцию") }
                        }
                    }
                }
            }
        }
    }
    if (showProject) {
        var name by remember { mutableStateOf("") }
        var description by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showProject = false }, title = { Text("Новый проект") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Описание") }, minLines = 2)
            }
        }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { db.saveProject(null, name, description, 0); showProject = false; onChanged() }) { Text("Создать") } },
            dismissButton = { TextButton(onClick = { showProject = false }) { Text("Отмена") } })
    }
    if (showFinance) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Другое") }
        var isIncome by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { showFinance = false }, title = { Text("Новая операция") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = !isIncome, onClick = { isIncome = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Расход") }
                    SegmentedButton(selected = isIncome, onClick = { isIncome = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Доход") }
                }
                OutlinedTextField(title, { title = it }, label = { Text("Название") }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("Сумма в рублях") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Категория") }, singleLine = true)
            }
        }, confirmButton = {
            val parsed = amount.trim().toLongOrNull()
            TextButton(enabled = title.isNotBlank() && parsed != null && parsed > 0 && category.isNotBlank(), onClick = {
                db.addFinance(title, parsed!!, category, isIncome, LocalDate.now().toString()); showFinance = false; onChanged()
            }) { Text("Сохранить") }
        }, dismissButton = { TextButton(onClick = { showFinance = false }) { Text("Отмена") } })
    }
}
