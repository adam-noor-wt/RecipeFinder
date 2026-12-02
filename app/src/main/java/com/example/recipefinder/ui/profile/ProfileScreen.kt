package com.example.recipefinder.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.recipefinder.data.Recipe
import com.example.recipefinder.ui.settings.SettingsScreen
import com.example.recipefinder.ui.theme.Secondary
import com.example.recipefinder.ui.theme.Typography

/** Read-only version of the Settings page for another user. [onToggleFollow] is null when following isn't allowed. */
@Composable
fun ProfileScreen(
    uid: String,
    displayName: String,
    recipes: List<Recipe>,
    isFollowing: Boolean,
    onToggleFollow: (() -> Unit)?,
    onRecipeClick: (Recipe) -> Unit
) {
    SettingsScreen(
        displayName = displayName,
        onEditDisplayName = {},
        signOut = {},
        recipes = recipes,
        onRecipeClick = onRecipeClick,
        savedRecipes = emptyList(),
        readOnly = true,
        uid = uid,
        headerExtra = {
            if (onToggleFollow != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 0.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp))
                            .background(
                                if (isFollowing) Color.White else Secondary,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onToggleFollow() }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Filled.PersonRemove else Icons.Filled.PersonAdd,
                            contentDescription = if (isFollowing) "Unfollow" else "Follow",
                            tint = if (isFollowing) Secondary else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isFollowing) "Following" else "Follow",
                            style = Typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isFollowing) Secondary else Color.White,
                        )
                    }
                }
            }
        }
    )
}
