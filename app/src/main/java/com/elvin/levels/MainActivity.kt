package com.elvin.levels

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.platform.LocalContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Bg = Color(0xFF000000)
private val Panel = Color(0xFF191919)
private val Blue = Color(0xFF168BFF)
private val Green = Color(0xFF00D45A)
private val Muted = Color(0xFF929292)

class MainActivity : ComponentActivity() {
    private lateinit var db: LevelDatabase
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = LevelDatabase(this)
        db.rolloverDailyTasks(LocalDate.now())
        ReminderScheduler.scheduleAll(this, db)
        TaskReminderScheduler.scheduleAll(this, db)
        setContent { LevelsApp(db) }
    }

    override fun onResume() {
        super.onResume()
        if (::db.isInitialized) ProgressWidgetProvider.refresh(this)
    }
}

@Composable
private fun LevelsApp(db: LevelDatabase) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(3) }
    var backupMessage by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val result = runCatching { context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(db.backup()) } ?: error("Не удалось сохранить файл") }
            backupMessage = if (result.isSuccess) "Резервная копия сохранена" else "Не удалось сохранить резервную копию"
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val result = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Не удалось открыть файл") }.onSuccess { db.restore(it); ReminderScheduler.scheduleAll(context, db); TaskReminderScheduler.scheduleAll(context, db); refresh++; backupMessage = "Резервная копия импортирована" }.onFailure { backupMessage = "Ошибка импорта: проверь JSON-файл" }
        }
    }
    var showAdd by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Habit?>(null) }
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StickyNote?>(null) }
    var showJournalDialog by remember { mutableStateOf(false) }
    var editingJournal by remember { mutableStateOf<StickyNote?>(null) }
    var showArchived by remember { mutableStateOf(false) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var reportYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val habits = remember(refresh, showArchived) { db.habits(showArchived) }
    val entries = remember(refresh) { db.entries() }
    val tasks = remember(refresh) { db.tasks() }
    val notes = remember(refresh) { db.notes() }
    val active = habits.filter { !it.archived }
    val totalXp = entries.count { it.done } * 10
    val level = totalXp / 100 + 1
    val today = LocalDate.now()
    val scheduledToday = active.filter { today.dayOfWeek.value in it.days }
    val doneToday = scheduledToday.count { h -> entries.any { it.habitId == h.id && it.date == today.toString() && it.done } }

    MaterialTheme(colorScheme = darkColorScheme(primary = Blue, secondary = Green, background = Bg, surface = Panel)) {
        Scaffold(containerColor = Bg, bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF171717),
                contentColor = Color.White,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    icon = { Icon(Icons.Default.Check, "Привычки") },
                    label = { Text("Привычки") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = Green, indicatorColor = Color(0xFF26352B), unselectedIconColor = Muted, unselectedTextColor = Muted)
                )
                NavigationBarItem(
                    selected = tab == 5,
                    onClick = { tab = 5 },
                    icon = { Icon(Icons.Default.BarChart, "Аналитика") },
                    label = { Text("Аналитика") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = Green, indicatorColor = Color(0xFF26352B), unselectedIconColor = Muted, unselectedTextColor = Muted)
                )
                NavigationBarItem(
                    selected = tab !in listOf(3, 5),
                    onClick = { tab = 6 },
                    icon = { Icon(Icons.Default.AccountBalanceWallet, "Ещё") },
                    label = { Text("Ещё") },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Green, selectedTextColor = Green, indicatorColor = Color(0xFF26352B), unselectedIconColor = Muted, unselectedTextColor = Muted)
                )
            }
        }, floatingActionButton = {
            if (tab in 1..3 || tab == 7) FloatingActionButton(onClick = { when(tab) { 1 -> { editingTask=null; showTaskDialog=true }; 2 -> { editingNote=null; showNoteDialog=true }; 7 -> { editingJournal=null; showJournalDialog=true }; else -> { editing=null; showAdd=true } } }, containerColor = Blue) { Icon(Icons.Default.Add,"Добавить") }
        }) { pad ->
            Column(Modifier.fillMaxSize().padding(pad).padding(horizontal=16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top=18.dp,bottom=14.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                    Column {
                        Text(
                            when (tab) {
                                3 -> "Привычки"
                                5 -> "Аналитика"
                                6 -> "Ещё"
                                8 -> "Проекты и финансы"
                                0 -> "Сегодня"
                                1 -> "Задачи"
                                2 -> "Заметки"
                                4 -> "Календарь"
                                7 -> "Дневник"
                                else -> "365 LEVELS"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            when (tab) {
                                3 -> today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale("ru"))).replaceFirstChar { it.uppercase() }
                                5 -> "Твои результаты и регулярность"
                                6 -> "Все инструменты в одном месте"
                                else -> "Твоя система прогресса"
                            },
                            color = Muted,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text("LVL $level", color=Green, fontWeight=FontWeight.Bold)
                }
                when(tab) {
                    0 -> {
                        CardBlock {
                            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale("ru"))).replaceFirstChar { it.uppercase() }, color=Muted)
                            Text("$doneToday / ${scheduledToday.size}", style=MaterialTheme.typography.headlineLarge, fontWeight=FontWeight.Bold)
                            LinearProgressIndicator(progress={ if(scheduledToday.isEmpty()) 0f else doneToday.toFloat()/scheduledToday.size }, modifier=Modifier.fillMaxWidth(), color=Green)
                            Text("Сегодня выполнено", color=Muted)
                        }
                        Spacer(Modifier.height(14.dp))
                        val todayTasks = tasks.filter { it.dueDate <= today.toString() && !it.done }
                        if (todayTasks.isNotEmpty()) {
                            Text("Задачи на сегодня", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
                            todayTasks.take(3).forEach { task ->
                                CardBlock {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(checked = task.done, onCheckedChange = {
                                            db.setTaskDone(task.id, it)
                                            if (it) TaskReminderScheduler.cancel(context, task.id)
                                            else db.tasks().firstOrNull { current -> current.id == task.id }?.let { current -> TaskReminderScheduler.schedule(context, current) }
                                            refresh++
                                        })
                                        Column(Modifier.weight(1f)) {
                                            Text(task.title, fontWeight = FontWeight.SemiBold)
                                            Text(task.dueDate + (task.dueTime?.let { " · " + it } ?: ""), color = Muted, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            if (todayTasks.size > 3) Text("Ещё ${todayTasks.size - 3} задач — во вкладке «Задачи»", color = Muted, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(8.dp))
                        }
                        Text("Привычки на сегодня", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.SemiBold)
                        Text("Серия: ${active.maxOfOrNull { streak(it, entries, today) } ?: 0} дней",color=Muted,style=MaterialTheme.typography.labelSmall)
                        if (scheduledToday.isEmpty()) EmptyText("На сегодня привычек нет. Добавь привычку и выбери дни.")
                        LazyColumn(Modifier.weight(1f), contentPadding=PaddingValues(vertical=8.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                            items(scheduledToday, key={it.id}) { h ->
                                val todayEntry = entries.firstOrNull { it.habitId==h.id && it.date==today.toString() }
                                val checked = todayEntry?.done == true
                                val skipped = todayEntry?.skipped == true
                                HabitRow(h,checked,skipped,{ db.mark(h.id,today,!checked); ProgressWidgetProvider.refresh(context); refresh++ }, { db.skip(h.id,today,!skipped); refresh++ }, { editing=h; showAdd=true })
                            }
                        }
                    }
                    1 -> TaskScreen(tasks, { t -> db.setTaskDone(t.id, !t.done); if(t.done) db.tasks().firstOrNull{it.id==t.id}?.let{TaskReminderScheduler.schedule(context,it)} else TaskReminderScheduler.cancel(context,t.id); refresh++ }, { t -> editingTask=t; showTaskDialog=true }, { t -> TaskReminderScheduler.cancel(context,t.id); db.deleteTask(t.id); refresh++ })
                    2 -> NoteScreen(notes, { n -> editingNote=n; showNoteDialog=true }, { n -> db.deleteNote(n.id); refresh++ }, { n -> db.saveNote(n.id,n.title,n.body,n.color,!n.pinned,n.folder); refresh++ })
                    3 -> HabitsScreen(habits,entries,showArchived,{ showArchived=!showArchived },{ h -> editing=h; showAdd=true },{ h ->
                        db.archive(h.id,!h.archived)
                        db.habits(true).firstOrNull{it.id==h.id}?.let{ReminderScheduler.scheduleNext(context,it)}
                        if(!h.archived) ReminderScheduler.cancel(context,h.id)
                        ProgressWidgetProvider.refresh(context); refresh++
                    },{ h ->
                        val wasDone=entries.any{it.habitId==h.id&&it.date==today.toString()&&it.done}
                        db.mark(h.id,today,!wasDone)
                        ProgressWidgetProvider.refresh(context); refresh++
                    })
                    4 -> {
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            TextButton(onClick={month=month.minusMonths(1)}) { Text("‹") }
                            Text(month.format(DateTimeFormatter.ofPattern("LLLL yyyy",Locale("ru"))).replaceFirstChar{it.uppercase()},fontWeight=FontWeight.Bold)
                            TextButton(onClick={month=month.plusMonths(1)}) { Text("›") }
                        }
                        TextButton(onClick={month=YearMonth.now(); selectedDate=LocalDate.now()}) { Text("Перейти к сегодня") }
                        val first=month.atDay(1)
                        val offset=first.dayOfWeek.value-1
                        val cells: List<LocalDate?> = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) { listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach { Text(it,color=Muted,modifier=Modifier.weight(1f),style=MaterialTheme.typography.labelSmall) } }
                        cells.chunked(7).forEach { week ->
                            Row(Modifier.fillMaxWidth()) {
                                week.forEach { d ->
                                    Box(Modifier.weight(1f).padding(2.dp).aspectRatio(1f).background(if(d==selectedDate) Blue else Panel,RoundedCornerShape(9.dp)).clickable(enabled=d!=null){selectedDate=d!!},contentAlignment=Alignment.Center) {
                                        if(d!=null) {
                                            val planned=active.filter{d.dayOfWeek.value in it.days}
                                            val done=planned.count{h->entries.any{it.habitId==h.id&&it.date==d.toString()&&it.done}}
                                            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                                Text(d.dayOfMonth.toString(),color=Color.White)
                                                if(planned.isNotEmpty()) Text(if(done==planned.size) "●" else if(done>0) "◐" else "○",color=if(done==planned.size) Green else Muted,style=MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                                repeat(7-week.size){ Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("Выбрано: ${selectedDate.format(DateTimeFormatter.ofPattern("d MMMM yyyy",Locale("ru")))}",fontWeight=FontWeight.SemiBold)
                        val planned=active.filter{selectedDate.dayOfWeek.value in it.days}
                        if(planned.isEmpty()) EmptyText("На эту дату ничего не запланировано.")
                        else planned.forEach { h -> val entry=entries.firstOrNull{it.habitId==h.id&&it.date==selectedDate.toString()}; val ok=entry?.done==true; val skipped=entry?.skipped==true; Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Text(h.name,Modifier.weight(1f));Text(if(ok) "Выполнено" else if(skipped) "Выходной" else if(selectedDate.isAfter(today)) "Ожидает" else "Не отмечено",color=if(ok) Green else Muted)} }
                    }
                    5 -> {
                        CardBlock {
                            Text("Общий опыт",color=Muted)
                            Text("$totalXp XP",style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Bold)
                            Text("Уровень $level · до следующего уровня ${100-totalXp%100} XP",color=Green)
                            LinearProgressIndicator(progress={ (totalXp%100)/100f },modifier=Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(12.dp))
                        CardBlock {
                            Text("Статистика",fontWeight=FontWeight.SemiBold)
                            Text("Выполнено отметок: ${entries.count{it.done}}")
                            Text("Запланированных выходных: ${entries.count{it.skipped}}")
                            Text("Активных привычек: ${active.size}")
                            Text("Запланировано сегодня: ${scheduledToday.size}")
                            Text("Выполнено сегодня: $doneToday")
                            val weekStart=today.minusDays(6)
                            val weekDone=entries.count { it.done && runCatching { LocalDate.parse(it.date) }.getOrNull()?.let { d -> !d.isBefore(weekStart) && !d.isAfter(today) }==true }
                            val monthDone=entries.count { it.done && it.date.startsWith(today.toString().substring(0,7)) }
                            Text("Выполнено за 7 дней: $weekDone")
                            Text("Выполнено за месяц: $monthDone")
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                                Text("Годовой отчёт",fontWeight=FontWeight.SemiBold)
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    TextButton(onClick={reportYear--}) { Text("‹") }
                                    Text(reportYear.toString(),fontWeight=FontWeight.Bold)
                                    TextButton(onClick={if(reportYear<today.year) reportYear++}) { Text("›",color=if(reportYear<today.year) Blue else Muted) }
                                }
                            }
                            Text("Количество выполнений по месяцам",color=Muted,style=MaterialTheme.typography.labelSmall)
                            val maxMonthCount = (1..12).maxOfOrNull { m ->
                                entries.count { it.done && it.date.startsWith("%04d-%02d".format(reportYear, m)) }
                            } ?: 1
                            val yearDone = entries.count { it.done && it.date.startsWith("$reportYear-") }
                            val yearSkipped = entries.count { it.skipped && it.date.startsWith("$reportYear-") }
                            Text("За $reportYear: $yearDone выполнений · $yearSkipped выходных",color=Muted,style=MaterialTheme.typography.labelSmall)
                            (1..12).forEach { monthNumber ->
                                val monthKey = "%04d-%02d".format(reportYear, monthNumber)
                                val monthCount = entries.count { it.done && it.date.startsWith(monthKey) }
                                val monthLabel = java.time.Month.of(monthNumber).getDisplayName(java.time.format.TextStyle.SHORT, Locale("ru")).replace(".", "")
                                Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                        Text(monthLabel,style=MaterialTheme.typography.labelMedium)
                                        Text("$monthCount",color=Muted,style=MaterialTheme.typography.labelSmall)
                                    }
                                    LinearProgressIndicator(
                                        progress={ monthCount.toFloat() / maxMonthCount.coerceAtLeast(1) },
                                        modifier=Modifier.fillMaxWidth(), color=Blue
                                    )
                                }
                            }
                            Text("Эффективность привычек за месяц",fontWeight=FontWeight.SemiBold)
                            active.take(6).forEach { habit ->
                                val monthStart = today.withDayOfMonth(1)
                                val plannedDays = (0L..java.time.temporal.ChronoUnit.DAYS.between(monthStart, today)).map { monthStart.plusDays(it) }.filter { it.dayOfWeek.value in habit.days }
                                val completedDays = plannedDays.count { day -> entries.any { it.habitId == habit.id && it.date == day.toString() && it.done } }
                                val restDays = plannedDays.count { day -> entries.any { it.habitId == habit.id && it.date == day.toString() && it.skipped } }
                                val rate = if (plannedDays.isEmpty()) 0 else (completedDays * 100 / plannedDays.size)
                                Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                        Text(habit.name,style=MaterialTheme.typography.labelMedium)
                                        Text("$rate% · $completedDays/${plannedDays.size}",color=if(rate>=80) Green else Muted,style=MaterialTheme.typography.labelSmall)
                                    }
                                    LinearProgressIndicator(progress={rate/100f},modifier=Modifier.fillMaxWidth(),color=Green)
                                    if(restDays>0) Text("Выходных: $restDays",color=Muted,style=MaterialTheme.typography.labelSmall)
                                }
                            }
                            Text("Моя эволюция",fontWeight=FontWeight.SemiBold)
                            val recentStart = today.minusDays(29)
                            val recentPlanned = active.sumOf { habit -> (0L..29L).count { offset -> recentStart.plusDays(offset).dayOfWeek.value in habit.days } }
                            val activeHabitIds = active.map { it.id }.toSet()
                            val recentDone = entries.count { e -> e.habitId in activeHabitIds && e.done && runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { !it.isBefore(recentStart) && !it.isAfter(today) } == true }
                            val recentRest = entries.count { e -> e.habitId in activeHabitIds && e.skipped && runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { !it.isBefore(recentStart) && !it.isAfter(today) } == true }
                            val regularity = if(recentPlanned==0) 0 else (recentDone*100/recentPlanned).coerceAtMost(100)
                            Text("Регулярность за 30 дней: $regularity% · $recentDone из $recentPlanned",color=Muted,style=MaterialTheme.typography.labelSmall)
                            if(recentRest>0) Text("Запланированных выходных: $recentRest",color=Muted,style=MaterialTheme.typography.labelSmall)
                            val bestDay = entries.filter { it.done && it.date.startsWith("$reportYear-") }.groupBy { it.date }.maxByOrNull { it.value.size }
                            if(bestDay!=null) Text("Личный рекорд за $reportYear: ${bestDay.value.size} выполнений за день · ${bestDay.key}",color=Green,style=MaterialTheme.typography.labelSmall)
                            val weakest = active.map { habit ->
                                val planned = (0L..29L).map { recentStart.plusDays(it) }.filter { it.dayOfWeek.value in habit.days }
                                val done = planned.count { day -> entries.any { it.habitId==habit.id && it.date==day.toString() && it.done } }
                                Triple(habit.name, if(planned.isEmpty()) 100 else done*100/planned.size, planned.size)
                            }.filter { it.third>=3 }.minByOrNull { it.second }
                            Text(
                                when {
                                    active.isEmpty() -> "Рекомендация: добавь первую привычку, чтобы начать отслеживать регулярность."
                                    weakest!=null && weakest.second<60 -> "Рекомендация: упростить привычку «${weakest.first}» и выбрать реалистичную частоту."
                                    regularity>=80 -> "Хорошая регулярность. Сохраняй текущий ритм и не перегружай расписание."
                                    else -> "Рекомендация: выбери одну главную привычку и закрепи для неё стабильное время."
                                },
                                color=Muted,style=MaterialTheme.typography.bodySmall
                            )
                            Text("Лучшая текущая серия: ${active.maxOfOrNull { streak(it, entries, today) } ?: 0} дней")
                            Text("Достижения: ${achievementCount(entries, active)} / 5",color=Green)
                            achievementLabels(entries, active).forEach { Text("✓ $it",color=Muted,style=MaterialTheme.typography.labelSmall) }
                        }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick={exportLauncher.launch("365-levels-backup.json")},modifier=Modifier.fillMaxWidth()) { Text("Сохранить резервную копию") }
                        Button(onClick={importLauncher.launch(arrayOf("application/json","text/plain"))},modifier=Modifier.fillMaxWidth()) { Text("Импортировать JSON") }
                        if(backupMessage.isNotBlank()) Text(backupMessage,color=Muted,style=MaterialTheme.typography.labelSmall)
                        Text("Импорт объединяет данные и не перезаписывает существующие отметки.",color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                    6 -> MoreMenu(onOpen = { page -> tab = page })
                    8 -> WorkspaceScreen(db, refresh) { refresh++ }
                    7 -> JournalScreen(notes.filter { it.folder == "Дневник" }, { entry -> editingJournal=entry; showJournalDialog=true }, { entry -> db.deleteNote(entry.id); refresh++ })
                }
            }
        }
        if(showTaskDialog) TaskDialog(editingTask,{title,details,date,time,repeat,priority,reminder ->
            val id=db.saveTask(editingTask?.id,title,details,date,time,repeat,priority,reminder)
            db.tasks().firstOrNull{it.id==id}?.let{TaskReminderScheduler.schedule(context,it)}
            if(reminder!=null && Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            refresh++; showTaskDialog=false
        },{showTaskDialog=false})
        if(showNoteDialog) NoteDialog(editingNote,{title,body,color,pinned,folder -> db.saveNote(editingNote?.id,title,body,color,pinned,folder); refresh++; showNoteDialog=false },{showNoteDialog=false})
        if(showJournalDialog) JournalDialog(editingJournal,{date,body -> db.saveNote(editingJournal?.id,date,body,3,false,"Дневник"); refresh++; showJournalDialog=false },{showJournalDialog=false})
        if(showAdd) HabitDialog(editing,{name,category,days,reminderTime ->
            val id=db.save(editing?.id,name,category,days,reminderTime)
            db.habits(true).firstOrNull{it.id==id}?.let{ReminderScheduler.scheduleNext(context,it)}
            if(reminderTime!=null && Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            ProgressWidgetProvider.refresh(context); refresh++;showAdd=false
        },{showAdd=false})
    }
}


@Composable private fun HabitsScreen(
    habits:List<Habit>, entries:List<Entry>, showArchived:Boolean,
    onToggleView:()->Unit, onEdit:(Habit)->Unit, onArchive:(Habit)->Unit, onToggle:(Habit)->Unit
) {
    val today=LocalDate.now()
    val active=habits.filter{!it.archived}
    val doneToday=active.count{h->entries.any{it.habitId==h.id&&it.date==today.toString()&&it.done}}
    val plannedToday=active.count{today.dayOfWeek.value in it.days}
    val percent=if(plannedToday==0) 0 else doneToday*100/plannedToday
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Column {
                Text(if(showArchived) "Архив" else "Привычки",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale("ru"))).replaceFirstChar{it.uppercase()},color=Muted,style=MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick=onToggleView){Text(if(showArchived) "Активные" else "Архив")}
        }
        if(!showArchived) {
            Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF191919)),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("ТВОЙ ПРОГРЕСС СЕГОДНЯ",color=Muted,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                            Text(doneToday.toString()+" из "+plannedToday+" привычек",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        }
                        Text(percent.toString()+"%",color=Green,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                    }
                    LinearProgressIndicator(progress={if(plannedToday==0) 0f else doneToday.toFloat()/plannedToday},modifier=Modifier.fillMaxWidth().height(8.dp),color=Color(0xFF9B8CFF),trackColor=Color(0xFF353535))
                    Text(if(plannedToday==0) "Добавь привычки и выбери дни выполнения" else if(doneToday==plannedToday) "План на сегодня выполнен." else "Каждая отметка приближает тебя к серии 🔥",color=Muted,style=MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=3.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Text(if(showArchived) "ПРОШЛЫЕ ПРИВЫЧКИ" else "ТВОИ ПРИВЫЧКИ",color=Muted,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold)
            Text(habits.size.toString(),color=Muted,style=MaterialTheme.typography.labelSmall)
        }
        if(habits.isEmpty()) {
            Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF171B2A)),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("✦",color=Color(0xFF9B8CFF),style=MaterialTheme.typography.displaySmall)
                    Text(if(showArchived) "Архив пока пуст" else "Начни с одной привычки",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                    Text(if(showArchived) "Сюда попадут привычки из архива." else "Создай привычку. Здесь появится её календарь и история выполнения.",color=Muted,style=MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(top=8.dp,bottom=96.dp)) {
                items(habits,key={it.id}){h->
                    val checked=entries.any{it.habitId==h.id&&it.date==today.toString()&&it.done}
                    HabitProgressCard(h,entries,today,checked,{onEdit(h)},{onArchive(h)},{onToggle(h)})
                }
            }
        }
    }
}

