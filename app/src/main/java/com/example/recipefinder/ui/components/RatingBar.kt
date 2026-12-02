package com.example.recipefinder.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val StarColor = Color(0xFFFFD700)

/** Display-only star bar. Supports half-stars via Canvas clip. */
@Composable
fun RatingStars(
    rating: Double,
    maxStars: Int = 5,
    starSize: Dp = 20.dp,
    tint: Color = StarColor,
) {
    Row {
        repeat(maxStars) { i ->
            val fill = (rating - i).coerceIn(0.0, 1.0)
            if (fill >= 0.75) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = tint, modifier = Modifier.size(starSize))
            } else if (fill >= 0.25) {
                Box(modifier = Modifier.size(starSize)) {
                    Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = tint, modifier = Modifier.size(starSize))
                    Icon(Icons.Filled.Star, contentDescription = null, tint = tint, modifier = Modifier.size(starSize))
                    // Mask the right half with white to simulate a half-star
                    Canvas(modifier = Modifier.size(starSize)) {
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(size.width / 2, 0f),
                            size = Size(size.width / 2, size.height)
                        )
                    }
                }
            } else {
                Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = tint, modifier = Modifier.size(starSize))
            }
        }
    }
}

/** Compact inline badge: ★ 4.6  or  ★ — when no ratings. */
@Composable
fun RatingBadge(
    avgRating: Double,
    ratingCount: Int,
    tint: Color = StarColor,
    textColor: Color = Color.White,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelSmall,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = tint, modifier = Modifier.size(12.dp))
        if (ratingCount == 0) {
            Text(" —", color = textColor, style = textStyle)
        } else {
            Text(" ${"%.1f".format(avgRating)}", color = textColor, style = textStyle)
        }
    }
}
