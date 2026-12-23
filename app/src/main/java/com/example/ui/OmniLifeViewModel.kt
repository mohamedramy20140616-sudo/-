package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAiService
import com.example.data.AgeMode
import com.example.data.ChatMessage
import com.example.data.CommunityPost
import com.example.data.InteractiveStory
import com.example.data.MicroLessonContent
import com.example.data.NoteType
import com.example.data.OmniLifeRepository
import com.example.data.PostCategory
import com.example.data.RoomMember
import com.example.data.SavedNote
import com.example.data.StructuredSummary
import com.example.data.StudyRoom
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.UiState
import com.example.data.UserHabit
import com.example.data.UserProfile
import com.example.data.UserTask
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "OmniLifeVM"
private const val STOP_TIMEOUT_MS = 5000L

class OmniLifeViewModel(
    private val repository: OmniLifeRepository,
    private val aiService: GeminiAiService,
    val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val dateKey: String
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun unwrapFirestoreError(
        error: Throwable,
        fallback: String
    ): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        return UiState.Error(root.localizedMessage ?: fallback)
    }

    // --- Real-Time Firestore Streams ---
    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val tasksState: StateFlow<UiState<List<UserTask>>> = repository.observeTasks(currentUserId)
        .map<List<UserTask>, UiState<List<UserTask>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load tasks")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val habitsState: StateFlow<UiState<List<UserHabit>>> = repository.observeHabits(currentUserId)
        .map<List<UserHabit>, UiState<List<UserHabit>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load habits")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val savedNotesState: StateFlow<UiState<List<SavedNote>>> = repository.observeSavedNotes(currentUserId)
        .map<List<SavedNote>, UiState<List<SavedNote>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load saved library")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val communityPostsState: StateFlow<UiState<List<CommunityPost>>> = repository.observeCommunityPosts(currentUserId)
        .map<List<CommunityPost>, UiState<List<CommunityPost>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load community posts")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val studyRoomsState: StateFlow<UiState<List<StudyRoom>>> = repository.observeStudyRooms(currentUserId)
        .map<List<StudyRoom>, UiState<List<StudyRoom>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load study rooms")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // --- Toast / Snackbar Feedback ---
    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() { _feedbackMessage.value = null }

    // --- AI Tutor State ---
    private val _tutorMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val tutorMessages: StateFlow<List<ChatMessage>> = _tutorMessages.asStateFlow()

    private val _tutorBusy = MutableStateFlow(false)
    val tutorBusy: StateFlow<Boolean> = _tutorBusy.asStateFlow()

    private val _tutorError = MutableStateFlow<String?>(null)
    val tutorError: StateFlow<String?> = _tutorError.asStateFlow()

    // --- AI Summarizer & Quiz State ---
    private val _summaryState = MutableStateFlow<UiState<StructuredSummary>>(UiState.Idle)
    val summaryState: StateFlow<UiState<StructuredSummary>> = _summaryState.asStateFlow()

    // --- AI Kids Story State ---
    private val _storyState = MutableStateFlow<UiState<InteractiveStory>>(UiState.Idle)
    val storyState: StateFlow<UiState<InteractiveStory>> = _storyState.asStateFlow()

    // --- AI Micro-Lesson State ---
    private val _microLessonState = MutableStateFlow<UiState<MicroLessonContent>>(UiState.Idle)
    val microLessonState: StateFlow<UiState<MicroLessonContent>> = _microLessonState.asStateFlow()

    // --- AI Task Split Loading ---
    private val _splittingGoal = MutableStateFlow(false)
    val splittingGoal: StateFlow<Boolean> = _splittingGoal.asStateFlow()

    // --- AI Daily Riddle State ---
    private val _riddleState = MutableStateFlow<UiState<Triple<String, String, String>>>(UiState.Idle)
    val riddleState: StateFlow<UiState<Triple<String, String, String>>> = _riddleState.asStateFlow()

    // --- Active Joined Study Room ---
    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    private val _activeRoomMembers = MutableStateFlow<List<RoomMember>>(emptyList())
    val activeRoomMembers: StateFlow<List<RoomMember>> = _activeRoomMembers.asStateFlow()

    private var roomMembersJob: Job? = null

    init {
        retryProfileInit()
    }

    fun retryProfileInit() {
        viewModelScope.launch {
            repository.ensureProfileInitialized(initialDisplayName)
                .onFailure {
                    _feedbackMessage.value = it.localizedMessage ?: "تعذّر تهيئة الملف الشخصي"
                }
        }
    }

    private fun currentProfile(): UserProfile =
        (profileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId)

    // --- Profile Preferences ---
    fun setAgeMode(mode: AgeMode) {
        viewModelScope.launch {
            repository.updateProfilePreferences(mapOf("ageMode" to mode.name))
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            repository.updateProfilePreferences(mapOf("languageCode" to code))
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun setComfortText(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(mapOf("comfortText" to enabled))
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun updateParentalSettings(limitMinutes: Long, safeMode: Boolean) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                mapOf(
                    "parentalLimitMinutes" to limitMinutes.coerceIn(10L, 480L),
                    "safeMode" to safeMode
                )
            ).onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun awardBonusXp(points: Long) {
        viewModelScope.launch {
            repository.awardXp(points)
        }
    }

    // --- Tasks ---
    fun addTask(title: String, category: TaskCategory, priority: TaskPriority = TaskPriority.MEDIUM) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val xp = when (priority) {
                TaskPriority.HIGH -> 35L
                TaskPriority.MEDIUM -> 20L
                TaskPriority.LOW -> 15L
            }
            repository.addTask(title, category, priority, xpReward = xp)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun toggleTask(task: UserTask) {
        viewModelScope.launch {
            repository.toggleTask(task)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun splitGoalWithAi(goal: String, category: TaskCategory) {
        if (goal.isBlank() || _splittingGoal.value) return
        val lang = currentProfile().languageCode
        viewModelScope.launch {
            _splittingGoal.value = true
            try {
                val steps = aiService.splitGoalIntoSteps(goal, lang)
                steps.forEach { step ->
                    repository.addTask(step, category, TaskPriority.MEDIUM, xpReward = 15L)
                }
                if (steps.isNotEmpty()) {
                    _feedbackMessage.value = if (lang == "ar") {
                        "تم تقسيم الهدف إلى ${steps.size} خطوات عملية!"
                    } else {
                        "Split goal into ${steps.size} actionable steps!"
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _feedbackMessage.value = if (lang == "ar") "انتهى وقت الاتصال، حاول مجدداً." else "AI timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Goal split failed", e)
                _feedbackMessage.value = e.localizedMessage ?: "AI split failed"
            } finally {
                _splittingGoal.value = false
            }
        }
    }

    // --- Habits ---
    fun addHabit(title: String, iconKey: String, targetCount: Long) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addHabit(title, iconKey, targetCount)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun incrementHabit(habit: UserHabit) {
        viewModelScope.launch {
            repository.incrementHabit(habit, dateKey)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    // --- AI Tutor ---
    fun sendTutorMessage(text: String) {
        val clean = text.trim()
        if (clean.isBlank() || _tutorBusy.value) return
        val profile = currentProfile()
        val historySnapshot = _tutorMessages.value.filter { !it.streaming && it.text.isNotBlank() }
        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), isUser = true, text = clean)
        val assistantId = UUID.randomUUID().toString()
        val placeholder = ChatMessage(id = assistantId, isUser = false, text = "", streaming = true)

        _tutorMessages.value = historySnapshot + userMsg + placeholder
        _tutorBusy.value = true
        _tutorError.value = null

        viewModelScope.launch {
            try {
                val reply = aiService.streamTutorReply(
                    historyMessages = historySnapshot,
                    userMessage = clean,
                    ageMode = profile.resolvedAgeMode(),
                    languageCode = profile.languageCode,
                    onDelta = { partial ->
                        _tutorMessages.value = _tutorMessages.value.map { msg ->
                            if (msg.id == assistantId) msg.copy(text = partial, streaming = true) else msg
                        }
                    }
                )
                if (reply.isNotBlank()) {
                    _tutorMessages.value = _tutorMessages.value.map { msg ->
                        if (msg.id == assistantId) msg.copy(text = reply, streaming = false) else msg
                    }
                    repository.awardXp(10L)
                } else {
                    _tutorMessages.value = _tutorMessages.value.filterNot { it.id == assistantId }
                    _tutorError.value = if (profile.languageCode == "ar") "لم يصل رد من المعلم." else "Model returned an empty reply."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Tutor timed out", e)
                _tutorMessages.value = _tutorMessages.value.filterNot { it.id == assistantId }
                _tutorError.value = if (profile.languageCode == "ar") "انتهى وقت الاستجابة، حاول مرة أخرى." else "Response timed out. Please retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tutor failed", e)
                _tutorMessages.value = _tutorMessages.value.filterNot { it.id == assistantId }
                _tutorError.value = e.localizedMessage ?: "Tutor error"
            } finally {
                _tutorBusy.value = false
            }
        }
    }

    fun clearTutorChat() {
        _tutorMessages.value = emptyList()
        _tutorError.value = null
    }

    // --- AI Summarizer & Quiz ---
    fun generateSummaryAndQuiz(topicOrText: String, bitmap: Bitmap?) {
        if (topicOrText.isBlank() && bitmap == null) return
        val profile = currentProfile()
        viewModelScope.launch {
            _summaryState.value = UiState.Loading
            try {
                val result = aiService.summarizeAndQuiz(
                    topicOrText = topicOrText,
                    pageBitmap = bitmap,
                    ageMode = profile.resolvedAgeMode(),
                    languageCode = profile.languageCode
                )
                _summaryState.value = UiState.Success(result)
                repository.awardXp(20L)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Summary timed out", e)
                _summaryState.value = UiState.Error(
                    if (profile.languageCode == "ar") "انتهى وقت التلخيص، حاول مجدداً." else "Summary timed out. Please retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Summary failed", e)
                _summaryState.value = UiState.Error(e.localizedMessage ?: "Summary failed")
            }
        }
    }

    fun saveSummaryOffline(summary: StructuredSummary, bestScore: Int) {
        val lang = currentProfile().languageCode
        viewModelScope.launch {
            repository.saveNote(
                title = summary.title,
                noteType = NoteType.SUMMARY,
                subject = summary.subject,
                bullets = summary.bullets,
                mindMapLines = summary.mindMapLines,
                quizJson = summary.rawQuizJson,
                bestScore = bestScore.toLong()
            ).onSuccess {
                _feedbackMessage.value = if (lang == "ar") "تم الحفظ في مكتبتك بدون إنترنت!" else "Saved to your offline library!"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage
            }
        }
    }

    fun deleteSavedNote(noteId: String) {
        viewModelScope.launch {
            repository.deleteSavedNote(noteId)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    // --- AI Micro-Lessons ---
    fun loadMicroLesson(prompt: String) {
        val lang = currentProfile().languageCode
        viewModelScope.launch {
            _microLessonState.value = UiState.Loading
            try {
                val lesson = aiService.generateMicroLesson(prompt, lang)
                _microLessonState.value = UiState.Success(lesson)
                repository.awardXp(15L)
            } catch (e: TimeoutCancellationException) {
                _microLessonState.value = UiState.Error(if (lang == "ar") "انتهى الوقت، حاول مجدداً." else "Timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Micro-lesson failed", e)
                _microLessonState.value = UiState.Error(e.localizedMessage ?: "Failed to load lesson")
            }
        }
    }

    fun clearMicroLesson() { _microLessonState.value = UiState.Idle }

    // --- AI Interactive Kids Story ---
    fun generateKidsStory(topic: String) {
        val lang = currentProfile().languageCode
        viewModelScope.launch {
            _storyState.value = UiState.Loading
            try {
                val story = aiService.generateStory(topic, lang)
                _storyState.value = UiState.Success(story)
                repository.awardXp(15L)
            } catch (e: TimeoutCancellationException) {
                _storyState.value = UiState.Error(if (lang == "ar") "انتهى الوقت، حاول مجدداً." else "Story timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Story generation failed", e)
                _storyState.value = UiState.Error(e.localizedMessage ?: "Story generation failed")
            }
        }
    }

    fun saveStoryOffline(story: InteractiveStory) {
        val lang = currentProfile().languageCode
        viewModelScope.launch {
            repository.saveNote(
                title = story.title,
                noteType = NoteType.STORY,
                subject = if (lang == "ar") "قصة تفاعلية" else "Story",
                bullets = story.paragraphs + listOf(story.moral),
                mindMapLines = story.choices
            ).onSuccess {
                _feedbackMessage.value = if (lang == "ar") "تم حفظ القصة بدون إنترنت!" else "Story saved offline!"
            }
        }
    }

    // --- AI Daily Riddle ---
    fun generateRiddle() {
        val profile = currentProfile()
        viewModelScope.launch {
            _riddleState.value = UiState.Loading
            try {
                val riddle = aiService.generateBrainRiddle(profile.resolvedAgeMode(), profile.languageCode)
                _riddleState.value = UiState.Success(riddle)
            } catch (e: TimeoutCancellationException) {
                _riddleState.value = UiState.Error(if (profile.languageCode == "ar") "انتهى الوقت، حاول مجدداً." else "Timed out.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Riddle generation failed", e)
                _riddleState.value = UiState.Error(e.localizedMessage ?: "Riddle failed")
            }
        }
    }

    // --- Community Posts ---
    fun createPost(title: String, content: String, category: PostCategory) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.createCommunityPost(
                authorName = profile.displayName,
                title = title,
                content = content,
                category = category,
                ageMode = profile.resolvedAgeMode()
            ).onSuccess {
                _feedbackMessage.value = if (profile.languageCode == "ar") "تمت المشاركة مع المجتمع!" else "Shared with the community!"
            }.onFailure {
                _feedbackMessage.value = it.localizedMessage
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deleteCommunityPost(postId)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun togglePostLike(postId: String) {
        viewModelScope.launch {
            repository.toggleLike(postId)
                .onFailure { _feedbackMessage.value = it.localizedMessage }
        }
    }

    fun observeLikes(postId: String) = repository.observePostLikesCount(postId, currentUserId)
        .catch { emit(0 to false) }

    // --- Quiet Study Rooms ---
    fun createRoom(title: String, topic: String, focusMinutes: Long) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.createStudyRoom(profile.displayName, title, topic, focusMinutes)
                .onSuccess { room ->
                    joinRoom(room.id)
                }.onFailure {
                    _feedbackMessage.value = it.localizedMessage
                }
        }
    }

    fun joinRoom(roomId: String) {
        val profile = currentProfile()
        viewModelScope.launch {
            repository.joinStudyRoom(roomId, profile.displayName, if (profile.languageCode == "ar") "يركز الآن" else "Focusing")
                .onSuccess {
                    _activeRoomId.value = roomId
                    observeActiveRoomMembers(roomId)
                }
        }
    }

    private fun observeActiveRoomMembers(roomId: String) {
        roomMembersJob?.cancel()
        roomMembersJob = viewModelScope.launch {
            repository.observeRoomMembers(roomId, currentUserId)
                .catch { Log.w(TAG, "Error observing room members", it) }
                .collect { members ->
                    if (_activeRoomId.value == roomId) {
                        _activeRoomMembers.value = members
                    }
                }
        }
    }

    fun leaveRoom(roomId: String) {
        roomMembersJob?.cancel()
        roomMembersJob = null
        viewModelScope.launch {
            repository.leaveStudyRoom(roomId)
            if (_activeRoomId.value == roomId) {
                _activeRoomId.value = null
                _activeRoomMembers.value = emptyList()
            }
        }
    }

    fun deleteRoom(roomId: String) {
        if (_activeRoomId.value == roomId) {
            roomMembersJob?.cancel()
            roomMembersJob = null
        }
        viewModelScope.launch {
            repository.deleteStudyRoom(roomId)
            if (_activeRoomId.value == roomId) {
                _activeRoomId.value = null
                _activeRoomMembers.value = emptyList()
            }
        }
    }
}
