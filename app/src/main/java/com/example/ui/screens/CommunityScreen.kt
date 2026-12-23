package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CommunityPost
import com.example.data.PostCategory
import com.example.data.RoomMember
import com.example.data.StudyRoom
import com.example.data.UserProfile
import com.example.data.formatRelativeTime
import com.example.data.localizedLabel
import com.example.data.omniStrings
import kotlinx.coroutines.flow.Flow

@Composable
fun CommunityScreen(
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    profile: UserProfile,
    currentUserId: String,
    posts: List<CommunityPost>,
    rooms: List<StudyRoom>,
    activeRoomId: String?,
    activeRoomMembers: List<RoomMember>,
    observeLikes: (String) -> Flow<Pair<Int, Boolean>>,
    onCreatePost: (String, String, PostCategory) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onCreateRoom: (String, String, Long) -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: (String) -> Unit,
    onDeleteRoom: (String) -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val tabs = listOf(strings.subTabFeed, strings.subTabRooms)

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PrimaryTabRow(
            selectedTabIndex = selectedSubTab.coerceIn(0, 1),
            modifier = Modifier.widthIn(max = 760.dp)
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { onSelectSubTab(idx) },
                    text = { Text(title, maxLines = 1, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.testTag("community_tab_$idx")
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 760.dp)
        ) {
            if (selectedSubTab == 0) {
                FeedTabContent(
                    profile = profile,
                    currentUserId = currentUserId,
                    posts = posts,
                    observeLikes = observeLikes,
                    onCreatePost = onCreatePost,
                    onDeletePost = onDeletePost,
                    onToggleLike = onToggleLike
                )
            } else {
                StudyRoomsTabContent(
                    profile = profile,
                    currentUserId = currentUserId,
                    rooms = rooms,
                    activeRoomId = activeRoomId,
                    activeRoomMembers = activeRoomMembers,
                    onCreateRoom = onCreateRoom,
                    onJoinRoom = onJoinRoom,
                    onLeaveRoom = onLeaveRoom,
                    onDeleteRoom = onDeleteRoom
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeedTabContent(
    profile: UserProfile,
    currentUserId: String,
    posts: List<CommunityPost>,
    observeLikes: (String) -> Flow<Pair<Int, Boolean>>,
    onCreatePost: (String, String, PostCategory) -> Unit,
    onDeletePost: (String) -> Unit,
    onToggleLike: (String) -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(PostCategory.SUMMARY) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.newPostBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isArabic) "العنوان" else "Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text(if (isArabic) "الملخص أو الفكرة" else "Summary or Idea") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PostCategory.SUMMARY, PostCategory.TIP, PostCategory.ART_IDEA, PostCategory.STORY).forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.localizedLabel(isArabic)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePost(title, content, category)
                        showCreateDialog = false
                    },
                    enabled = title.isNotBlank() && content.isNotBlank()
                ) { Text(strings.shareToCommunityBtn) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("new_post_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.newPostBtn, fontWeight = FontWeight.Bold)
            }
        }

        if (posts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.emptyPosts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(posts, key = { it.id }) { post ->
                val likesPair by remember(post.id) { observeLikes(post.id) }
                    .collectAsStateWithLifecycle(initialValue = 0 to false)
                val (count, likedByMe) = likesPair
                val authorInitial = post.authorName.trim().take(1).uppercase().ifBlank { "?" }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Crystal-clear author header ("من مين" + category + time!)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = authorInitial,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = post.authorName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${post.resolvedAgeMode().localizedLabel(isArabic)} · ${formatRelativeTime(post.createdAt, isArabic)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = post.resolvedCategory().localizedLabel(isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = post.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(post.content, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onToggleLike(post.id) }) {
                                Icon(
                                    imageVector = if (likedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isArabic) "إعجاب" else "Like",
                                    tint = if (likedByMe) Color(0xFFE05A47) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(count.toString(), style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, "${post.title}\n\n${post.content}\n\n— OmniLife")
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, strings.inviteShare))
                                }
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = strings.inviteShare)
                            }
                            Spacer(Modifier.weight(1f))
                            if (post.authorId == currentUserId) {
                                IconButton(onClick = { onDeletePost(post.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudyRoomsTabContent(
    profile: UserProfile,
    currentUserId: String,
    rooms: List<StudyRoom>,
    activeRoomId: String?,
    activeRoomMembers: List<RoomMember>,
    onCreateRoom: (String, String, Long) -> Unit,
    onJoinRoom: (String) -> Unit,
    onLeaveRoom: (String) -> Unit,
    onDeleteRoom: (String) -> Unit
) {
    val strings = omniStrings(profile.languageCode)
    val isArabic = profile.languageCode == "ar"
    val context = LocalContext.current
    var showCreateRoom by remember { mutableStateOf(false) }

    if (showCreateRoom) {
        var title by remember { mutableStateOf("") }
        var topic by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateRoom = false },
            title = { Text(strings.newRoomBtn) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isArabic) "اسم الغرفة" else "Room Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text(if (isArabic) "المادة أو الهدف" else "Topic / Goal") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateRoom(title, topic, 25L)
                        showCreateRoom = false
                    },
                    enabled = title.isNotBlank()
                ) { Text(strings.add) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateRoom = false }) { Text(strings.cancel) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = { showCreateRoom = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("new_room_btn")
            ) {
                Icon(Icons.Filled.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.newRoomBtn, fontWeight = FontWeight.Bold)
            }
        }

        if (rooms.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.emptyRooms,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(rooms, key = { it.id }) { room ->
                val isJoined = activeRoomId == room.id
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isJoined) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (isArabic) "المضيف: ${room.hostName} · ${room.topic}" else "Host: ${room.hostName} · ${room.topic}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "#${room.roomCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${room.focusMinutes} ${strings.minUnit}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        if (isJoined && activeRoomMembers.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = (if (isArabic) "المتواجدون (${activeRoomMembers.size}): " else "Active (${activeRoomMembers.size}): ") +
                                    activeRoomMembers.joinToString(" • ") { it.displayName },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isJoined) {
                                OutlinedButton(onClick = { onLeaveRoom(room.id) }, shape = RoundedCornerShape(12.dp)) {
                                    Text(strings.leaveRoom)
                                }
                            } else {
                                Button(onClick = { onJoinRoom(room.id) }, shape = RoundedCornerShape(12.dp)) {
                                    Text(strings.joinRoom)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val share = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            if (isArabic) "انضم إليّ في غرفة المذاكرة الهادئة '${room.title}' على تطبيق OmniLife! رمز الغرفة: ${room.roomCode}"
                                            else "Join my quiet study room '${room.title}' on OmniLife! Code: ${room.roomCode}"
                                        )
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(share, strings.inviteShare))
                                },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.inviteShare)
                            }
                            if (room.hostId == currentUserId) {
                                IconButton(onClick = { onDeleteRoom(room.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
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
