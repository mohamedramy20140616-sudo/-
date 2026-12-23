package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgeMode
import com.example.data.BUILT_IN_MICRO_LESSONS
import com.example.data.ChatMessage
import com.example.data.MicroLessonContent
import com.example.data.PostCategory
import com.example.data.SavedNote
import com.example.data.StructuredSummary
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.localizedLabel
import com.example.data.omniStrings

@Composable
fun LearnScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    profile: UserProfile,
    tutorMessages: List<ChatMessage>,
    tutorBusy: Boolean,
    tutorError: String?,
    summaryState: UiState<StructuredSummary>,
    savedNotes: List<SavedNote>,
    microLessonState: UiState<MicroLessonContent>,
    onSendTutor: (String) -> Unit,
    onClearTutor: () -> Unit,
    onGenerateSummary: (String, Bitmap?) -> Unit,
    onSaveSummaryOffline: (StructuredSummary, Int) -> Unit,
    onShareSummary: (String, String, PostCategory) -> Unit,
    onDeleteSavedNote: (String) -> Unit,
    onLoadMicroLesson: (String) -> Unit,
    onClearMicroLesson: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val tabs = listOf(strings.subTabTutor, strings.subTabScan, strings.subTabLessons)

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
                    modifier = Modifier.testTag("learn_tab_$idx")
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
                0 -> TutorTabContent(
                    profile = profile,
                    messages = tutorMessages,
                    busy = tutorBusy,
                    error = tutorError,
                    onSend = onSendTutor,
                    onClear = onClearTutor
                )
                1 -> ScanAndQuizTabContent(
                    profile = profile,
                    summaryState = summaryState,
                    savedNotes = savedNotes,
                    onGenerate = onGenerateSummary,
                    onSaveOffline = onSaveSummaryOffline,
                    onShare = onShareSummary,
                    onDeleteNote = onDeleteSavedNote
                )
                else -> MicroLessonsTabContent(
                    profile = profile,
                    lessonState = microLessonState,
                    onLoadLesson = onLoadMicroLesson,
                    onClearLesson = onClearMicroLesson
                )
            }
        }
    }
}

