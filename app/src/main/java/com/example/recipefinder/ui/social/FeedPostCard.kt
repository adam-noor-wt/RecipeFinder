package com.example.recipefinder.ui.social

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import com.example.recipefinder.ui.components.RatingBadge
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.recipefinder.database.FeedPost
import com.example.recipefinder.ui.theme.Primary
import com.example.recipefinder.ui.theme.Secondary
import com.example.recipefinder.ui.theme.Tertiary
import com.example.recipefinder.ui.theme.Typography
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private fun formatTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return ""
    val now = System.currentTimeMillis()
    val then = timestamp.toDate().time
    val diff = now - then
    return when {
        diff < TimeUnit.MINUTES.toMillis(1) -> "Just now"
        diff < TimeUnit.HOURS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toMinutes(diff)}m ago"
        diff < TimeUnit.DAYS.toMillis(1) -> "${TimeUnit.MILLISECONDS.toHours(diff)}h ago"
        diff < TimeUnit.DAYS.toMillis(7) -> "${TimeUnit.MILLISECONDS.toDays(diff)}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(then))
    }
}

/** Renders any [FeedPost] subtype. Add new `when` branches here as new post types are created. */
@Composable
fun FeedPostCard(
    post: FeedPost,
    onRecipeClick: ((Int) -> Unit)? = null,
    onAuthorClick: ((String) -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    when (post) {
        is FeedPost.NewRecipe -> NewRecipePostCard(post, onRecipeClick, onAuthorClick, onDismiss)
    }
}

@Composable
private fun NewRecipePostCard(
    post: FeedPost.NewRecipe,
    onRecipeClick: ((Int) -> Unit)?,
    onAuthorClick: ((String) -> Unit)?,
    onDismiss: (() -> Unit)?
) {
    if (onDismiss != null) {
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { it == SwipeToDismissBoxValue.EndToStart }
        )
        LaunchedEffect(dismissState.currentValue) {
            if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
                onDismiss()
            }
        }
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            enableDismissFromEndToStart = true,
            backgroundContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 4.dp)
                        .background(Color(0xFFEF5350), shape = RoundedCornerShape(12.dp))
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Dismiss", tint = Color.White)
                }
            },
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            PostContent(post, onRecipeClick, onAuthorClick)
        }
    } else {
        Box(modifier = Modifier.padding(vertical = 4.dp)) {
            PostContent(post, onRecipeClick, onAuthorClick)
        }
    }
}

@Composable
private fun PostContent(
    post: FeedPost.NewRecipe,
    onRecipeClick: ((Int) -> Unit)?,
    onAuthorClick: ((String) -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp))
            .background(Color.White, shape = RoundedCornerShape(12.dp))
            .clickable(enabled = onRecipeClick != null) { onRecipeClick?.invoke(post.recipeId) }
    ) {
        // Author row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = onAuthorClick != null) { onAuthorClick?.invoke(post.authorUid) }
            ) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Tertiary.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountCircle,
                        contentDescription = null,
                        tint = Secondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = post.authorName.ifBlank { "Anonymous" },
                        style = Typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Secondary
                    )
                    Text(
                        text = "added a new recipe",
                        style = Typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = Color.Gray,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = formatTimestamp(post.createdAt),
                    style = Typography.labelSmall,
                    color = Color.Gray
                )
            }
        }

        // Recipe image
        AsyncImage(
                model = post.imageUrl.ifBlank { com.example.recipefinder.R.drawable.alfredo },
                contentDescription = post.recipeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
        )

        // Recipe details
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = post.recipeTitle,
                style = Typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Secondary
            )
            if (post.prepTime > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${post.prepTime} min",
                        style = Typography.labelSmall,
                        color = Primary
                    )
                }
            }
            RatingBadge(
                avgRating = post.avgRating,
                ratingCount = post.ratingCount,
                tint = Color(0xFFFFD700),
                textColor = Secondary,
                textStyle = Typography.labelSmall,
            )
            if (post.recipeDescription.isNotBlank()) {
                Text(
                    text = post.recipeDescription,
                    style = Typography.bodySmall,
                    color = Color.Gray,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}