@Composable private fun HabitProgressCard(h:Habit,entries:List<Entry>,today:LocalDate,doneToday:Boolean,onEdit:()->Unit,onArchive:()->Unit,onToggle:()->Unit) {
    val accent = when (h.category.lowercase(Locale.ROOT)) {
        "спорт" -> Color(0xFF168BFF)
        "учёба" -> Color(0xFF9B70FF)
        "работа" -> Color(0xFFFF9A3D)
        "финансы" -> Color(0xFF00BFA6)
        "здоровье" -> Color(0xFF00D45A)
        else -> Color(0xFFFF4FA3)
    }
    val currentStreak=streak(h,entries,today)
    val best=bestHabitStreak(h,entries)
    val monday=today.minusDays((today.dayOfWeek.value-1).toLong()).minusWeeks(25)
    val period=(0 until 182).map{monday.plusWeeks((it/7).toLong()).plusDays((it%7).toLong())}
    val planned=period.filter{it.dayOfWeek.value in h.days&&!it.isAfter(today)}
    val completed=planned.count{d->entries.any{it.habitId==h.id&&it.date==d.toString()&&it.done}}
    val percent=if(planned.isEmpty()) 0 else completed*100/planned.size
    val emoji=when(h.category.lowercase(Locale.ROOT)) {"здоровье"->"💗";"спорт"->"💪";"учёба"->"📚";"работа"->"💼";"финансы"->"💰";else->"✦"}
    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF191919)),shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).background(accent.copy(alpha=0.16f),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){Text(emoji,style=MaterialTheme.typography.titleLarge)}
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                    Text(h.name,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                    Text(h.category+" · "+h.days.sorted().joinToString(" · "){dayLabel(it)},color=Muted,style=MaterialTheme.typography.labelSmall,maxLines=1)
                }
                FilledTonalButton(onClick=onToggle,colors=ButtonDefaults.filledTonalButtonColors(containerColor=if(doneToday) Color(0xFF174C42) else Color(0xFF30294A),contentColor=if(doneToday) Color(0xFF73E0BD) else Color(0xFF8CFFB0)),contentPadding=PaddingValues(horizontal=12.dp,vertical=8.dp)) {
                    Text(if(doneToday) "✓" else "+",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).background(Color(0xFF252525),RoundedCornerShape(13.dp)).padding(9.dp)) {
                    Text(if(currentStreak>=3) "🔥 "+currentStreak else currentStreak.toString(),color=if(currentStreak>=3) Color(0xFFFFB36B) else accent,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                    Text("СЕРИЯ",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                Column(Modifier.weight(1f).background(Color(0xFF222033),RoundedCornerShape(13.dp)).padding(9.dp)) {
                    Text(best.toString(),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                    Text("РЕКОРД",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                Column(Modifier.weight(1f).background(Color(0xFF222033),RoundedCornerShape(13.dp)).padding(9.dp)) {
                    Text(percent.toString()+"%",color=accent,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
                    Text("УСПЕХ",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
            }
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("ИСТОРИЯ · 6 МЕСЯЦЕВ",color=Muted,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    Text(completed.toString()+" выполнено",color=Muted,style=MaterialTheme.typography.labelSmall)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                    (0 until 26).forEach { week ->
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(2.dp)) {
                            (0 until 7).forEach { weekday ->
                                val d=period[week*7+weekday]
                                val entry=entries.firstOrNull{it.habitId==h.id&&it.date==d.toString()}
                                val color=when {
                                    d.dayOfWeek.value !in h.days || d.isAfter(today) -> Color(0xFF292A38)
                                    entry?.done==true -> accent
                                    entry?.skipped==true -> Color(0xFF64748B)
                                    d==today -> accent.copy(alpha=0.55f)
                                    else -> Color(0xFF4A3030)
                                }
                                Box(Modifier.fillMaxWidth().aspectRatio(1f).background(color,RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End,verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick=onEdit,contentPadding=PaddingValues(horizontal=7.dp)){Text("Изменить")}
                TextButton(onClick=onArchive,contentPadding=PaddingValues(horizontal=7.dp)){Text("В архив")}
            }
        }
    }
}

private fun bestHabitStreak(habit:Habit,entries:List<Entry>):Int {
    val doneDates=entries.filter{it.habitId==habit.id&&it.done}.mapNotNull{runCatching{LocalDate.parse(it.date)}.getOrNull()}.toSet()
    val start=doneDates.minOrNull()?:return 0
    val end=doneDates.maxOrNull()?:return 0
    var best=0;var run=0;var d=start
    while(!d.isAfter(end)){if(d.dayOfWeek.value in habit.days){if(d in doneDates){run++;best=maxOf(best,run)}else run=0};d=d.plusDays(1)}
    return best
}

@Composable private fun CardBlock(content:@Composable ColumnScope.()->Unit) {
    Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp),content=content) }
}
@Composable private fun EmptyText(s:String) { Text(s,color=Muted,modifier=Modifier.padding(vertical=18.dp)) }
@Composable private fun HabitRow(h:Habit,checked:Boolean,skipped:Boolean,onToggle:()->Unit,onSkip:()->Unit,onEdit:()->Unit) {
    Card(colors=CardDefaults.cardColors(containerColor=Panel),shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            Checkbox(checked=checked,onCheckedChange={onToggle()},colors=CheckboxDefaults.colors(checkedColor=Green))
            Column(Modifier.weight(1f)) {
                Text(h.name,fontWeight=FontWeight.SemiBold)
                Text(if(skipped) "Сегодня выходной" else h.category,color=if(skipped) Green else Muted,style=MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick=onSkip) { Text(if(skipped) "Вернуть" else "Выходной") }
            IconButton(onClick=onEdit){Icon(Icons.Default.Edit,"Изменить",tint=Muted)}
        }
    }
}
@Composable private fun HabitDialog(initial:Habit?,save:(String,String,Set<Int>,String?)->Unit,close:()->Unit) {
    var name by remember(initial?.id){mutableStateOf(initial?.name.orEmpty())}
    var category by remember(initial?.id){mutableStateOf(initial?.category ?: "Личное")}
    var reminderTime by remember(initial?.id){mutableStateOf(initial?.reminderTime ?: "")}
    val selected=remember(initial?.id){mutableStateListOf<Int>().apply{addAll(initial?.days ?: setOf(1,2,3,4,5,6,7))}}
    val categories=listOf("Личное","Здоровье","Спорт","Учёба","Работа","Финансы")
    val validTime=reminderTime.isBlank()||reminderTime.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))
    Dialog(onDismissRequest=close) {
        Surface(modifier=Modifier.fillMaxWidth().heightIn(max=760.dp),shape=RoundedCornerShape(28.dp),color=Color(0xFF151827),tonalElevation=8.dp) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(if(initial==null) "Новая привычка" else "Настроить привычку",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=Color.White)
                        Text("Маленькие действия. Большой результат.",style=MaterialTheme.typography.bodySmall,color=Muted)
                    }
                    IconButton(onClick=close){Text("✕",color=Muted,style=MaterialTheme.typography.titleLarge)}
                }
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("НАЗВАНИЕ",color=Green,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    OutlinedTextField(value=name,onValueChange={name=it},placeholder={Text("Например, читать 20 минут")},singleLine=true,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp))
                }
                Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("КАТЕГОРИЯ",color=Color(0xFFAA9BFF),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
                        categories.chunked(3).forEach { group ->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                                group.forEach { item ->
                                    val chosen=category==item
                                    Surface(onClick={category=item},modifier=Modifier.weight(1f),shape=RoundedCornerShape(12.dp),color=if(chosen) Color(0xFF174B2C) else Color(0xFF252525),border=if(chosen) androidx.compose.foundation.BorderStroke(1.dp,Color(0xFFAA9BFF)) else null) {
                                        Box(Modifier.padding(vertical=11.dp),contentAlignment=Alignment.Center){Text(item,color=if(chosen) Color.White else Muted,style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold)}
                                    }
                                }
                                repeat(3-group.size){Spacer(Modifier.weight(1f))}
                            }
                        }
                    }
                }
                Column(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                    Text("РАСПИСАНИЕ",color=Color(0xFFAA9BFF),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    Text("Выбери дни, в которые будешь выполнять привычку",color=Muted,style=MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                        (1..7).forEach { day ->
                            val chosen=day in selected
                            Surface(onClick={if(chosen) selected.remove(day) else selected.add(day)},modifier=Modifier.weight(1f).height(48.dp),shape=RoundedCornerShape(12.dp),color=if(chosen) Green else Color(0xFF252525),border=if(chosen) androidx.compose.foundation.BorderStroke(1.dp,Color(0xFFB7A8FF)) else null) {
                                Box(contentAlignment=Alignment.Center){Text(dayLabel(day),color=if(chosen) Color.White else Muted,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelMedium)}
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Text(if(selected.size==7) "Каждый день" else selected.sorted().joinToString(" · "){dayLabel(it)},color=Color(0xFFD8D0FF),style=MaterialTheme.typography.labelSmall)
                        Text(selected.size.toString()+"/7 дней",color=Muted,style=MaterialTheme.typography.labelSmall)
                    }
                }
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    Text("НАПОМИНАНИЕ",color=Color(0xFFAA9BFF),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                    OutlinedTextField(value=reminderTime,onValueChange={reminderTime=it},placeholder={Text("19:30")},label={Text("Время · ЧЧ:ММ")},singleLine=true,isError=!validTime,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(15.dp),supportingText={Text(if(validTime) "Необязательно — можно оставить пустым" else "Введи время в формате 19:30")})
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick=close,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("Отмена")}
                    Button(onClick={save(name.trim(),category,selected.toSet(),reminderTime.takeIf{it.isNotBlank()})},enabled=name.isNotBlank()&&selected.isNotEmpty()&&validTime,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Green)) {Text("Сохранить",fontWeight=FontWeight.Bold)}
                }
            }
        }
    }
}
private fun dayLabel(d:Int)=listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").getOrElse(d-1){"?"}