@Composable
private fun TutorTabContent(
    profile: UserProfile,
    messages: List<ChatMessage>,
    busy: Boolean,
    error: String?,
    onSend: (String) -> Unit,
    onClear: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }

    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    val welcome = when (profile.resolvedAgeMode()) {
        AgeMode.KIDS -> strings.tutorWelcomeKids
        AgeMode.STUDENT -> strings.tutorWelcomeStudent
        AgeMode.ADULT -> strings.tutorWelcomeAdult
    }
    val prompts = if (isArabic) {
        when (profile.resolvedAgeMode()) {
            AgeMode.KIDS -> listOf("لماذا السماء زرقاء؟", "حقيقة مدهشة عن الفضاء", "لغز حسابي ممتع")
            AgeMode.STUDENT -> listOf("اشرح معادلة الدرجة الثانية خطوة بخطوة", "أساسيات البناء الضوئي", "مثال بسيط للحلقات في بايثون")
            AgeMode.ADULT -> listOf("خطة تعلم لغة في 10 د يومياً", "نصائح لتقوية الذاكرة", "اشرح الذكاء الاصطناعي ببساطة")
        }
    } else {
        when (profile.resolvedAgeMode()) {
            AgeMode.KIDS -> listOf("Why is the sky blue?", "Fun space fact!", "Easy math puzzle")
            AgeMode.STUDENT -> listOf("Explain quadratic equations step by step", "How does photosynthesis work?", "Python loops example")
            AgeMode.ADULT -> listOf("10-min daily language plan", "Simple memory tips", "Explain AI simply")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = welcome,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (messages.isNotEmpty()) {
                            IconButton(onClick = onClear) {
                                Icon(Icons.Filled.Refresh, contentDescription = strings.reset)
                            }
                        }
                    }
                }
            }

            if (messages.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (isArabic) "جرّب أحد هذه الأسئلة:" else "Try asking:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(prompts) { p ->
                                AssistChip(
                                    onClick = { onSend(p) },
                                    label = { Text(p) }
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        tonalElevation = if (msg.isUser) 0.dp else 1.dp,
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        if (msg.streaming && msg.text.isBlank()) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "يفكر نُور..." else "Noor is thinking...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        } else {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }

            error?.let { err ->
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(strings.tutorPlaceholder) },
                    maxLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tutor_input")
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val text = input
                        input = ""
                        onSend(text)
                    },
                    enabled = !busy && input.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (!busy && input.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("tutor_send_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.send,
                        tint = if (!busy && input.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanAndQuizTabContent(
    profile: UserProfile,
    summaryState: UiState<StructuredSummary>,
    savedNotes: List<SavedNote>,
    onGenerate: (String, Bitmap?) -> Unit,
    onSaveOffline: (StructuredSummary, Int) -> Unit,
    onShare: (String, String, PostCategory) -> Unit,
    onDeleteNote: (String) -> Unit
) {
    val context = LocalContext.current
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val listState = rememberLazyListState()

    var lessonText by remember { mutableStateOf("") }
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var expandedNoteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(summaryState) {
        if (summaryState is UiState.Success || summaryState is UiState.Loading) {
            listState.animateScrollToItem(1)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val raw = BitmapFactory.decodeStream(stream)
                    if (raw != null) {
                        val maxSide = 1280
                        val scale = minOf(maxSide.toFloat() / raw.width, maxSide.toFloat() / raw.height, 1f)
                        pickedBitmap = if (scale < 1f) {
                            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
                        } else raw
                    }
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pick_book_photo_btn")
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.pickBookPhoto)
                    }

                    pickedBitmap?.let { bmp ->
                        Spacer(Modifier.height(10.dp))
                        Box {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = strings.pickBookPhoto,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clickable { pickedBitmap = null }
                            ) {
                                Text(
                                    text = "×",
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = lessonText,
                        onValueChange = { lessonText = it },
                        placeholder = { Text(strings.scanInputHint) },
                        minLines = 2,
                        maxLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_text_input")
                    )

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { onGenerate(lessonText, pickedBitmap) },
                        enabled = (lessonText.isNotBlank() || pickedBitmap != null) && summaryState !is UiState.Loading,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_summary_btn")
                    ) {
                        if (summaryState is UiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isArabic) "جاري التلخيص..." else "Summarizing...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.generateSummaryBtn, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        when (summaryState) {
            is UiState.Error -> item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = summaryState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is UiState.Success -> item {
                StructuredSummaryCard(
                    summary = summaryState.data,
                    strings = strings,
                    isArabic = isArabic,
                    onSaveOffline = { best -> onSaveOffline(summaryState.data, best) },
                    onShare = {
                        val content = buildString {
                            appendLine(summaryState.data.subject)
                            summaryState.data.bullets.forEach { appendLine("• $it") }
                        }
                        onShare(summaryState.data.title, content, PostCategory.SUMMARY)
                    }
                )
            }
            else -> Unit
        }

        // Offline Saved Library
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.savedLibraryTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (savedNotes.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.noSavedNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(savedNotes, key = { it.id }) { note ->
                val expanded = expandedNoteId == note.id
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expandedNoteId = if (expanded) null else note.id }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${note.subject} · ${note.resolvedNoteType().localizedLabel(isArabic)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (expanded) {
                            Spacer(Modifier.height(8.dp))
                            note.summaryBullets.forEach { b ->
                                Text("• $b", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun StructuredSummaryCard(
    summary: StructuredSummary,
    strings: com.example.data.OmniStrings,
    isArabic: Boolean,
    onSaveOffline: (Int) -> Unit,
    onShare: () -> Unit
) {
    var answers by remember(summary.title) { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    val correctCount = summary.questions.indices.count { i -> answers[i] == summary.questions[i].correctIndex }
    val pct = if (summary.questions.isNotEmpty()) (correctCount * 100 / summary.questions.size) else 0

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(summary.subject, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text(summary.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            Spacer(Modifier.height(12.dp))
            Text(strings.summaryTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            summary.bullets.forEach { b ->
                Text("• $b", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }

            if (summary.mindMapLines.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.mindMapTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        summary.mindMapLines.forEach { line ->
                            Text(line, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (summary.questions.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${strings.quizTitle} ($correctCount/${summary.questions.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                summary.questions.forEachIndexed { qIdx, q ->
                    val chosen = answers[qIdx]
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Text("${qIdx + 1}. ${q.question}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        q.options.forEachIndexed { oIdx, opt ->
                            val isChosen = chosen == oIdx
                            val isCorrect = oIdx == q.correctIndex
                            val bg = when {
                                chosen != null && isCorrect -> Color(0xFF1B8A5A).copy(alpha = 0.16f)
                                isChosen && !isCorrect -> MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = bg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                                    .clickable(enabled = chosen == null) {
                                        answers = answers + (qIdx to oIdx)
                                    }
                            ) {
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                        if (chosen != null && q.explanation.isNotBlank()) {
                            Text(
                                text = (if (isArabic) "التفسير: " else "Why: ") + q.explanation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onSaveOffline(pct) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.saveOfflineBtn, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.shareToCommunityBtn, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MicroLessonsTabContent(
    profile: UserProfile,
    lessonState: UiState<MicroLessonContent>,
    onLoadLesson: (String) -> Unit,
    onClearLesson: () -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    var showAnswer by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Show active / loading lesson RIGHT AT THE TOP so users see instant response!
        when (lessonState) {
            is UiState.Loading -> item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isArabic) "جاري تجهيز درسك السريع..." else "Preparing your 5-minute lesson...",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            is UiState.Error -> item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lessonState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            is UiState.Success -> item {
                val content = lessonState.data
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(content.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(onClick = onClearLesson) {
                                Icon(Icons.Filled.Close, contentDescription = strings.close, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(content.explanation, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        content.keyTakeaways.forEach { t ->
                            Text("• $t", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(content.quickChallenge, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = { showAnswer = !showAnswer }) {
                                    Text(strings.showAnswer)
                                }
                                if (showAnswer) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(content.challengeAnswer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            else -> Unit
        }

        item {
            Text(
                text = strings.microLessonsTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(BUILT_IN_MICRO_LESSONS, key = { it.id }) { item ->
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${if (isArabic) item.trackAr else item.trackEn} · ${item.durationMin} ${strings.minUnit}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isArabic) item.titleAr else item.titleEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Button(
                        onClick = {
                            showAnswer = false
                            onLoadLesson(if (isArabic) item.promptAr else item.promptEn)
                        },
                        enabled = lessonState !is UiState.Loading,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.startLesson)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
