package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class OmniLifeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    companion object {
        private val configuredDbs: MutableSet<FirebaseFirestore> =
            java.util.Collections.newSetFromMap(java.util.WeakHashMap())
    }

    init {
        // Enable durable local disk cache for true Offline Mode support (once per instance).
        synchronized(configuredDbs) {
            if (configuredDbs.add(db)) {
                runCatching {
                    val settings = firestoreSettings {
                        setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                    }
                    db.firestoreSettings = settings
                }
            }
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> wrapFirestoreCatch(
        flow: Flow<T>,
        operationType: OperationType,
        path: String,
        uid: String
    ): Flow<T> = flow.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Profile ---
    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile read." }
        val path = "users/$uid"
        emitAll(
            wrapFirestoreCatch(
                db.collection("users").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(
                                UserProfile::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    },
                OperationType.GET,
                path,
                uid
            )
        )
    }

    suspend fun ensureProfileInitialized(displayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "OmniLife Learner" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "ageMode" to AgeMode.STUDENT.name,
                    "languageCode" to "ar",
                    "comfortText" to false,
                    "xp" to 50L,
                    "level" to 1L,
                    "streakDays" to 1L,
                    "dailyGoalMinutes" to 30L,
                    "parentalLimitMinutes" to 90L,
                    "safeMode" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                seedStarterHabitsIfEmpty(uid)
                seedStarterTasksIfEmpty(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterHabitsIfEmpty(uid: String) {
        val habitsRef = db.collection("users").document(uid).collection("habits")
        val existing = habitsRef.limit(1).get().await()
        if (!existing.isEmpty) return
        val defaults = listOf(
            Triple("شرب 8 أكواب ماء", "water", 8L),
            Triple("قراءة 15 دقيقة", "book", 1L),
            Triple("مشي أو رياضة خفيفة", "walk", 1L)
        )
        val batch = db.batch()
        defaults.forEach { (title, icon, target) ->
            val ref = habitsRef.document()
            batch.set(
                ref,
                mapOf(
                    "title" to title,
                    "iconKey" to icon,
                    "targetCount" to target,
                    "currentCount" to 0L,
                    "streakCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    private suspend fun seedStarterTasksIfEmpty(uid: String) {
        val tasksRef = db.collection("users").document(uid).collection("tasks")
        val existing = tasksRef.limit(1).get().await()
        if (!existing.isEmpty) return
        val defaults = listOf(
            Triple("جرّب سؤال المعلم الذكي نُور", TaskCategory.STUDY.name, 25L),
            Triple("أنشئ أول ملخص واختبار تفاعلي", TaskCategory.STUDY.name, 30L),
            Triple("خذ استراحة 5 دقائق لشرب الماء", TaskCategory.WELLNESS.name, 15L)
        )
        val batch = db.batch()
        defaults.forEach { (title, cat, xp) ->
            val ref = tasksRef.document()
            batch.set(
                ref,
                mapOf(
                    "title" to title,
                    "category" to cat,
                    "completed" to false,
                    "priority" to TaskPriority.MEDIUM.name,
                    "xpReward" to xp,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.commit().await()
    }

    suspend fun updateProfilePreferences(
        updates: Map<String, Any>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeUpdates = updates.toMutableMap().apply {
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun awardXp(delta: Long): Result<Unit> {
        if (delta <= 0L) return Result.success(Unit)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            val currentXp = (snap.getLong("xp") ?: 0L).coerceAtLeast(0L)
            val newXp = (currentXp + delta).coerceAtMost(10_000_000L)
            val newLevel = (newXp / 200L + 1L).coerceIn(1L, 1000L)
            docRef.update(
                mapOf(
                    "xp" to newXp,
                    "level" to newLevel,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Tasks ---
    fun observeTasks(userId: String): Flow<List<UserTask>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/tasks"
        emitAll(
            wrapFirestoreCatch(
                db.collection("users").document(uid).collection("tasks")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            UserTask::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedWith(compareBy<UserTask> { it.completed }.thenByDescending { it.createdAt?.seconds ?: 0L })
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun addTask(
        title: String,
        category: TaskCategory,
        priority: TaskPriority = TaskPriority.MEDIUM,
        dueLabel: String? = null,
        xpReward: Long = 20L
    ): Result<Unit> {
        val trimmed = title.trim().take(160)
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Title cannot be blank"))
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("tasks").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to trimmed,
                "category" to category.name,
                "completed" to false,
                "priority" to priority.name,
                "dueLabel" to dueLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "xpReward" to xpReward.coerceIn(0L, 500L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTask(task: UserTask): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            require(task.id.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("tasks").document(task.id)
            docPath = docRef.path
            val nextDone = !task.completed
            docRef.update(
                mapOf(
                    "completed" to nextDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (nextDone) awardXp(task.xpReward)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("tasks").document(taskId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Habits ---
    fun observeHabits(userId: String): Flow<List<UserHabit>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/habits"
        emitAll(
            wrapFirestoreCatch(
                db.collection("users").document(uid).collection("habits")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            UserHabit::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun addHabit(title: String, iconKey: String, targetCount: Long): Result<Unit> {
        val trimmed = title.trim().take(100)
        if (trimmed.isBlank()) return Result.failure(IllegalArgumentException("Habit title required"))
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/habits"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("habits").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to trimmed,
                "iconKey" to iconKey.take(40).ifBlank { "check" },
                "targetCount" to targetCount.coerceIn(1L, 50L),
                "currentCount" to 0L,
                "streakCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementHabit(habit: UserHabit, dateKey: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/habits/${habit.id}"
        return try {
            val uid = requireUserId()
            require(habit.id.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("habits").document(habit.id)
            docPath = docRef.path
            val baseCount = if (habit.lastDoneDate == dateKey) habit.currentCount else 0L
            val nextCount = if (baseCount >= habit.targetCount) 0L else (baseCount + 1L).coerceAtMost(50L)
            val reachedTarget = baseCount < habit.targetCount && nextCount >= habit.targetCount
            val nextStreak = if (reachedTarget) (habit.streakCount + 1L).coerceAtMost(36500L) else habit.streakCount
            docRef.update(
                mapOf(
                    "currentCount" to nextCount,
                    "streakCount" to nextStreak,
                    "lastDoneDate" to dateKey.take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (reachedTarget) awardXp(15L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteHabit(habitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/habits/$habitId"
        return try {
            val uid = requireUserId()
            require(habitId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("habits").document(habitId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Saved Offline Library Notes ---
    fun observeSavedNotes(userId: String): Flow<List<SavedNote>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$uid/saved_notes"
        emitAll(
            wrapFirestoreCatch(
                db.collection("users").document(uid).collection("saved_notes")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            SavedNote::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun saveNote(
        title: String,
        noteType: NoteType,
        subject: String,
        bullets: List<String>,
        mindMapLines: List<String>,
        quizJson: String = "[]",
        bestScore: Long = 0L
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_notes"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("saved_notes").document()
            docPath = docRef.path
            val payload = mapOf(
                "title" to title.trim().ifBlank { "ملخص OmniLife" }.take(140),
                "noteType" to noteType.name,
                "subject" to subject.trim().ifBlank { "General" }.take(60),
                "summaryBullets" to bullets.take(15).map { it.take(300) },
                "mindMapLines" to mindMapLines.take(20).map { it.take(200) },
                "quizJson" to quizJson.take(20000),
                "bestScore" to bestScore.coerceIn(0L, 100L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            awardXp(30L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedNote(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_notes/$noteId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("saved_notes").document(noteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Community Posts ---
    fun observeCommunityPosts(userId: String): Flow<List<CommunityPost>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "community_posts"
        emitAll(
            wrapFirestoreCatch(
                db.collection("community_posts")
                    .whereEqualTo("publicVisible", true)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            CommunityPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun createCommunityPost(
        authorName: String,
        title: String,
        content: String,
        category: PostCategory,
        ageMode: AgeMode
    ): Result<Unit> {
        val cleanTitle = title.trim().take(140)
        val cleanContent = content.trim().take(3000)
        if (cleanTitle.isBlank() || cleanContent.isBlank()) {
            return Result.failure(IllegalArgumentException("Title and content are required"))
        }
        var docPath = "community_posts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("community_posts").document()
            docPath = docRef.path
            val payload = mapOf(
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "OmniLife Learner" }.take(80),
                "title" to cleanTitle,
                "content" to cleanContent,
                "category" to category.name,
                "ageMode" to ageMode.name,
                "publicVisible" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            awardXp(35L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(postId: String): Result<Unit> {
        var docPath = "community_posts/$postId"
        return try {
            requireUserId()
            val docRef = db.collection("community_posts").document(postId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(postId: String): Result<Boolean> {
        var docPath = "community_posts/$postId/likes"
        return try {
            val uid = requireUserId()
            val likeRef = db.collection("community_posts").document(postId)
                .collection("likes").document(uid)
            docPath = likeRef.path
            val snap = likeRef.get().await()
            if (snap.exists() && snap.getBoolean("active") == true) {
                likeRef.update("active", false).await()
                Result.success(false)
            } else if (snap.exists()) {
                likeRef.update("active", true).await()
                Result.success(true)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to postId,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observePostLikesCount(postId: String, userId: String): Flow<Pair<Int, Boolean>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "community_posts/$postId/likes"
        emitAll(
            wrapFirestoreCatch(
                db.collection("community_posts").document(postId)
                    .collection("likes")
                    .whereEqualTo("active", true)
                    .snapshots()
                    .map { snapshot ->
                        val docs = snapshot.documents
                        val likedByMe = docs.any { it.id == uid }
                        docs.size to likedByMe
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    // --- Quiet Study Rooms ---
    fun observeStudyRooms(userId: String): Flow<List<StudyRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "study_rooms"
        emitAll(
            wrapFirestoreCatch(
                db.collection("study_rooms")
                    .whereEqualTo("openRoom", true)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            StudyRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun createStudyRoom(
        hostName: String,
        title: String,
        topic: String,
        focusMinutes: Long
    ): Result<StudyRoom> {
        val cleanTitle = title.trim().take(100)
        val cleanTopic = topic.trim().take(80)
        if (cleanTitle.isBlank()) return Result.failure(IllegalArgumentException("Room title required"))
        var docPath = "study_rooms"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("study_rooms").document()
            docPath = docRef.path
            val roomCode = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to hostName.trim().ifBlank { "OmniLife Host" }.take(80),
                "title" to cleanTitle,
                "topic" to cleanTopic.ifBlank { "Focus Session" },
                "roomCode" to roomCode,
                "focusMinutes" to focusMinutes.coerceIn(5L, 120L),
                "openRoom" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            joinStudyRoom(docRef.id, hostName, "Focusing")
            awardXp(25L)
            Result.success(
                StudyRoom(
                    id = docRef.id,
                    hostId = uid,
                    hostName = hostName,
                    title = cleanTitle,
                    topic = cleanTopic,
                    roomCode = roomCode,
                    focusMinutes = focusMinutes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinStudyRoom(roomId: String, displayName: String, status: String): Result<Unit> {
        var docPath = "study_rooms/$roomId/members"
        return try {
            val uid = requireUserId()
            val ref = db.collection("study_rooms").document(roomId).collection("members").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to displayName.trim().ifBlank { "Learner" }.take(80),
                        "status" to status.take(60),
                        "active" to true
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { "Learner" }.take(80),
                        "status" to status.take(60),
                        "active" to true,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun leaveStudyRoom(roomId: String): Result<Unit> {
        var docPath = "study_rooms/$roomId/members"
        return try {
            val uid = requireUserId()
            val ref = db.collection("study_rooms").document(roomId).collection("members").document(uid)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeRoomMembers(roomId: String, userId: String): Flow<List<RoomMember>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "study_rooms/$roomId/members"
        emitAll(
            wrapFirestoreCatch(
                db.collection("study_rooms").document(roomId)
                    .collection("members")
                    .whereEqualTo("active", true)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(
                            RoomMember::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    },
                OperationType.LIST,
                path,
                uid
            )
        )
    }

    suspend fun deleteStudyRoom(roomId: String): Result<Unit> {
        var docPath = "study_rooms/$roomId"
        return try {
            requireUserId()
            val ref = db.collection("study_rooms").document(roomId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
