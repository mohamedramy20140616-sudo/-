package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.random.Random

private data class MemoryCard(
    val uid: Int,
    val pairId: Int,
    val icon: ImageVector,
    val tint: Color,
    val flipped: Boolean = false,
    val matched: Boolean = false
)

private fun buildDeck(): List<MemoryCard> {
    val symbols = listOf(
        Icons.Filled.Star to Color(0xFFF2A900),
        Icons.Filled.Favorite to Color(0xFFE05A47),
        Icons.Filled.RocketLaunch to Color(0xFF2B82C9),
        Icons.Filled.Eco to Color(0xFF2D6A4F),
        Icons.Filled.WbSunny to Color(0xFFD98218),
        Icons.Filled.Bolt to Color(0xFF0F5C5C),
        Icons.Filled.Palette to Color(0xFF9C4D8C),
        Icons.Filled.MusicNote to Color(0xFF1F7A8C)
    )
    var uid = 0
    return symbols.flatMapIndexed { idx, (icon, color) ->
        listOf(
            MemoryCard(uid++, idx, icon, color),
            MemoryCard(uid++, idx, icon, color)
        )
    }.shuffled()
}

@Composable
fun MemoryMatchGame(
    isArabic: Boolean,
    onWin: (Long) -> Unit
) {
    var deck by remember { mutableStateOf(buildDeck()) }
    var firstIndex by remember { mutableStateOf<Int?>(null) }
    var secondIndex by remember { mutableStateOf<Int?>(null) }
    var moves by remember { mutableIntStateOf(0) }
    var won by remember { mutableStateOf(false) }

    LaunchedEffect(firstIndex, secondIndex) {
        val a = firstIndex
        val b = secondIndex
        if (a != null && b != null) {
            delay(600L)
            deck = if (deck[a].pairId == deck[b].pairId) {
                deck.mapIndexed { idx, card ->
                    if (idx == a || idx == b) card.copy(matched = true) else card
                }
            } else {
                deck.mapIndexed { idx, card ->
                    if (idx == a || idx == b) card.copy(flipped = false) else card
                }
            }
            firstIndex = null
            secondIndex = null
            if (deck.all { it.matched } && !won) {
                won = true
                onWin(30L)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (isArabic) "لعبة تنشيط الذاكرة" else "Memory Match",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isArabic) "الحركات: $moves" else "Moves: $moves",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        deck = buildDeck()
                        firstIndex = null
                        secondIndex = null
                        moves = 0
                        won = false
                    },
                    modifier = Modifier.testTag("memory_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = if (isArabic) "إعادة اللعبة" else "Reset game"
                    )
                }
            }

            if (won) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) "أحسنت! أتممت اللعبة في $moves حركة (+30 نقطة)" else "Awesome! Finished in $moves moves (+30 XP)",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            for (row in 0 until 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        val card = deck[idx]
                        val revealed = card.flipped || card.matched
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .testTag("memory_card_$idx")
                                .clickable(enabled = !revealed && secondIndex == null) {
                                    deck = deck.mapIndexed { i, c ->
                                        if (i == idx) c.copy(flipped = true) else c
                                    }
                                    if (firstIndex == null) {
                                        firstIndex = idx
                                    } else {
                                        secondIndex = idx
                                        moves++
                                    }
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = when {
                                card.matched -> card.tint.copy(alpha = 0.22f)
                                revealed -> card.tint.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (revealed) {
                                    Icon(
                                        imageVector = card.icon,
                                        contentDescription = null,
                                        tint = card.tint,
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.QuestionMark,
                                        contentDescription = if (isArabic) "بطاقة مخفية" else "Hidden card",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class MathProblem(
    val text: String,
    val answer: Int,
    val options: List<Int>
)

private fun newMathProblem(isKids: Boolean): MathProblem {
    val max = if (isKids) 12 else 24
    val a = Random.nextInt(2, max)
    val b = Random.nextInt(2, max)
    val op = if (isKids) Random.nextInt(2) else Random.nextInt(3)
    val (sym, ans) = when (op) {
        0 -> "+" to (a + b)
        1 -> if (a >= b) "−" to (a - b) else "+" to (a + b)
        else -> "×" to (Random.nextInt(2, 12).let { x -> return@newMathProblem run {
            val y = Random.nextInt(2, 10)
            val prod = x * y
            val distractors = mutableSetOf(prod)
            while (distractors.size < 4) {
                val cand = prod + Random.nextInt(-10, 11)
                if (cand >= 0) distractors.add(cand)
            }
            MathProblem("$x × $y = ?", prod, distractors.shuffled())
        } })
    }
    val distractors = mutableSetOf(ans)
    while (distractors.size < 4) {
        val cand = ans + Random.nextInt(-6, 7)
        if (cand >= 0) distractors.add(cand)
    }
    return MathProblem("$a $sym $b = ?", ans, distractors.shuffled())
}

@Composable
fun MathSprintGame(
    isArabic: Boolean,
    isKids: Boolean,
    onScoreStreak: (Long) -> Unit
) {
    var problem by remember(isKids) { mutableStateOf(newMathProblem(isKids)) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var feedback by remember { mutableStateOf<Boolean?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "تحدي الحساب السريع" else "Math Rocket Sprint",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (isArabic) "النقاط: $score · سلسلة: $streak" else "Score: $score · x$streak",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = problem.text,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                problem.options.take(2).forEach { opt ->
                    OutlinedButton(
                        onClick = {
                            val correct = opt == problem.answer
                            feedback = correct
                            if (correct) {
                                score++
                                streak++
                                if (streak % 3 == 0) onScoreStreak(15L)
                            } else {
                                streak = 0
                            }
                            problem = newMathProblem(isKids)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(opt.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                problem.options.drop(2).forEach { opt ->
                    OutlinedButton(
                        onClick = {
                            val correct = opt == problem.answer
                            feedback = correct
                            if (correct) {
                                score++
                                streak++
                                if (streak % 3 == 0) onScoreStreak(15L)
                            } else {
                                streak = 0
                            }
                            problem = newMathProblem(isKids)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text(opt.toString(), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            feedback?.let { ok ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (ok) {
                        if (isArabic) "إجابة رائعة! استمر" else "Great answer! Keep going"
                    } else {
                        if (isArabic) "حاول مرة أخرى في المسألة التالية" else "Nice try! Tackle the next one"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (ok) Color(0xFF1B8A5A) else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