internal fun streak(habit: Habit, entries: List<Entry>, today: LocalDate): Int {
    if (habit.days.isEmpty()) return 0
    val completedToday = entries.any { it.habitId == habit.id && it.date == today.toString() && it.done }
    var date = if (today.dayOfWeek.value in habit.days && completedToday) today else today.minusDays(1)
    var guard = 0
    while (date.dayOfWeek.value !in habit.days && guard < 7) { date = date.minusDays(1); guard++ }
    var count = 0
    while (guard < 1500 && date.dayOfWeek.value in habit.days) {
        val entry = entries.firstOrNull { it.habitId == habit.id && it.date == date.toString() }
        if (entry?.skipped == true) {
            date = date.minusDays(1)
            while (date.dayOfWeek.value !in habit.days && guard < 1500) { date = date.minusDays(1); guard++ }
            guard++
            continue
        }
        if (entry?.done != true) break
        count++
        date = date.minusDays(1)
        while (date.dayOfWeek.value !in habit.days && guard < 1500) { date = date.minusDays(1); guard++ }
        guard++
    }
    return count
}

private fun achievementLabels(entries: List<Entry>, habits: List<Habit>): List<String> {
    val completed=entries.count { it.done }
    return buildList {
        if(completed>=1) add("Первый шаг")
        if(completed>=10) add("10 выполнений")
        if(completed>=50) add("50 выполнений")
        if(completed>=100) add("100 выполнений")
        if(habits.isNotEmpty() && habits.all { h -> entries.any { it.habitId==h.id && it.done } }) add("Каждая привычка начата")
    }
}
private fun achievementCount(entries: List<Entry>, habits: List<Habit>) = achievementLabels(entries,habits).size

@Composable
private fun MoreMenu(onOpen: (Int) -> Unit) {
    val items = listOf(
        Triple("Сегодня", "Сводка дня и быстрые отметки", Icons.Default.Check),
        Triple("Задачи", "Список дел, сроки и напоминания", Icons.Default.Edit),
        Triple("Заметки", "Идеи, списки и папки", Icons.Default.Archive),
        Triple("Календарь", "История выполнения по датам", Icons.Default.CalendarMonth),
        Triple("Проекты и финансы", "Проекты, расходы, бюджеты и накопления", Icons.Default.AccountBalanceWallet),
        Triple("Дневник", "Записи и личная история", Icons.Default.Edit)
    )
    val pages = listOf(0, 1, 2, 4, 8, 7)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items.size) { index ->
            val item = items[index]
            Card(
                onClick = { onOpen(pages[index]) },
                colors = CardDefaults.cardColors(containerColor = Color(0xFF191919)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(44.dp).background(Color(0xFF252525), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(item.third, null, tint = Green)
                    }
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(item.first, fontWeight = FontWeight.SemiBold)
                        Text(item.second, color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("›", color = Muted, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}
