package com.example.recipefinder.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.example.recipefinder.data.PublicProfile
import com.example.recipefinder.database.FeedPost
import com.example.recipefinder.ui.theme.Primary
import com.example.recipefinder.ui.theme.Secondary
import com.example.recipefinder.ui.theme.Tertiary
import com.example.recipefinder.ui.theme.Typography

/** A followed user. [profile] is null / not public when the user is private (shown as "Private user"). */
data class FollowedUser(val uid: String, val profile: PublicProfile?, val unviewedCount: Int)

fun PublicProfile?.visibleName(): String = when {
    this == null || !isPublic -> "Private user"
    displayName.isBlank() -> "Anonymous"
    else -> displayName
}

@Composable
fun SocialScreen(
    followed: List<FollowedUser>,
    feed: List<FeedPost> = emptyList(),
    /** Runs a name/uid search over public profiles, delivering results to the callback. */
    onSearch: (String, (List<PublicProfile>) -> Unit) -> Unit,
    onUserClick: (String) -> Unit,
    onUnfollow: (String) -> Unit,
    onRecipeClick: ((Int) -> Unit)? = null,
    onDismissPost: ((String) -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<PublicProfile>?>(null) }
    var selectedTab by remember { mutableIntStateOf(1) }
    var previousTab by remember { mutableIntStateOf(1) }
    val doSearch = {
        if (query.isBlank()) results = null
        else onSearch(query) { results = it }
    }
    val found = results

    Column(modifier = Modifier.fillMaxSize()) {
        // Tab header — Primary background acts as the page header
        val unviewedTotal = followed.sumOf { it.unviewedCount }
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Primary,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = Color.White
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { previousTab = selectedTab; selectedTab = 0 },
                text = {
                    Box {
                        Text(
                            "Following",
                            style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White.copy(alpha = if (selectedTab == 0) 1f else 0.6f)
                        )
                        if (unviewedTotal > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 6.dp, y = (-2).dp)
                                    .size(8.dp)
                                    .background(Color.Red, CircleShape)
                            )
                        }
                    }
                }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { previousTab = selectedTab; selectedTab = 1 },
                text = {
                    Text(
                        "Feed",
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White.copy(alpha = if (selectedTab == 1) 1f else 0.6f)
                    )
                }
            )
        }

        // Body — real-time swipe between tabs
        val scope = rememberCoroutineScope()
        val offsetX = remember { Animatable(0f) }
        // Threshold: swipe past 30% of screen width to commit
        val COMMIT_FRACTION = 0.30f

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthPx = constraints.maxWidth.toFloat()

            // Gesture handler
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(found, selectedTab) {
                        if (found != null) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var drag = 0f
                            horizontalDrag(down.id) { change ->
                                val delta = change.positionChange().x
                                drag += delta
                                // Only allow drag toward an adjacent tab
                                val canLeft = selectedTab < 1   // tab 0 can go left? No. tab 1 can go left? No tabs beyond 1
                                val canRight = selectedTab > 0
                                val clamped = when {
                                    delta < 0 && selectedTab >= 1 -> 0f // already at rightmost
                                    delta > 0 && selectedTab <= 0 -> 0f // already at leftmost
                                    else -> delta
                                }
                                scope.launch { offsetX.snapTo((offsetX.value + clamped).coerceIn(-widthPx, widthPx)) }
                                change.consume()
                            }
                            // On release: commit or spring back
                            scope.launch {
                                val threshold = widthPx * COMMIT_FRACTION
                                when {
                                    offsetX.value < -threshold -> {
                                        // commit left → Feed (tab 1)
                                        offsetX.animateTo(-widthPx, spring())
                                        previousTab = selectedTab
                                        selectedTab = 1
                                        offsetX.snapTo(0f)
                                    }
                                    offsetX.value > threshold -> {
                                        // commit right → Following (tab 0)
                                        offsetX.animateTo(widthPx, spring())
                                        previousTab = selectedTab
                                        selectedTab = 0
                                        offsetX.snapTo(0f)
                                    }
                                    else -> offsetX.animateTo(0f, spring())
                                }
                            }
                        }
                    }
            ) {
                // Current tab content
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                ) {
                    TabContent(
                        tab = selectedTab,
                        found = found,
                        followed = followed,
                        feed = feed,
                        query = query,
                        onQueryChange = { query = it; if (it.isBlank()) results = null },
                        onSearch = doSearch,
                        onUserClick = onUserClick,
                        onUnfollow = onUnfollow,
                        onRecipeClick = onRecipeClick,
                        onDismissPost = onDismissPost
                    )
                }
                // Adjacent tab content (only rendered while dragging)
                if (offsetX.value != 0f) {
                    val adjacentTab = if (offsetX.value < 0) 1 else 0
                    val adjacentOffset = if (offsetX.value < 0) widthPx else -widthPx
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset { IntOffset((offsetX.value + adjacentOffset).roundToInt(), 0) }
                    ) {
                        TabContent(
                            tab = adjacentTab,
                            found = null,
                            followed = followed,
                            feed = feed,
                            query = query,
                            onQueryChange = { query = it; if (it.isBlank()) results = null },
                            onSearch = doSearch,
                            onUserClick = onUserClick,
                            onUnfollow = onUnfollow,
                            onRecipeClick = onRecipeClick,
                            onDismissPost = onDismissPost
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: Int,
    found: List<PublicProfile>?,
    followed: List<FollowedUser>,
    feed: List<FeedPost>,
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onUserClick: (String) -> Unit,
    onUnfollow: (String) -> Unit,
    onRecipeClick: ((Int) -> Unit)?,
    onDismissPost: ((String) -> Unit)?
) {
    when {
        found != null -> {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(
                    "Search results",
                    style = Typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Secondary
                )
                if (found.isEmpty()) Text("No users found.", modifier = Modifier.padding(top = 8.dp), color = Color.Gray)
                LazyColumn(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                    items(found, key = { it.uid }) { profile ->
                        UserRow(profile.visibleName(), 0, true) { onUserClick(profile.uid) }
                    }
                }
            }
        }
        tab == 0 -> {
            Column(modifier = Modifier.fillMaxSize()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search users by name or ID", style = Typography.bodyMedium) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = Secondary) },
                    trailingIcon = {
                        if (query.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = Color.Gray,
                                modifier = Modifier.clickable { onQueryChange("") }
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = Secondary,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = Color.Black,
                        unfocusedTextColor = Color.Black,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .shadow(2.dp, RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                if (followed.isEmpty() && found == null) {
                    Text(
                        "You aren't following anyone yet.\nSearch for users above to get started.",
                        modifier = Modifier.padding(top = 8.dp),
                        color = Color.Gray,
                        style = Typography.bodyMedium
                    )
                }
                LazyColumn(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                    items(followed, key = { it.uid }) { user ->
                        val canOpen = user.profile?.isPublic == true
                        UserRow(
                            name = user.profile.visibleName(),
                            unviewed = user.unviewedCount,
                            clickable = canOpen,
                            onUnfollow = { onUnfollow(user.uid) },
                            onClick = { onUserClick(user.uid) }
                        )
                    }
                }
                } // inner Column
            }
        }
        else -> {
            if (feed.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "No posts yet.\nFollow users and their new recipes will appear here.",
                        color = Color.Gray,
                        style = Typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    item { Spacer(modifier = Modifier.padding(top = 8.dp)) }
                    items(feed, key = { it.id }) { post ->
                        FeedPostCard(
                            post = post,
                            onRecipeClick = onRecipeClick,
                            onAuthorClick = { onUserClick(it) },
                            onDismiss = onDismissPost?.let { cb -> { cb(post.id) } }
                        )
                    }
                    item { Spacer(modifier = Modifier.padding(bottom = 8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun UserRow(
    name: String,
    unviewed: Int,
    clickable: Boolean,
    onUnfollow: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val isPrivate = name == "Private user"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp))
                .background(Color.White, shape = RoundedCornerShape(12.dp))
                .clickable(enabled = clickable, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (isPrivate) Color.Gray.copy(alpha = 0.1f) else Tertiary.copy(alpha = 0.4f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPrivate) Icons.Filled.Lock else Icons.Filled.AccountCircle,
                    contentDescription = "Profile icon",
                    tint = if (isPrivate) Color.Gray else Secondary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = Typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isPrivate) Color.Gray else Secondary
                )
                if (unviewed > 0) {
                    Text(
                        text = "$unviewed new recipe${if (unviewed > 1) "s" else ""}",
                        style = Typography.labelSmall,
                        color = Primary
                    )
                }
            }
            if (clickable) {
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = Color.Gray.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (onUnfollow != null) {
            OutlinedButton(
                onClick = onUnfollow,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.Gray),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.Gray.copy(alpha = 0.4f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Unfollow", style = Typography.labelSmall)
            }
        }
    }
}
