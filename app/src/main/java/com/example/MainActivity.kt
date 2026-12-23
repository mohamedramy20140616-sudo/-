package com.example

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.GeminiAiService
import com.example.data.AgeMode
import com.example.data.OmniLifeRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.omniStrings
import com.example.ui.AuthScreen
import com.example.ui.OmniLifeViewModel
import com.example.ui.components.ProfileSettingsSheet
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LearnScreen
import com.example.ui.screens.LifeScreen
import com.example.ui.signOutUser
import com.example.ui.theme.OmniLifeTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure App Check with launch intent before Compose UI or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            OmniLifeRoot()
        }
    }
}

@Composable
private fun OmniLifeRoot() {
    val context = LocalContext.current
    val firebaseReady = remember(context) {
        runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
    }
    var currentUser by remember(firebaseReady) {
        mutableStateOf(
            if (firebaseReady) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        )
    }
    var guestLang by remember { mutableStateOf("ar") }

    DisposableEffect(firebaseReady) {
        if (!firebaseReady) {
            onDispose { }
        } else {
            val auth = runCatching { Firebase.auth }.getOrNull()
            val listener = FirebaseAuth.AuthStateListener { a ->
                currentUser = a.currentUser
            }
            auth?.addAuthStateListener(listener)
            onDispose { auth?.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    if (user == null) {
        OmniLifeTheme(ageMode = AgeMode.STUDENT, languageCode = guestLang) {
            AuthScreen(
                languageCode = guestLang,
                onToggleLanguage = { guestLang = if (guestLang == "ar") "en" else "ar" },
                onAuthSuccess = {
                    if (firebaseReady) {
                        currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                    }
                }
            )
        }
    } else {
        key(user.uid) {
            val viewModel: OmniLifeViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        OmniLifeViewModel(
                            repository = OmniLifeRepository(db),
                            aiService = GeminiAiService(),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName ?: "OmniLife Learner"
                        )
                    }
                }
            )
            OmniLifeApp(
                viewModel = viewModel,
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    var online by remember {
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        mutableStateOf(caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
    }

    DisposableEffect(cm) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = false }
        }
        runCatching { cm.registerDefaultNetworkCallback(callback) }
        onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
    }
    return online
}

private data class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OmniLifeApp(
    viewModel: OmniLifeViewModel,
    userEmail: String?
) {
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val habitsState by viewModel.habitsState.collectAsStateWithLifecycle()
    val notesState by viewModel.savedNotesState.collectAsStateWithLifecycle()
    val postsState by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val roomsState by viewModel.studyRoomsState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val tutorMessages by viewModel.tutorMessages.collectAsStateWithLifecycle()
    val tutorBusy by viewModel.tutorBusy.collectAsStateWithLifecycle()
    val tutorError by viewModel.tutorError.collectAsStateWithLifecycle()
    val summaryState by viewModel.summaryState.collectAsStateWithLifecycle()
    val storyState by viewModel.storyState.collectAsStateWithLifecycle()
    val microLessonState by viewModel.microLessonState.collectAsStateWithLifecycle()
    val splittingGoal by viewModel.splittingGoal.collectAsStateWithLifecycle()
    val riddleState by viewModel.riddleState.collectAsStateWithLifecycle()
    val activeRoomId by viewModel.activeRoomId.collectAsStateWithLifecycle()
    val activeRoomMembers by viewModel.activeRoomMembers.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
        ?: UserProfile(userId = viewModel.currentUserId)
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val habits = (habitsState as? UiState.Success)?.data.orEmpty()
    val savedNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val rooms = (roomsState as? UiState.Success)?.data.orEmpty()

    val anyLoading = profileState is UiState.Loading ||
        tasksState is UiState.Loading ||
        habitsState is UiState.Loading
    val syncError = (profileState as? UiState.Error)?.message
        ?: (tasksState as? UiState.Error)?.message
        ?: (habitsState as? UiState.Error)?.message
        ?: (postsState as? UiState.Error)?.message
        ?: (roomsState as? UiState.Error)?.message

    val isOnline = rememberIsOnline()
    val strings = omniStrings(profile.languageCode)
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    var currentTab by remember { mutableIntStateOf(0) }
    var learnSubTab by remember { mutableIntStateOf(0) }
    var lifeSubTab by remember { mutableIntStateOf(0) }
    var communitySubTab by remember { mutableIntStateOf(0) }
    var showProfileSheet by remember { mutableStateOf(false) }

    if (currentTab != 0) {
        BackHandler { currentTab = 0 }
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val destinations = listOf(
        NavDestination(strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
        NavDestination(strings.navLearn, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_learn"),
        NavDestination(strings.navLife, Icons.Filled.CheckCircle, Icons.Outlined.CheckCircle, "nav_life"),
        NavDestination(strings.navCommunity, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_community")
    )

    OmniLifeTheme(
        ageMode = profile.resolvedAgeMode(),
        languageCode = profile.languageCode,
        comfortText = profile.comfortText
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        navigationIcon = {
                            TextButton(
                                onClick = {
                                    viewModel.setLanguage(if (profile.languageCode == "ar") "en" else "ar")
                                },
                                modifier = Modifier.testTag("topbar_lang_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = strings.languageLabel,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (profile.languageCode == "ar") "EN" else "ع",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        },
                        title = {
                            Text(
                                text = "OmniLife",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        actions = {
                            IconButton(
                                onClick = { showProfileSheet = true },
                                modifier = Modifier.testTag("open_profile_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = strings.settingsTitle,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            destinations.forEachIndexed { idx, dest ->
                                val selected = currentTab == idx
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.weight(1f))
                            destinations.forEachIndexed { idx, dest ->
                                val selected = currentTab == idx
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = idx },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, maxLines = 1) },
                                    modifier = Modifier.testTag(dest.tag)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        if (anyLoading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        syncError?.let { err ->
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { viewModel.retryProfileInit() }) {
                                        Text(strings.retry)
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            when (currentTab) {
                                0 -> HomeScreen(
                                    profile = profile,
                                    tasks = tasks,
                                    habits = habits,
                                    savedNotesCount = savedNotes.size,
                                    isOnline = isOnline,
                                    onSelectAgeMode = viewModel::setAgeMode,
                                    onOpenLearnTab = { sub ->
                                        learnSubTab = sub
                                        currentTab = 1
                                    },
                                    onOpenLifeTab = { sub ->
                                        lifeSubTab = sub
                                        currentTab = 2
                                    },
                                    onOpenCommunityTab = { sub ->
                                        communitySubTab = sub
                                        currentTab = 3
                                    },
                                    onOpenSettings = { showProfileSheet = true },
                                    onToggleTask = viewModel::toggleTask
                                )
                                1 -> LearnScreen(
                                    selectedSubTab = learnSubTab,
                                    onSelectSubTab = { learnSubTab = it },
                                    profile = profile,
                                    tutorMessages = tutorMessages,
                                    tutorBusy = tutorBusy,
                                    tutorError = tutorError,
                                    summaryState = summaryState,
                                    savedNotes = savedNotes,
                                    microLessonState = microLessonState,
                                    onSendTutor = viewModel::sendTutorMessage,
                                    onClearTutor = viewModel::clearTutorChat,
                                    onGenerateSummary = viewModel::generateSummaryAndQuiz,
                                    onSaveSummaryOffline = viewModel::saveSummaryOffline,
                                    onShareSummary = { title, content, cat ->
                                        viewModel.createPost(title, content, cat)
                                        communitySubTab = 0
                                        currentTab = 3
                                    },
                                    onDeleteSavedNote = viewModel::deleteSavedNote,
                                    onLoadMicroLesson = viewModel::loadMicroLesson,
                                    onClearMicroLesson = viewModel::clearMicroLesson
                                )
                                2 -> LifeScreen(
                                    selectedSubTab = lifeSubTab,
                                    onSelectSubTab = { lifeSubTab = it },
                                    profile = profile,
                                    tasks = tasks,
                                    habits = habits,
                                    splittingGoal = splittingGoal,
                                    storyState = storyState,
                                    riddleState = riddleState,
                                    onAddTask = viewModel::addTask,
                                    onToggleTask = viewModel::toggleTask,
                                    onDeleteTask = viewModel::deleteTask,
                                    onSplitGoal = viewModel::splitGoalWithAi,
                                    onAddHabit = viewModel::addHabit,
                                    onIncrementHabit = viewModel::incrementHabit,
                                    onDeleteHabit = viewModel::deleteHabit,
                                    onGenerateStory = viewModel::generateKidsStory,
                                    onSaveStoryOffline = viewModel::saveStoryOffline,
                                    onGenerateRiddle = viewModel::generateRiddle,
                                    onAwardXp = viewModel::awardBonusXp,
                                    onOpenSettings = { showProfileSheet = true }
                                )
                                else -> CommunityScreen(
                                    selectedSubTab = communitySubTab,
                                    onSelectSubTab = { communitySubTab = it },
                                    profile = profile,
                                    currentUserId = viewModel.currentUserId,
                                    posts = posts,
                                    rooms = rooms,
                                    activeRoomId = activeRoomId,
                                    activeRoomMembers = activeRoomMembers,
                                    observeLikes = viewModel::observeLikes,
                                    onCreatePost = viewModel::createPost,
                                    onDeletePost = viewModel::deletePost,
                                    onToggleLike = viewModel::togglePostLike,
                                    onCreateRoom = viewModel::createRoom,
                                    onJoinRoom = viewModel::joinRoom,
                                    onLeaveRoom = viewModel::leaveRoom,
                                    onDeleteRoom = viewModel::deleteRoom
                                )
                            }
                        }
                    }
                }
            }

            if (showProfileSheet) {
                ProfileSettingsSheet(
                    profile = profile,
                    userEmail = userEmail,
                    onDismiss = { showProfileSheet = false },
                    onSelectAgeMode = viewModel::setAgeMode,
                    onSelectLanguage = viewModel::setLanguage,
                    onToggleComfortText = viewModel::setComfortText,
                    onUpdateParental = viewModel::updateParentalSettings,
                    onSignOut = {
                        showProfileSheet = false
                        signOutUser(credentialManager, scope)
                    }
                )
            }
        }
    }
}
