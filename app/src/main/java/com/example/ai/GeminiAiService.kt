package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AgeMode
import com.example.data.ChatMessage
import com.example.data.InteractiveStory
import com.example.data.MicroLessonContent
import com.example.data.QuizQuestion
import com.example.data.StructuredSummary
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "GeminiAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiService {

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Concise title of the lesson or page"),
            "subject" to Schema.string(description = "Subject area like Math, Science, History, Language"),
            "bullets" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 concise key bullet summary points"
            ),
            "mindMapLines" to Schema.array(
                items = Schema.string(),
                description = "Indented hierarchical mind map lines representing main concept and branches"
            ),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(),
                        "type" to Schema.enumeration(listOf("MCQ", "TF")),
                        "options" to Schema.array(items = Schema.string()),
                        "correctIndex" to Schema.integer(),
                        "explanation" to Schema.string()
                    )
                ),
                description = "4 to 5 interactive quiz questions mixing MCQ (4 options) and TF (2 options)"
            )
        )
    )

    private val storySchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "moral" to Schema.string(),
            "paragraphs" to Schema.array(items = Schema.string()),
            "choicePrompt" to Schema.string(),
            "choices" to Schema.array(items = Schema.string())
        )
    )

    private val microLessonSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "track" to Schema.string(),
            "explanation" to Schema.string(),
            "keyTakeaways" to Schema.array(items = Schema.string()),
            "quickChallenge" to Schema.string(),
            "challengeAnswer" to Schema.string()
        )
    )

    private val taskSplitSchema = Schema.obj(
        properties = mapOf(
            "steps" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 clear small actionable sub-steps"
            )
        )
    )

    private val riddleSchema = Schema.obj(
        properties = mapOf(
            "riddle" to Schema.string(),
            "hint" to Schema.string(),
            "answer" to Schema.string()
        )
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private fun createJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        systemInstructionText: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content { text(systemInstructionText) }
    )

    private val primarySummaryModel by lazy {
        createJsonModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            summarySchema,
            "You are OmniLife's curriculum summarizer. Convert any textbook photo or lesson text into a crisp bullet summary, a hierarchical mind map, and an interactive quiz (MCQ with 4 options & True/False with 2 options). Always reply in the requested language."
        )
    }

    private val fallbackSummaryModel by lazy {
        createJsonModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            summarySchema,
            "You are OmniLife's curriculum summarizer. Convert any textbook photo or lesson text into a crisp bullet summary, a hierarchical mind map, and an interactive quiz (MCQ with 4 options & True/False with 2 options). Always reply in the requested language."
        )
    }

    private val primaryStoryModel by lazy {
        createJsonModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            storySchema,
            "You are OmniLife's joyful interactive children storyteller. Create warm, safe, imaginative moral stories with short paragraphs and 2-3 fun choices at the end. Always reply in the requested language."
        )
    }

    private val fallbackStoryModel by lazy {
        createJsonModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            storySchema,
            "You are OmniLife's joyful interactive children storyteller. Create warm, safe, imaginative moral stories with short paragraphs and 2-3 fun choices at the end. Always reply in the requested language."
        )
    }

    private val primaryMicroLessonModel by lazy {
        createJsonModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            microLessonSchema,
            "You are OmniLife's micro-lesson teacher. Create vivid 5-minute lessons with clear explanations, 3-4 takeaways, and one interactive challenge with its answer. Always reply in the requested language."
        )
    }

    private val fallbackMicroLessonModel by lazy {
        createJsonModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            microLessonSchema,
            "You are OmniLife's micro-lesson teacher. Create vivid 5-minute lessons with clear explanations, 3-4 takeaways, and one interactive challenge with its answer. Always reply in the requested language."
        )
    }

    private val primaryTaskSplitModel by lazy {
        createJsonModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            taskSplitSchema,
            "Break any big goal into 3 to 5 clear, small, motivating actionable steps. Reply in the requested language."
        )
    }

    private val fallbackTaskSplitModel by lazy {
        createJsonModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            taskSplitSchema,
            "Break any big goal into 3 to 5 clear, small, motivating actionable steps. Reply in the requested language."
        )
    }

    private val primaryRiddleModel by lazy {
        createJsonModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            riddleSchema,
            "Create one clever, family-friendly brain-training riddle with a subtle hint and concise answer. Reply in the requested language."
        )
    }

    private val fallbackRiddleModel by lazy {
        createJsonModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            riddleSchema,
            "Create one clever, family-friendly brain-training riddle with a subtle hint and concise answer. Reply in the requested language."
        )
    }

    private fun tutorInstruction(ageMode: AgeMode, languageCode: String): String {
        val langName = if (languageCode == "ar") "Arabic (العربية الفصحى المبسطة والودودة)" else "clear friendly English"
        return when (ageMode) {
            AgeMode.KIDS -> "You are Noor, OmniLife's warm playful kids tutor. Respond in $langName. Use short sentences, cheerful curiosity, simple analogies, and keep content 100% safe for children ages 5-12."
            AgeMode.STUDENT -> "You are Noor, OmniLife's expert personal AI tutor for students. Respond in $langName. Explain math, science, languages, and coding step-by-step clearly with examples and a quick check-yourself question at the end."
            AgeMode.ADULT -> "You are Noor, OmniLife's calm practical life & learning companion for adults and seniors. Respond in $langName. Be clear, concise, respectful, well-structured, and easy to read."
        }
    }

    suspend fun streamTutorReply(
        historyMessages: List<ChatMessage>,
        userMessage: String,
        ageMode: AgeMode,
        languageCode: String,
        onDelta: (String) -> Unit
    ): String {
        val sys = tutorInstruction(ageMode, languageCode)
        val primary = createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys)
        val fallback = createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys)

        val history: List<Content> = historyMessages.takeLast(12).map { msg ->
            content(if (msg.isUser) "user" else "model") { text(msg.text) }
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun summarizeAndQuiz(
        topicOrText: String,
        pageBitmap: Bitmap?,
        ageMode: AgeMode,
        languageCode: String
    ): StructuredSummary {
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val promptContent = content {
            if (pageBitmap != null) {
                image(pageBitmap)
            }
            val instruction = buildString {
                append("Audience level: ${ageMode.name}. Respond strictly in $langLabel. ")
                append("Analyze the provided ")
                append(if (pageBitmap != null) "book page image " else "lesson text ")
                if (topicOrText.isNotBlank()) {
                    append("with this context/text: \"$topicOrText\". ")
                }
                append("Produce a concise title, subject, 5-6 key bullet takeaways, 6-10 indented mind-map lines (root first, branches prefixed with '  - '), and 4 interactive quiz questions (3 MCQ with 4 options, 1 TF with 2 options).")
            }
            text(instruction)
        }

        val jsonStr = runWithFallback(primarySummaryModel, fallbackSummaryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonStr.isBlank()) throw IllegalStateException("Empty summary response")
        val json = JSONObject(jsonStr)
        val title = json.optString("title", if (languageCode == "ar") "ملخص ذكي" else "Smart Summary")
        val subject = json.optString("subject", if (languageCode == "ar") "عام" else "General")
        val bullets = json.optJSONArray("bullets")?.toStringList().orEmpty()
        val mindMap = json.optJSONArray("mindMapLines")?.toStringList().orEmpty()
        val questionsArray = json.optJSONArray("questions") ?: JSONArray()
        val questions = parseQuizQuestions(questionsArray)

        return StructuredSummary(
            title = title,
            subject = subject,
            bullets = bullets,
            mindMapLines = mindMap,
            questions = questions,
            rawQuizJson = questionsArray.toString()
        )
    }

    suspend fun generateStory(
        topic: String,
        languageCode: String
    ): InteractiveStory {
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val prompt = "Write a warm, safe, imaginative children's moral story in $langLabel about: \"${topic.ifBlank { "a curious little lantern exploring the sky" }}\". Include 3 short vivid paragraphs, a clear moral lesson, and 3 interactive choices for what the hero should do next."
        val jsonStr = runWithFallback(primaryStoryModel, fallbackStoryModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        return InteractiveStory(
            title = json.optString("title"),
            moral = json.optString("moral"),
            paragraphs = json.optJSONArray("paragraphs")?.toStringList().orEmpty(),
            choicePrompt = json.optString("choicePrompt"),
            choices = json.optJSONArray("choices")?.toStringList().orEmpty()
        )
    }

    suspend fun generateMicroLesson(
        prompt: String,
        languageCode: String
    ): MicroLessonContent {
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val fullPrompt = "Respond strictly in $langLabel. $prompt"
        val jsonStr = runWithFallback(primaryMicroLessonModel, fallbackMicroLessonModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        return MicroLessonContent(
            title = json.optString("title"),
            track = json.optString("track"),
            explanation = json.optString("explanation"),
            keyTakeaways = json.optJSONArray("keyTakeaways")?.toStringList().orEmpty(),
            quickChallenge = json.optString("quickChallenge"),
            challengeAnswer = json.optString("challengeAnswer")
        )
    }

    suspend fun splitGoalIntoSteps(
        goal: String,
        languageCode: String
    ): List<String> {
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val prompt = "Respond strictly in $langLabel. Break this goal into 4 clear, short, actionable steps (each under 80 characters): \"$goal\""
        val jsonStr = runWithFallback(primaryTaskSplitModel, fallbackTaskSplitModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        return json.optJSONArray("steps")?.toStringList().orEmpty()
    }

    suspend fun generateBrainRiddle(
        ageMode: AgeMode,
        languageCode: String
    ): Triple<String, String, String> {
        val langLabel = if (languageCode == "ar") "Arabic" else "English"
        val prompt = "Respond strictly in $langLabel. Create one engaging brain riddle suitable for ${ageMode.name} level with a gentle hint and concise answer."
        val jsonStr = runWithFallback(primaryRiddleModel, fallbackRiddleModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonStr)
        return Triple(
            json.optString("riddle"),
            json.optString("hint"),
            json.optString("answer")
        )
    }

    companion object {
        fun parseQuizQuestions(array: JSONArray): List<QuizQuestion> = buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val opts = obj.optJSONArray("options")?.toStringList().orEmpty()
                if (opts.size < 2) continue
                add(
                    QuizQuestion(
                        question = obj.optString("question"),
                        type = obj.optString("type", if (opts.size == 2) "TF" else "MCQ"),
                        options = opts,
                        correctIndex = obj.optInt("correctIndex", 0).coerceIn(0, opts.lastIndex),
                        explanation = obj.optString("explanation")
                    )
                )
            }
        }
    }
}

private fun JSONArray.toStringList(): List<String> = buildList {
    for (i in 0 until length()) {
        val value = optString(i)
        if (value.isNotBlank()) add(value)
    }
}
