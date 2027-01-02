package com.elvin.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate

private val organizerMuted = Color(0xFF91A4C1)
private val organizerPanel = Color(0xFF101A2D)
private val organizerNoteColors = listOf(0xFF182A49,0xFF243B61,0xFF293C58,0xFF203C40,0xFF42354E,0xFF4A3A2D,0xFF34445A,0xFF202C43)

@Composable
fun TaskScreen(
    tasks: List<TaskItem>,
    onToggle: (TaskItem) -> Unit,
    onEdit: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit
) {
    var filter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var priorityOnly by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Text("Задачи", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Сегодня","Все","Готово").forEachIndexed { index, label ->
                SegmentedButton(selected = filter == index, onClick = { filter = index }, shape = SegmentedButtonDefaults.itemShape(index, 3)) { Text(label) }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Поиск задач") },
            leadingIcon = { Icon(Icons.Default.Search, null) }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = priorityOnly, onClick = { priorityOnly = !priorityOnly }, label = { Text("Только высокий приоритет") })
            Spacer(Modifier.width(8.dp))
            Text("${tasks.count { !it.done }} активных", color = organizerMuted, style = MaterialTheme.typography.labelSmall)
        }
        val today = LocalDate.now().toString()
        val base = when (filter) {
            0 -> tasks.filter { it.dueDate <= today && !it.done }
            2 -> tasks.filter { it.done }
            else -> tasks
        }
        val shown = base.filter {
            (!priorityOnly || it.priority == 2) &&
            (query.isBlank() || it.title.contains(query, true) || it.details.contains(query, true))
        }.sortedWith(compareBy<TaskItem> { it.done }.thenBy { if (it.dueDate < today && !it.done) 0 else 1 }.thenByDescending { it.priority }.thenBy { it.dueDate }.thenBy { it.dueTime ?: "23:59" })
        if (shown.isEmpty()) Text(if (filter == 0) "На сегодня нет незавершённых задач." else "Задач пока нет. Нажми +, чтобы добавить первую.", color = organizerMuted, modifier = Modifier.padding(vertical = 18.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(shown, key = { it.id }) { task ->
                Card(colors = CardDefaults.cardColors(containerColor = organizerPanel), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = task.done, onCheckedChange = { onToggle(task) })
                        Column(Modifier.weight(1f).clickable { onEdit(task) }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(task.title, color = if (task.done) organizerMuted else Color.White)
                            Text(
                                (if (!task.done && task.dueDate < LocalDate.now().toString()) "Просрочено · " else "") +
                                    task.dueDate + (task.dueTime?.let { " · " + it } ?: "") + if (task.repeatDaily) " · ежедневно" else "",
                                color = if (!task.done && task.dueDate < LocalDate.now().toString()) Color(0xFFFF9A8B) else organizerMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(when(task.priority) { 2 -> "Высокий приоритет"; 0 -> "Низкий приоритет"; else -> "Обычный приоритет" }, color = if(task.priority == 2) Color(0xFFFF9A8B) else organizerMuted, style = MaterialTheme.typography.labelSmall)
                            if (task.details.isNotBlank()) Text(task.details, maxLines = 2, color = organizerMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onEdit(task) }) { Icon(Icons.Default.Edit, "Изменить", tint = organizerMuted) }
                        IconButton(onClick = { onDelete(task) }) { Icon(Icons.Default.Delete, "Удалить", tint = organizerMuted) }
                    }
                }
            }
        }
    }
}

@Composable
fun NoteScreen(
    notes: List<StickyNote>,
    onEdit: (StickyNote) -> Unit,
    onDelete: (StickyNote) -> Unit,
    onPin: (StickyNote) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("Все") }
    val folders = listOf("Все") + notes.map { it.folder }.distinct().sorted()
    Column(Modifier.fillMaxSize()) {
        Text("Заметки", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Поиск по заметкам") }, leadingIcon = { Icon(Icons.Default.Search, null) })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            folders.forEach { folder ->
                FilterChip(selected = selectedFolder == folder, onClick = { selectedFolder = folder }, label = { Text(folder) })
            }
        }
        val shown = notes.filter { (selectedFolder == "Все" || it.folder == selectedFolder) &&
            (query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true)) }
        if (shown.isEmpty()) Text("Заметок пока нет. Создай первую.", color = organizerMuted, modifier = Modifier.padding(vertical = 18.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(shown, key = { it.id }) { note ->
                Card(colors = CardDefaults.cardColors(containerColor = Color(organizerNoteColors[note.color.coerceIn(0, 7)])), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onEdit(note) }) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(note.title.ifBlank { "Без названия" }, modifier = Modifier.weight(1f), color = Color.White)
                            if (note.pinned) Icon(Icons.Default.PushPin, null, tint = Color(0xFF64D5C2))
                            IconButton(onClick = { onPin(note) }) { Icon(Icons.Default.PushPin, "Закрепить", tint = Color.White) }
                            IconButton(onClick = { onDelete(note) }) { Icon(Icons.Default.Delete, "Удалить", tint = Color.White) }
                        }
                        Text(note.body, color = Color(0xFFE2E9F5), maxLines = 8)
                    }
                }
            }
        }
    }
}

