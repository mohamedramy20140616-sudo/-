package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AgeMode
import com.example.data.UserHabit
import com.example.data.UserProfile
import com.example.data.UserTask
import com.example.data.omniStrings

@Composable
fun HomeScreen(
    profile: UserProfile,
    tasks: List<UserTask>,
    habits: List<UserHabit>,
    savedNotesCount: Int,
    isOnline: Boolean,
    onSelectAgeMode: (AgeMode) -> Unit,
    onOpenLearnTab: (Int) -> Unit,
    onOpenLifeTab: (Int) -> Unit,
    onOpenCommunityTab: (Int) -> Unit,
    onToggleTask: (UserTask) -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val mode = profile.resolvedAgeMode()

    val heroRes = when (mode) {
        AgeMode.KIDS -> R.drawable.img_kids_adventure_1798047480891
        AgeMode.STUDENT -> R.drawable.img_student_tutor_1798047480405
        AgeMode.ADULT -> R.drawable.img_adult_wellness_1798047480867
    }
    val heroTitle = when (mode) {
        AgeMode.KIDS -> if (isArabic) "أهلاً يا بطل المغامرة!" else "Ready for a fun quest?"
        AgeMode.STUDENT -> if (isArabic) "رفيقك الذكي للتفوق" else "Your Smart Study Partner"
        AgeMode.ADULT -> if (isArabic) "يوم هادئ ومنظم" else "Calm, Focused, Sharp"
    }
    val heroSub = when (mode) {
        AgeMode.KIDS -> strings.modeKidsDesc
        AgeMode.STUDENT -> strings.modeStudentDesc
        AgeMode.ADULT -> strings.modeAdultDesc
    }

    val xpInLevel = (profile.xp % 200L).toFloat() / 200f
    val pendingTasks = tasks.filter { !it.completed }.take(3)
    val completedHabits = habits.count { it.currentCount >= it.targetCount }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Instant Adaptive Age-Mode Switcher
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AgeMode.entries.forEach { age ->
                        val label = when (age) {
                            AgeMode.KIDS -> strings.modeKids
                            AgeMode.STUDENT -> strings.modeStudent
                            AgeMode.ADULT -> strings.modeAdult
                        }
                        val icon = when (age) {
                            AgeMode.KIDS -> Icons.Filled.ChildCare
                            AgeMode.STUDENT -> Icons.Filled.School
                            AgeMode.ADULT -> Icons.Filled.SelfImprovement
                        }
                        FilterChip(
                            selected = mode == age,
                            onClick = { onSelectAgeMode(age) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_mode_${age.name.lowercase()}")
                        )
                    }
                }
            }

            // Hero Banner Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(26.dp))
                ) {
                    Image(
                        painter = painterResource(id = heroRes),
                        contentDescription = heroTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.08f),
                                        Color.Black.copy(alpha = 0.68f)
                                    )
                                )
                            )
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (isOnline) Color(0xFF1B8A5A).copy(alpha = 0.9f) else Color(0xFFB55D1B).copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (isOnline) strings.onlineLabel else strings.offlineLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = heroTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = heroSub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // Achievement Progress Card (XP + Streak + Offline Library)
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${strings.levelLabel} ${profile.level}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${profile.xp} ${strings.xpLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatPill(
                                    icon = Icons.Filled.LocalFireDepartment,
                                    tint = Color(0xFFE05A47),
                                    text = "${profile.streakDays} ${strings.streakLabel}"
                                )
                                StatPill(
                                    icon = Icons.Filled.WaterDrop,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    text = "$completedHabits/${habits.size}"
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { xpInLevel },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isArabic) {
                                "المكتبة المحفوظة بدون إنترنت: $savedNotesCount عنصر"
                            } else {
                                "Saved offline library: $savedNotesCount items"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Quick Actions Grid (adapts to AgeMode!)
            item {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                val actions = when (mode) {
                    AgeMode.KIDS -> listOf(
                        QuickActionData(
                            if (isArabic) "قصة تفاعلية" else "Story World",
                            Icons.Filled.AutoStories,
                            Color(0xFFE05A47),
                            "qa_story"
                        ) { onOpenLifeTab(2) },
                        QuickActionData(
                            if (isArabic) "ألعاب ذكية" else "Fun Games",
                            Icons.Filled.Extension,
                            Color(0xFF2B82C9),
                            "qa_games"
                        ) { onOpenLifeTab(2) },
                        QuickActionData(
                            if (isArabic) "اسأل نُور" else "Ask Noor",
                            Icons.Filled.AutoAwesome,
                            Color(0xFFF2A900),
                            "qa_tutor"
                        ) { onOpenLearnTab(0) },
                        QuickActionData(
                            if (isArabic) "مهامي" else "My Quests",
                            Icons.Filled.CheckCircle,
                            Color(0xFF1B8A5A),
                            "qa_quests"
                        ) { onOpenLifeTab(0) }
                    )
                    AgeMode.STUDENT -> listOf(
                        QuickActionData(
                            strings.subTabTutor,
                            Icons.Filled.AutoAwesome,
                            Color(0xFF0F5C5C),
                            "qa_tutor"
                        ) { onOpenLearnTab(0) },
                        QuickActionData(
                            strings.subTabScan,
                            Icons.Filled.DocumentScanner,
                            Color(0xFFD98218),
                            "qa_scan"
                        ) { onOpenLearnTab(1) },
                        QuickActionData(
                            strings.focusTimerTitle,
                            Icons.Filled.Timer,
                            Color(0xFF2B82C9),
                            "qa_timer"
                        ) { onOpenLifeTab(0) },
                        QuickActionData(
                            strings.subTabRooms,
                            Icons.Filled.Groups,
                            Color(0xFF1B8A5A),
                            "qa_rooms"
                        ) { onOpenCommunityTab(1) }
                    )
                    AgeMode.ADULT -> listOf(
                        QuickActionData(
                            strings.subTabTasks,
                            Icons.Filled.CheckCircle,
                            Color(0xFF2D6A4F),
                            "qa_tasks"
                        ) { onOpenLifeTab(0) },
                        QuickActionData(
                            strings.subTabHabits,
                            Icons.Filled.WaterDrop,
                            Color(0xFF2B82C9),
                            "qa_habits"
                        ) { onOpenLifeTab(1) },
                        QuickActionData(
                            strings.memoryGame,
                            Icons.Filled.Psychology,
                            Color(0xFFB57C32),
                            "qa_memory"
                        ) { onOpenLifeTab(2) },
                        QuickActionData(
                            strings.subTabLessons,
                            Icons.Filled.School,
                            Color(0xFF0F5C5C),
                            "qa_lessons"
                        ) { onOpenLearnTab(2) }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionCard(actions[0], Modifier.weight(1f))
                        QuickActionCard(actions[1], Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QuickActionCard(actions[2], Modifier.weight(1f))
                        QuickActionCard(actions[3], Modifier.weight(1f))
                    }
                }
            }

            // Today's Focus Preview
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.todayFocus,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.subTabTasks,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { onOpenLifeTab(0) }
                            .padding(8.dp)
                    )
                }
                if (pendingTasks.isEmpty()) {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenLifeTab(0) }
                    ) {
                        Text(
                            text = strings.emptyTasks,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pendingTasks.forEach { task ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleTask(task) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = task.title,
                                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "+${task.xpReward}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

private data class QuickActionData(
    val title: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun QuickActionCard(data: QuickActionData, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .height(88.dp)
            .testTag(data.testTag)
            .clickable(onClick = data.onClick),
        shape = RoundedCornerShape(22.dp),
        color = data.tint.copy(alpha = 0.11f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(data.tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = data.icon,
                    contentDescription = null,
                    tint = data.tint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = data.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatPill(icon: ImageVector, tint: Color, text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = tint.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Bold)
        }
    }
}
