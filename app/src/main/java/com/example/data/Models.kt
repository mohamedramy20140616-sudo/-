package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AgeMode { KIDS, STUDENT, ADULT }
enum class TaskCategory { STUDY, LIFE, KIDS, WELLNESS }
enum class TaskPriority { LOW, MEDIUM, HIGH }
enum class NoteType { SUMMARY, STORY, LESSON }
enum class PostCategory { SUMMARY, ART_IDEA, TIP, STORY }

sealed interface UiState<out T> {
    data object Idle : UiState<Nothing>
    data object Loading : UiState<Nothing>
    data class Streaming(val text: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val docId: String = "",
    val userId: String = "",
    val displayName: String = "OmniLife Learner",
    val ageMode: String = AgeMode.STUDENT.name,
    val languageCode: String = "ar",
    val comfortText: Boolean = false,
    val xp: Long = 0L,
    val level: Long = 1L,
    val streakDays: Long = 1L,
    val dailyGoalMinutes: Long = 30L,
    val parentalLimitMinutes: Long = 60L,
    val safeMode: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedAgeMode(): AgeMode =
        enumValues<AgeMode>().firstOrNull { it.name == ageMode } ?: AgeMode.STUDENT
}

fun AgeMode.localizedLabel(isArabic: Boolean): String = when (this) {
    AgeMode.KIDS -> if (isArabic) "الأطفال" else "Kids"
    AgeMode.STUDENT -> if (isArabic) "الطلاب" else "Student"
    AgeMode.ADULT -> if (isArabic) "الكبار" else "Adult"
}

fun NoteType.localizedLabel(isArabic: Boolean): String = when (this) {
    NoteType.SUMMARY -> if (isArabic) "ملخص" else "Summary"
    NoteType.STORY -> if (isArabic) "قصة" else "Story"
    NoteType.LESSON -> if (isArabic) "درس" else "Lesson"
}

fun PostCategory.localizedLabel(isArabic: Boolean): String = when (this) {
    PostCategory.SUMMARY -> if (isArabic) "ملخص" else "Summary"
    PostCategory.ART_IDEA -> if (isArabic) "إبداع" else "Idea"
    PostCategory.TIP -> if (isArabic) "نصيحة" else "Tip"
    PostCategory.STORY -> if (isArabic) "قصة" else "Story"
}

fun TaskCategory.localizedLabel(isArabic: Boolean): String = when (this) {
    TaskCategory.STUDY -> if (isArabic) "مذاكرة" else "Study"
    TaskCategory.LIFE -> if (isArabic) "حياة" else "Life"
    TaskCategory.KIDS -> if (isArabic) "مغامرة" else "Quest"
    TaskCategory.WELLNESS -> if (isArabic) "صحة" else "Wellness"
}

fun formatRelativeTime(timestamp: Timestamp?, isArabic: Boolean): String {
    if (timestamp == null) return if (isArabic) "الآن" else "Just now"
    val diffSec = ((System.currentTimeMillis() - timestamp.toDate().time) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> if (isArabic) "الآن" else "Just now"
        diffSec < 3600L -> {
            val m = diffSec / 60L
            if (isArabic) "منذ $m د" else "${m}m ago"
        }
        diffSec < 86400L -> {
            val h = diffSec / 3600L
            if (isArabic) "منذ $h س" else "${h}h ago"
        }
        else -> {
            val d = diffSec / 86400L
            if (isArabic) "منذ $d ي" else "${d}d ago"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = TaskCategory.STUDY.name,
    val completed: Boolean = false,
    val priority: String = TaskPriority.MEDIUM.name,
    val dueLabel: String? = null,
    val xpReward: Long = 20L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): TaskCategory =
        enumValues<TaskCategory>().firstOrNull { it.name == category } ?: TaskCategory.STUDY

    fun resolvedPriority(): TaskPriority =
        enumValues<TaskPriority>().firstOrNull { it.name == priority } ?: TaskPriority.MEDIUM
}

@Keep
@IgnoreExtraProperties
data class UserHabit(
    @DocumentId val id: String = "",
    val title: String = "",
    val iconKey: String = "water",
    val targetCount: Long = 1L,
    val currentCount: Long = 0L,
    val streakCount: Long = 0L,
    val lastDoneDate: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedNote(
    @DocumentId val id: String = "",
    val title: String = "",
    val noteType: String = NoteType.SUMMARY.name,
    val subject: String = "General",
    val summaryBullets: List<String> = emptyList(),
    val mindMapLines: List<String> = emptyList(),
    val quizJson: String = "[]",
    val bestScore: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedNoteType(): NoteType =
        enumValues<NoteType>().firstOrNull { it.name == noteType } ?: NoteType.SUMMARY
}

@Keep
@IgnoreExtraProperties
data class CommunityPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = PostCategory.SUMMARY.name,
    val ageMode: String = AgeMode.STUDENT.name,
    val publicVisible: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCategory(): PostCategory =
        enumValues<PostCategory>().firstOrNull { it.name == category } ?: PostCategory.SUMMARY

    fun resolvedAgeMode(): AgeMode =
        enumValues<AgeMode>().firstOrNull { it.name == ageMode } ?: AgeMode.STUDENT
}

@Keep
@IgnoreExtraProperties
data class StudyRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val topic: String = "",
    val roomCode: String = "",
    val focusMinutes: Long = 25L,
    val openRoom: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val status: String = "Focusing",
    val active: Boolean = true,
    @ServerTimestamp val joinedAt: Timestamp? = null
)

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val streaming: Boolean = false
)

