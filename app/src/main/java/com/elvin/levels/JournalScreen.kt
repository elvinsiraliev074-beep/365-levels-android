package com.elvin.levels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun JournalScreen(
    entries: List<StickyNote>,
    onEdit: (StickyNote) -> Unit,
    onDelete: (StickyNote) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val shown = entries.filter {
        query.isBlank() || it.title.contains(query, true) || it.body.contains(query, true)
    }.sortedByDescending { it.title }
    Column(Modifier.fillMaxSize()) {
        Text("Дневник", style = MaterialTheme.typography.titleMedium)
        Text("Записи по датам. Они сохраняются в общей резервной копии.", color = Color(0xFF91A4C1), style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("Поиск по записям") },
            leadingIcon = { Icon(Icons.Default.Search, null) }
        )
        if (shown.isEmpty()) {
            Text("Записей пока нет. Нажми + и добавь первую запись.", color = Color(0xFF91A4C1), modifier = Modifier.padding(vertical = 18.dp))
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(shown, key = { it.id }) { entry ->
                val date = runCatching { LocalDate.parse(entry.title) }.getOrNull()
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101A2D)),
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().clickable { onEdit(entry) }
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                date?.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))) ?: entry.title,
                                modifier = Modifier.weight(1f), color = Color(0xFF64D5C2),
                                style = MaterialTheme.typography.titleSmall
                            )
                            IconButton(onClick = { onEdit(entry) }) { Icon(Icons.Default.Edit, "Изменить", tint = Color(0xFF91A4C1)) }
                            IconButton(onClick = { onDelete(entry) }) { Icon(Icons.Default.Delete, "Удалить", tint = Color(0xFF91A4C1)) }
                        }
                        Text(entry.body, color = Color.White, maxLines = 12)
                    }
                }
            }
        }
    }
}

@Composable
fun JournalDialog(
    initial: StickyNote?,
    save: (String, String) -> Unit,
    close: () -> Unit
) {
    var date by remember(initial?.id) { mutableStateOf(initial?.title ?: LocalDate.now().toString()) }
    var body by remember(initial?.id) { mutableStateOf(initial?.body.orEmpty()) }
    val validDate = runCatching { LocalDate.parse(date) }.isSuccess
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (initial == null) "Новая запись" else "Изменить запись") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text("Дата (ГГГГ-ММ-ДД)") }, singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text("Что произошло? Мысли и итоги дня") }, minLines = 5, maxLines = 10)
                if (!validDate && date.isNotBlank()) Text("Укажи дату в формате ГГГГ-ММ-ДД.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = validDate && body.isNotBlank(), onClick = { save(date, body) }) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = close) { Text("Отмена") } }
    )
}
