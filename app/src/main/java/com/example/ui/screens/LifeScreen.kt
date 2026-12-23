package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.AgeMode
import com.example.data.InteractiveStory
import com.example.data.TaskCategory
import com.example.data.UiState
import com.example.data.UserHabit
import com.example.data.UserProfile
import com.example.data.UserTask
import com.example.data.localizedLabel
import com.example.data.omniStrings
import com.example.ui.components.MathSprintGame
import com.example.ui.components.MemoryMatchGame
import kotlinx.coroutines.delay

@Composable
fun LifeScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    profile: UserProfile,
    tasks: List<UserTask>,
    habits: List<UserHabit>,
    splittingGoal: Boolean,
    storyState: UiState<InteractiveStory>,
    riddleState: UiState<Triple<String, String, String>>,
    onAddTask: (String, TaskCategory) -> Unit,
    onToggleTask: (UserTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onSplitGoal: (String, TaskCategory) -> Unit,
    onAddHabit: (String, String, Long) -> Unit,
    onIncrementHabit: (UserHabit) -> Unit,
    onDeleteHabit: (String) -> Unit,
    onGenerateStory: (String) -> Unit,
    onSaveStoryOffline: (InteractiveStory) -> Unit,
    onGenerateRiddle: () -> Unit,
    onAwardXp: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val tabs = listOf(strings.subTabTasks, strings.subTabHabits, strings.subTabPlay)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedSubTab.coerceIn(0, 2),
            modifier = Modifier.widthIn(max = 760.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(title, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("life_tab_$idx")
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
        ) {
            when (selectedSubTab) {
                0 -> TasksAndTimerTab(
                    profile = profile,
                    tasks = tasks,
                    splittingGoal = splittingGoal,
                    onAddTask = onAddTask,
                    onToggleTask = onToggleTask,
                    onDeleteTask = onDeleteTask,
                    onSplitGoal = onSplitGoal,
                    onFocusComplete = { onAwardXp(30L) }
                )
                1 -> HabitsTab(
                    profile = profile,
                    habits = habits,
                    onAddHabit = onAddHabit,
                    onIncrementHabit = onIncrementHabit,
                    onDeleteHabit = onDeleteHabit
                )
                else -> PlayAndMindTab(
                    profile = profile,
                    storyState = storyState,
                    riddleState = riddleState,
                    onGenerateStory = onGenerateStory,
                    onSaveStoryOffline = onSaveStoryOffline,
                    onGenerateRiddle = onGenerateRiddle,
                    onAwardXp = onAwardXp,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun TasksAndTimerTab(
    profile: UserProfile,
    tasks: List<UserTask>,
    splittingGoal: Boolean,
    onAddTask: (String, TaskCategory) -> Unit,
    onToggleTask: (UserTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onSplitGoal: (String, TaskCategory) -> Unit,
    onFocusComplete: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    var input by remember { mutableStateOf("") }
    val defaultCategory = when (profile.resolvedAgeMode()) {
        AgeMode.KIDS -> TaskCategory.KIDS
        AgeMode.STUDENT -> TaskCategory.STUDY
        AgeMode.ADULT -> TaskCategory.LIFE
    }

    var durationMin by remember { mutableIntStateOf(25) }
    var totalSeconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && totalSeconds > 0) {
            delay(1000L)
            totalSeconds--
            if (totalSeconds == 0) {
                running = false
                onFocusComplete()
            }
        }
    }

    val mins = totalSeconds / 60
    val secs = totalSeconds % 60
    val timeLabel = "%02d:%02d".format(mins, secs)
    val progress = 1f - (totalSeconds.toFloat() / (durationMin * 60).coerceAtLeast(1))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(strings.focusTimerTitle, style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { running = !running },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.testTag("focus_timer_toggle")
                            ) {
                                Icon(
                                    if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (running) strings.pause else strings.start,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (running) strings.pause else strings.start)
                            }
                            IconButton(
                                onClick = {
                                    running = false
                                    totalSeconds = durationMin * 60
                                }
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.reset)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 25, 45).forEach { m ->
                            FilterChip(
                                selected = durationMin == m,
                                onClick = {
                                    running = false
                                    durationMin = m
                                    totalSeconds = m * 60
                                },
                                label = { Text("$m ${strings.minUnit}") }
                            )
                        }
                    }
                }
            }
        }

        // Add Task & AI Split Goal
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text(strings.addTaskHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                onAddTask(input, defaultCategory)
                                input = ""
                            },
                            enabled = input.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("add_task_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.add)
                        }
                        OutlinedButton(
                            onClick = {
                                val g = input
                                input = ""
                                onSplitGoal(g, defaultCategory)
                            },
                            enabled = input.isNotBlank() && !splittingGoal,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_split_goal_btn")
                        ) {
                            if (splittingGoal) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.aiBreakGoal)
                            }
                        }
                    }
                }
            }
        }

        if (tasks.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.emptyTasks,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleTask(task) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onToggleTask(task) }) {
                            Icon(
                                imageVector = if (task.completed) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                contentDescription = task.title,
                                tint = if (task.completed) Color(0xFF1B8A5A) else MaterialTheme.colorScheme.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${task.resolvedCategory().localizedLabel(isArabic)} · +${task.xpReward} ${strings.xpLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        IconButton(onClick = { onDeleteTask(task.id) }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = if (isArabic) "حذف" else "Delete",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitsTab(
    profile: UserProfile,
    habits: List<UserHabit>,
    onAddHabit: (String, String, Long) -> Unit,
    onIncrementHabit: (UserHabit) -> Unit,
    onDeleteHabit: (String) -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    var habitInput by remember { mutableStateOf("") }

    val quickSuggestions = if (isArabic) {
        listOf(
            Triple("تقليل وقت الشاشة", "check", 1L),
            Triple("مراجعة 10 كلمات", "book", 1L),
            Triple("تمارين تنفس 5 د", "walk", 1L)
        )
    } else {
        listOf(
            Triple("Less screen time", "check", 1L),
            Triple("Learn 10 new words", "book", 1L),
            Triple("5-min breathing", "walk", 1L)
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.habitsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = habitInput,
                    onValueChange = { habitInput = it },
                    placeholder = { Text(strings.addHabitHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddHabit(habitInput, "check", 1L)
                        habitInput = ""
                    },
                    enabled = habitInput.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.add)
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                quickSuggestions.forEach { (title, icon, target) ->
                    AssistChip(
                        onClick = { onAddHabit(title, icon, target) },
                        label = { Text("+ $title") }
                    )
                }
            }
        }

        items(habits, key = { it.id }) { habit ->
            val icon = when (habit.iconKey) {
                "water" -> Icons.Filled.WaterDrop
                "book" -> Icons.Filled.MenuBook
                "walk" -> Icons.Filled.DirectionsWalk
                else -> Icons.Filled.CheckCircle
            }
            val done = habit.currentCount >= habit.targetCount
            val progress = (habit.currentCount.toFloat() / habit.targetCount.coerceAtLeast(1L)).coerceIn(0f, 1f)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${habit.currentCount} / ${habit.targetCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color(0xFFE05A47), modifier = Modifier.size(13.dp))
                                Text("${habit.streakCount}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Button(
                            onClick = { onIncrementHabit(habit) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("habit_inc_${habit.id}")
                        ) {
                            Text(
                                text = when {
                                    done -> if (isArabic) "إعادة" else "Reset"
                                    habit.targetCount > 1L -> "+1"
                                    else -> if (isArabic) "تم" else "Done"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(onClick = { onDeleteHabit(habit.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun PlayAndMindTab(
    profile: UserProfile,
    storyState: UiState<InteractiveStory>,
    riddleState: UiState<Triple<String, String, String>>,
    onGenerateStory: (String) -> Unit,
    onSaveStoryOffline: (InteractiveStory) -> Unit,
    onGenerateRiddle: () -> Unit,
    onAwardXp: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val isKids = profile.resolvedAgeMode() == AgeMode.KIDS
    var storyTopic by remember { mutableStateOf("") }
    var showRiddleAnswer by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (isKids) {
            item {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.parentalTitle} (${profile.parentalLimitMinutes} ${strings.minUnit})")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.storyGenTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = storyTopic,
                        onValueChange = { storyTopic = it },
                        placeholder = { Text(strings.storyTopicHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onGenerateStory(storyTopic) },
                        enabled = storyState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (storyState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.generateStoryBtn)
                        }
                    }

                    if (storyState is UiState.Success) {
                        val story = storyState.data
                        Spacer(Modifier.height(12.dp))
                        Text(story.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        story.paragraphs.forEach { p ->
                            Text(p, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp))
                        }
                        Spacer(Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (isArabic) "العبرة: " else "Moral: ") + story.moral,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onSaveStoryOffline(story) }) {
                            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.saveOfflineBtn)
                        }
                    } else if (storyState is UiState.Error) {
                        Spacer(Modifier.height(8.dp))
                        Text(storyState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { MemoryMatchGame(isArabic = isArabic, onWin = onAwardXp) }
        item { MathSprintGame(isArabic = isArabic, isKids = isKids, onScoreStreak = onAwardXp) }

        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.riddleTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                showRiddleAnswer = false
                                onGenerateRiddle()
                            },
                            enabled = riddleState !is UiState.Loading
                        ) {
                            Text(strings.getRiddleBtn)
                        }
                    }
                    when (riddleState) {
                        is UiState.Loading -> Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp))
                        }
                        is UiState.Error -> Text(riddleState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        is UiState.Success -> {
                            val (riddle, hint, answer) = riddleState.data
                            Spacer(Modifier.height(10.dp))
                            Text(riddle, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = (if (isArabic) "تلميح: " else "Hint: ") + hint,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { showRiddleAnswer = !showRiddleAnswer }) {
                                Text(strings.showAnswer)
                            }
                            if (showRiddleAnswer) {
                                Spacer(Modifier.height(6.dp))
                                Text(answer, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