data class QuizQuestion(
    val question: String,
    val type: String, // "MCQ" or "TF"
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class StructuredSummary(
    val title: String,
    val subject: String,
    val bullets: List<String>,
    val mindMapLines: List<String>,
    val questions: List<QuizQuestion>,
    val rawQuizJson: String
)

data class InteractiveStory(
    val title: String,
    val moral: String,
    val paragraphs: List<String>,
    val choicePrompt: String,
    val choices: List<String>
)

data class MicroLessonItem(
    val id: String,
    val trackAr: String,
    val trackEn: String,
    val titleAr: String,
    val titleEn: String,
    val durationMin: Int,
    val promptAr: String,
    val promptEn: String
)

data class MicroLessonContent(
    val title: String,
    val track: String,
    val explanation: String,
    val keyTakeaways: List<String>,
    val quickChallenge: String,
    val challengeAnswer: String
)

val BUILT_IN_MICRO_LESSONS = listOf(
    MicroLessonItem(
        id = "lang_en",
        trackAr = "اللغات",
        trackEn = "Languages",
        titleAr = "5 عبارات إنجليزية للحياة اليومية",
        titleEn = "5 Daily Arabic / English Phrases",
        durationMin = 5,
        promptAr = "قدّم درساً قصيراً وممتعاً مدته 5 دقائق يعلم 5 عبارات إنجليزية أساسية للمحادثة اليومية مع النطق المبسط بالعربية وأمثلة وتحدٍ تفاعلي قصير.",
        promptEn = "Create a fun 5-minute micro-lesson teaching 5 essential everyday Arabic phrases with simple phonetic pronunciation, examples, and a quick practice prompt."
    ),
    MicroLessonItem(
        id = "coding_logic",
        trackAr = "البرمجة",
        trackEn = "Coding",
        titleAr = "كيف يفكر الكمبيوتر؟ (الشروط والحلقات)",
        titleEn = "How Computers Think: Loops & Logic",
        durationMin = 5,
        promptAr = "اشرح مفهوم الجمل الشرطية (if/else) والحلقات (loops) في البرمجة بأسلوب مبسط جداً مع مثال من الحياة اليومية وتحدٍ ذهني سريع.",
        promptEn = "Explain if/else conditionals and loops simply using an everyday analogy, followed by a quick mini-challenge."
    ),
    MicroLessonItem(
        id = "art_sketch",
        trackAr = "الرسم والإبداع",
        trackEn = "Art & Craft",
        titleAr = "أساسيات الظل والنور في الرسم",
        titleEn = "Light & Shadow Basics in Sketching",
        durationMin = 5,
        promptAr = "قدّم درساً عملياً سريعاً مدته 5 دقائق لتعلم أساسيات الظل والنور في الرسم بقلم الرصاص بخطوات واضحة وتمرين تطبيقي سهل.",
        promptEn = "Give a crisp 5-minute practical drawing lesson on light and shadow with a pencil, clear steps, and an easy sketch exercise."
    ),
    MicroLessonItem(
        id = "memory_skill",
        trackAr = "تنمية الذاكرة",
        trackEn = "Memory Skills",
        titleAr = "تقنية قصر الذاكرة لحفظ أي معلومة",
        titleEn = "The Memory Palace Technique",
        durationMin = 5,
        promptAr = "اشرح تقنية قصر الذاكرة (Memory Palace) لتنشيط العقل وحفظ القوائم والدروس بسهولة، مع تمرين تطبيقي قصير.",
        promptEn = "Teach the Memory Palace technique for sharpening memory and recalling lists effortlessly, with a short exercise."
    )
)