@Composable
fun TaskDialog(initial: TaskItem?, save: (String, String, String, String?, Boolean, Int, String?) -> Unit, close: () -> Unit) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var details by remember(initial?.id) { mutableStateOf(initial?.details.orEmpty()) }
    var date by remember(initial?.id) { mutableStateOf(initial?.dueDate ?: LocalDate.now().toString()) }
    var time by remember(initial?.id) { mutableStateOf(initial?.dueTime.orEmpty()) }
    var reminder by remember(initial?.id) { mutableStateOf(initial?.reminderTime.orEmpty()) }
    var repeat by remember(initial?.id) { mutableStateOf(initial?.repeatDaily ?: false) }
    var priority by remember(initial?.id) { mutableIntStateOf(initial?.priority ?: 1) }
    AlertDialog(onDismissRequest = close, title = { Text(if (initial == null) "Новая задача" else "Изменить задачу") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Название") }, singleLine = true)
            OutlinedTextField(details, { details = it }, label = { Text("Описание") }, minLines = 2, maxLines = 3)
            OutlinedTextField(date, { date = it }, label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true)
            OutlinedTextField(time, { time = it }, label = { Text("Время (ЧЧ:ММ)") }, singleLine = true)
            OutlinedTextField(reminder, { reminder = it }, label = { Text("Напоминание (ЧЧ:ММ)") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(repeat, { repeat = it }); Text("Повторять ежедневно") }
            Text("Приоритет")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Низкий", "Обычный", "Высокий").forEachIndexed { index, label ->
                    SegmentedButton(selected = priority == index, onClick = { priority = index }, shape = SegmentedButtonDefaults.itemShape(index, 3)) { Text(label) }
                }
            }
        }
    }, confirmButton = {
        val validDate = runCatching { LocalDate.parse(date) }.isSuccess
        val validTime = { value: String -> value.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$")) }
        TextButton(enabled = title.isNotBlank() && validDate && (time.isBlank() || validTime(time)) && (reminder.isBlank() || validTime(reminder)), onClick = {
            save(title, details, date, time.takeIf { it.isNotBlank() }, repeat, priority, reminder.takeIf { it.isNotBlank() })
        }) { Text("Сохранить") }
    }, dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}

@Composable
fun NoteDialog(initial: StickyNote?, save: (String, String, Int, Boolean, String) -> Unit, close: () -> Unit) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    var color by remember(initial?.id) { mutableIntStateOf(initial?.color ?: 0) }
    var pinned by remember(initial?.id) { mutableStateOf(initial?.pinned ?: false) }
    var folder by remember(initial?.id) { mutableStateOf(initial?.folder ?: "Общее") }
    AlertDialog(onDismissRequest = close, title = { Text(if (initial == null) "Новая заметка" else "Заметка") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Заголовок") }, singleLine = true)
            OutlinedTextField(body, { body = it }, label = { Text("Текст заметки") }, minLines = 4, maxLines = 8)
            OutlinedTextField(folder, { folder = it.take(40) }, label = { Text("Папка") }, singleLine = true)
            Text("Цвет заметки")
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                organizerNoteColors.forEachIndexed { index, value ->
                    Box(Modifier.size(28.dp).background(Color(value), RoundedCornerShape(8.dp)).clickable { color = index })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(pinned, { pinned = it }); Text("Закрепить наверху") }
        }
    }, confirmButton = { TextButton(enabled = body.isNotBlank() && folder.isNotBlank(), onClick = { save(title, body, color, pinned, folder.trim()) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } })
}
