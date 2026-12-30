package com.elvin.levels

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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

private val WorkspacePanel = Color(0xFF101A2D)
private val WorkspaceMuted = Color(0xFF91A4C1)
private val WorkspaceGreen = Color(0xFF64D5C2)
private val WorkspaceRed = Color(0xFFFF9A8B)

@Composable
fun WorkspaceScreen(db: LevelDatabase, refreshKey: Int, onChanged: () -> Unit) {
    var section by remember { mutableIntStateOf(0) }
    var showProject by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectItem?>(null) }
    var showFinance by remember { mutableStateOf(false) }
    var editingFinance by remember { mutableStateOf<FinanceItem?>(null) }
    var showBudget by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var financeMonth by remember { mutableStateOf(YearMonth.now()) }
    var financeYear by remember { mutableIntStateOf(LocalDate.now().year) }
    val projects = remember(refreshKey) { db.projects() }
    val finance = remember(refreshKey) { db.financeItems() }
    val goals = remember(refreshKey) { db.savingsGoals() }
    val monthKey = financeMonth.toString()
    val monthFinance = finance.filter { runCatching { YearMonth.from(LocalDate.parse(it.date)) }.getOrNull() == financeMonth }
    val income = monthFinance.filter { it.income }.sumOf { it.amount }
    val expense = monthFinance.filter { !it.income }.sumOf { it.amount }
    val budgets = remember(refreshKey, monthKey) { db.budgets(monthKey) }
    val money = NumberFormat.getNumberInstance(Locale("ru", "RU"))
    val monthLabel = financeMonth.format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))).replaceFirstChar { it.uppercase() }
    Column(Modifier.fillMaxSize()) {
        Text("Пространство", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Проекты", "Финансы", "Бюджет", "Копилка").forEachIndexed { index, label ->
                SegmentedButton(selected = section == index, onClick = { section = index }, shape = SegmentedButtonDefaults.itemShape(index, 4)) { Text(label, style = MaterialTheme.typography.labelSmall) }
            }
        }
        when (section) {
            0 -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Мои проекты", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { showProject = true }) { Icon(Icons.Default.Add, null); Text("Проект") }
                }
                val labels = listOf("Запланировано", "В работе", "Завершено")
                if (projects.isEmpty()) Text("Создай проект и отслеживай его движение по этапам.", color = WorkspaceMuted, modifier = Modifier.padding(vertical = 18.dp))
                Row(
                    Modifier.weight(1f).fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    labels.forEachIndexed { index, label ->
                        Column(
                            Modifier.width(260.dp).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Card(
                                Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = WorkspacePanel)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(label, style = MaterialTheme.typography.titleSmall)
                                    Text(projects.count { it.status == index }.toString(), color = WorkspaceMuted)
                                }
                            }
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(projects.filter { it.status == index }, key = { it.id }) { p ->
                                    Card(
                                        Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = WorkspacePanel)
                                    ) {
                                        Column(
                                            Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    p.name,
                                                    modifier = Modifier.weight(1f),
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                IconButton(onClick = { editingProject = p; showProject = true }) { Icon(Icons.Default.Edit, "Изменить проект") }
                                                IconButton(onClick = { db.deleteProject(p.id); onChanged() }) {
                                                    Icon(Icons.Default.Delete, "Удалить проект")
                                                }
                                            }
                                            if (p.description.isNotBlank()) Text(p.description, color = WorkspaceMuted)
                                            labels.forEachIndexed { next, nextLabel ->
                                                if (next != index) {
                                                    TextButton(
                                                        onClick = {
                                                            db.saveProject(p.id, p.name, p.description, next)
                                                            onChanged()
                                                        }
                                                    ) { Text("→ $nextLabel", style = MaterialTheme.typography.labelSmall) }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (projects.none { it.status == index }) {
                                    item { Text("Пока пусто", color = WorkspaceMuted, modifier = Modifier.padding(8.dp)) }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Учёт денег", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { editingFinance = null; showFinance = true }) { Icon(Icons.Default.Add, null); Text("Операция") }
                }
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WorkspacePanel)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { financeMonth = financeMonth.minusMonths(1) }) { Text("‹") }
                            Text(monthLabel, style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { financeMonth = financeMonth.plusMonths(1) }) { Text("›") }
                        }
                        Text("Баланс за месяц", color = WorkspaceMuted)
                        Text(money.format(income - expense) + " ₽", style = MaterialTheme.typography.headlineMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Доходы: " + money.format(income) + " ₽", color = WorkspaceGreen)
                            Text("Расходы: " + money.format(expense) + " ₽", color = WorkspaceRed)
                        }
                    }
                }
                val yearFinance = finance.filter { it.date.startsWith("$financeYear-") }
                val yearIncome = yearFinance.filter { it.income }.sumOf { it.amount }
                val yearExpense = yearFinance.filter { !it.income }.sumOf { it.amount }
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WorkspacePanel)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Итоги года", style = MaterialTheme.typography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { financeYear-- }) { Text("‹") }
                                Text(financeYear.toString())
                                TextButton(onClick = { if(financeYear < LocalDate.now().year) financeYear++ }) { Text("›", color = if(financeYear < LocalDate.now().year) MaterialTheme.colorScheme.primary else WorkspaceMuted) }
                            }
                        }
                        Text("Доходы: ${money.format(yearIncome)} ₽", color = WorkspaceGreen)
                        Text("Расходы: ${money.format(yearExpense)} ₽", color = WorkspaceRed)
                        Text("Итог: ${money.format(yearIncome-yearExpense)} ₽", style = MaterialTheme.typography.titleMedium)
                        Text("Операций: ${yearFinance.size}", color = WorkspaceMuted, style = MaterialTheme.typography.labelSmall)
                    }
                }
                val byCategory = monthFinance.filter { !it.income }.groupBy { it.category }.mapValues { it.value.sumOf { f -> f.amount } }.toList().sortedByDescending { it.second }
                if (byCategory.isNotEmpty()) {
                    Text("Расходы по категориям", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                    byCategory.take(5).forEach { (name, total) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(name, color = WorkspaceMuted); Text(money.format(total) + " ₽") } }
                }
                if (monthFinance.isEmpty()) Text("За этот месяц операций нет. Добавь доход или расход.", color = WorkspaceMuted, modifier = Modifier.padding(vertical = 18.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(monthFinance, key = { it.id }) { f ->
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WorkspacePanel)) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Text(f.title); Text(f.category + " · " + f.date, color = WorkspaceMuted, style = MaterialTheme.typography.labelSmall) }
                                Text((if (f.income) "+" else "−") + money.format(f.amount) + " ₽", color = if (f.income) WorkspaceGreen else WorkspaceRed)
                                IconButton(onClick = { editingFinance = f; showFinance = true }) { Icon(Icons.Default.Edit, "Изменить операцию") }
                                IconButton(onClick = { db.deleteFinance(f.id); onChanged() }) { Icon(Icons.Default.Delete, "Удалить операцию") }
                            }
                        }
                    }
                }
            }
            2 -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Лимиты расходов", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { showBudget = true }) { Icon(Icons.Default.Add, null); Text("Лимит") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { financeMonth = financeMonth.minusMonths(1) }) { Text("‹") }
                    Text(monthLabel, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { financeMonth = financeMonth.plusMonths(1) }) { Text("›") }
                }
                val monthExpenses = finance.filter { !it.income && it.date.startsWith(monthKey) }.groupBy { it.category }.mapValues { it.value.sumOf { f -> f.amount } }
                if (budgets.isEmpty()) Text("Установи лимит по категории и контролируй расходы за месяц.", color = WorkspaceMuted, modifier = Modifier.padding(vertical = 18.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(budgets, key = { it.id }) { b ->
                        val spent = monthExpenses[b.category] ?: 0L
                        val ratio = (spent.toFloat() / b.limitAmount.toFloat()).coerceIn(0f, 1f)
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WorkspacePanel)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(b.category, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { db.deleteBudget(b.id); onChanged() }) { Icon(Icons.Default.Delete, "Удалить лимит") }
                                }
                                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), color = if (spent > b.limitAmount) WorkspaceRed else WorkspaceGreen)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Потрачено: ${money.format(spent)} ₽", color = if (spent > b.limitAmount) WorkspaceRed else WorkspaceMuted)
                                    Text("Лимит: ${money.format(b.limitAmount)} ₽", color = WorkspaceMuted)
                                }
                                Text(if (spent > b.limitAmount) "Превышение: ${money.format(spent - b.limitAmount)} ₽" else "Осталось: ${money.format(b.limitAmount - spent)} ₽", color = if (spent > b.limitAmount) WorkspaceRed else WorkspaceGreen)
                            }
                        }
                    }
                }
            }
            else -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Финансовые цели", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onClick = { showGoal = true }) { Icon(Icons.Default.Add, null); Text("Цель") }
                }
                val totalSaved = goals.sumOf { it.saved }
                Text("Накоплено всего: ${money.format(totalSaved)} ₽", color = WorkspaceGreen, style = MaterialTheme.typography.titleMedium)
                if (goals.isEmpty()) Text("Создай цель накоплений и обновляй сумму по мере пополнения.", color = WorkspaceMuted, modifier = Modifier.padding(vertical = 18.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(goals, key = { it.id }) { g ->
                        val ratio = (g.saved.toFloat() / g.target.toFloat()).coerceIn(0f, 1f)
                        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = WorkspacePanel)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(g.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    IconButton(onClick = { db.deleteSavingsGoal(g.id); onChanged() }) { Icon(Icons.Default.Delete, "Удалить цель") }
                                }
                                LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), color = WorkspaceGreen)
                                Text("${money.format(g.saved)} ₽ из ${money.format(g.target)} ₽", color = WorkspaceMuted)
                                Text("Осталось: ${money.format((g.target - g.saved).coerceAtLeast(0))} ₽ · ${(ratio * 100).toInt()}%", color = WorkspaceGreen)
                                if (g.targetDate != null) Text("Срок: ${g.targetDate}", color = WorkspaceMuted, style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(onClick = { editingGoal = g }) { Text("Изменить сумму") }
                                    Button(enabled = g.saved < g.target, onClick = { db.saveSavingsGoal(g.id, g.name, g.target, (g.saved + 500).coerceAtMost(g.target), g.targetDate); onChanged() }) { Text("+500 ₽") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showProject) {
        val initial = editingProject
        var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
        var description by remember(initial?.id) { mutableStateOf(initial?.description.orEmpty()) }
        var status by remember(initial?.id) { mutableIntStateOf(initial?.status ?: 0) }
        AlertDialog(onDismissRequest = { showProject = false; editingProject = null }, title = { Text(if(initial==null) "Новый проект" else "Изменить проект") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
            OutlinedTextField(description, { description = it }, label = { Text("Описание") }, minLines = 2)
            Text("Этап проекта", color = WorkspaceMuted)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("План","В работе","Готово").forEachIndexed { index, label ->
                    SegmentedButton(selected = status==index, onClick={status=index}, shape=SegmentedButtonDefaults.itemShape(index,3)) { Text(label, style=MaterialTheme.typography.labelSmall) }
                }
            }
        } }, confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { db.saveProject(initial?.id, name, description, status); showProject = false; editingProject = null; onChanged() }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = { showProject = false; editingProject = null }) { Text("Отмена") } })
    }
    if (showFinance) {
        val initial = editingFinance
        var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
        var amount by remember(initial?.id) { mutableStateOf(initial?.amount?.toString().orEmpty()) }
        var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "Другое") }
        var isIncome by remember(initial?.id) { mutableStateOf(initial?.income ?: false) }
        var date by remember(initial?.id) { mutableStateOf(initial?.date ?: LocalDate.now().toString()) }
        val validDate = runCatching { LocalDate.parse(date) }.isSuccess
        AlertDialog(onDismissRequest = { showFinance = false; editingFinance = null }, title = { Text(if(initial==null) "Новая операция" else "Изменить операцию") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !isIncome, onClick = { isIncome = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("Расход") }
                SegmentedButton(selected = isIncome, onClick = { isIncome = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("Доход") }
            }
            OutlinedTextField(title, { title = it }, label = { Text("Название") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма в рублях") }, singleLine = true)
            OutlinedTextField(category, { category = it }, label = { Text("Категория") }, singleLine = true)
            OutlinedTextField(date, { date = it }, label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true)
            if(!validDate) Text("Проверь формат даты.", color=MaterialTheme.colorScheme.error)
        } }, confirmButton = { val parsed = amount.trim().toLongOrNull(); TextButton(enabled = title.isNotBlank() && parsed != null && parsed > 0 && category.isNotBlank() && validDate, onClick = {
            if(initial==null) db.addFinance(title, parsed!!, category, isIncome, date) else db.updateFinance(initial.id,title,parsed!!,category,isIncome,date)
            showFinance = false; editingFinance = null; onChanged()
        }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = { showFinance = false; editingFinance = null }) { Text("Отмена") } })
    }
    if (showBudget) {
        var category by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showBudget = false }, title = { Text("Лимит на месяц") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(category, { category = it }, label = { Text("Категория расходов") }, singleLine = true)
            OutlinedTextField(amount, { amount = it }, label = { Text("Лимит в рублях") }, singleLine = true)
            Text("Период: $monthLabel", color = WorkspaceMuted)
        } }, confirmButton = { val parsed = amount.trim().toLongOrNull(); TextButton(enabled = category.isNotBlank() && parsed != null && parsed > 0, onClick = { db.saveBudget(category, monthKey, parsed!!); showBudget = false; onChanged() }) { Text("Сохранить") } }, dismissButton = { TextButton(onClick = { showBudget = false }) { Text("Отмена") } })
    }
    editingGoal?.let { goal ->
        var newSaved by remember(goal.id) { mutableStateOf(goal.saved.toString()) }
        AlertDialog(
            onDismissRequest = { editingGoal = null },
            title = { Text("Изменить накопления") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(goal.name, color = WorkspaceMuted)
                    OutlinedTextField(newSaved, { newSaved = it }, label = { Text("Накоплено, ₽") }, singleLine = true)
                    Text("Цель: ${money.format(goal.target)} ₽", color = WorkspaceMuted)
                }
            },
            confirmButton = {
                val parsed = newSaved.trim().toLongOrNull()
                TextButton(enabled = parsed != null && parsed in 0..goal.target, onClick = {
                    db.saveSavingsGoal(goal.id, goal.name, goal.target, parsed!!, goal.targetDate)
                    editingGoal = null
                    onChanged()
                }) { Text("Сохранить") }
            },
            dismissButton = { TextButton(onClick = { editingGoal = null }) { Text("Отмена") } }
        )
    }
    if (showGoal) {
        var name by remember { mutableStateOf("") }; var target by remember { mutableStateOf("") }; var saved by remember { mutableStateOf("0") }; var date by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showGoal = false }, title = { Text("Новая цель накоплений") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("На что копишь") }, singleLine = true)
            OutlinedTextField(target, { target = it }, label = { Text("Целевая сумма, ₽") }, singleLine = true)
            OutlinedTextField(saved, { saved = it }, label = { Text("Уже накоплено, ₽") }, singleLine = true)
            OutlinedTextField(date, { date = it }, label = { Text("Срок (ГГГГ-ММ-ДД), необязательно") }, singleLine = true)
        } }, confirmButton = { val t = target.trim().toLongOrNull(); val v = saved.trim().toLongOrNull(); val d = date.trim().takeIf { it.isNotBlank() }; val validDate = d == null || runCatching { LocalDate.parse(d) }.isSuccess
            TextButton(enabled = name.isNotBlank() && t != null && t > 0 && v != null && v in 0..t && validDate, onClick = { db.saveSavingsGoal(null, name, t!!, v!!, d); showGoal = false; onChanged() }) { Text("Создать") }
        }, dismissButton = { TextButton(onClick = { showGoal = false }) { Text("Отмена") } })
    }
}
