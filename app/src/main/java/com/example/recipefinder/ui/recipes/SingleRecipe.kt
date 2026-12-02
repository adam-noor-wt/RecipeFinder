package com.example.recipefinder.ui.recipes

import android.annotation.SuppressLint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import coil.compose.AsyncImage
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import com.example.recipefinder.database.fetchRatings
import com.example.recipefinder.database.submitRating
import com.example.recipefinder.ui.components.RatingBadge
import com.example.recipefinder.ui.components.RatingStars
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.withLink
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.example.recipefinder.data.Ingredient
import com.example.recipefinder.data.Recipe
import com.example.recipefinder.data.RecipeViewModel
import com.example.recipefinder.data.Step
import com.example.recipefinder.data.Tag
import com.example.recipefinder.data.Unit
import com.example.recipefinder.data.fractionString
import com.example.recipefinder.database.updateSavedRecipesInDatabase
import com.example.recipefinder.database.removeRecipeFromAllFolders
import com.example.recipefinder.recipeViewModel
import com.example.recipefinder.ui.theme.Primary
import com.example.recipefinder.ui.theme.RecipeFinderTheme
import com.example.recipefinder.ui.theme.Secondary
import com.example.recipefinder.ui.theme.Typography
import com.google.firebase.auth.ktx.auth
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase

/** What the Creator section shows. [onClick] is null for non-clickable creators (anonymous / private). */
data class CreatorInfo(val name: String, val onClick: (() -> kotlin.Unit)? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RatingModal(
    recipe: Recipe,
    onDismiss: () -> kotlin.Unit,
) {
    val db = Firebase.firestore
    val uid = Firebase.auth.currentUser?.uid
    var myRating by remember { mutableStateOf(0) }
    var submitted by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    LaunchedEffect(recipe.id) {
        if (uid != null) {
            fetchRatings(db, recipe.id) { _, _, mine ->
                if (mine != null) myRating = mine
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Primary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (myRating > 0) "Update your rating" else "Rate this recipe",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )
            Text(
                text = recipe.title,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(5) { i ->
                    val starIndex = i + 1
                    Icon(
                        imageVector = if (starIndex <= myRating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "$starIndex stars",
                        tint = Color(0xFFFFD700),
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { myRating = starIndex }
                    )
                }
            }
            if (myRating > 0) {
                val label = listOf("", "Poor", "Fair", "Good", "Great", "Excellent")[myRating]
                Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            }
            Button(
                enabled = myRating > 0,
                onClick = {
                    if (uid != null) {
                        submitRating(db, recipe.id, uid, myRating)
                        submitted = true
                        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                    }
                },
                colors = ButtonColors(
                    containerColor = Secondary,
                    contentColor = Color.White,
                    disabledContainerColor = Color.Gray,
                    disabledContentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when {
                        submitted -> "Submitted!"
                        myRating > 0 -> "Submit Rating"
                        else -> "Select a rating"
                    }
                )
            }
        }
    }
}

@Composable
private fun CreatorSection(creator: CreatorInfo) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 16.dp, bottom = 4.dp)
            .clickable(enabled = creator.onClick != null) { creator.onClick?.invoke() }
    ) {
        Icon(
            imageVector = Icons.Filled.AccountCircle,
            contentDescription = "Creator profile icon",
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = creator.name,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SingleRecipeScreen(
    recipe: Recipe,
    model: RecipeViewModel,
    saveable: Boolean = true,
    onEditClick: (Recipe) -> kotlin.Unit = {},
    creator: CreatorInfo? = null
) {
    val favoritedRecipes = recipeViewModel.savedRecipes.collectAsState()
    var showRatingModal by remember { mutableStateOf(false) }
    var liveAvg by remember { mutableStateOf(recipe.avgRating) }
    var liveCount by remember { mutableStateOf(recipe.ratingCount) }

    if (saveable) {
        LaunchedEffect(recipe.id) {
            fetchRatings(Firebase.firestore, recipe.id) { avg, count, _ ->
                liveAvg = avg; liveCount = count
            }
        }
    }

    // Scroll state for unified container
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    // Measured height of the header in pixels — drives collapse threshold
    val headerHeightPxState = remember { mutableStateOf(400f) }

    // Derived collapse progress (0f = expanded, 1f = collapsed)
    val collapseProgress by remember {
        derivedStateOf {
            (scrollState.value.toFloat() / headerHeightPxState.value).coerceIn(0f, 1f)
        }
    }

    // Boolean for fully collapsed state
    val isCollapsed by remember {
        derivedStateOf {
            scrollState.value >= headerHeightPxState.value.toInt()
        }
    }

        Box(
            modifier = Modifier.fillMaxSize()
            ){
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPxState.value = it.height.toFloat() }
                        .graphicsLayer {
                            // Slide header up as user scrolls
                            translationY = -(scrollState.value.toFloat().coerceAtMost(headerHeightPxState.value))
                            // Fade out header content
                            alpha = 1f - collapseProgress
                        }
                ) {
                // Background image stretches to fill whatever height the content needs
                AsyncImage(
                    model = recipe.imageUrl.ifEmpty { com.example.recipefinder.R.drawable.alfredo },
                    contentDescription = null,
                    modifier = Modifier
                        .matchParentSize()
                        .background(Primary),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    alpha = 0.3f
                )
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val recipeTitle: String = recipe.title
                    Row {
                        Column(
                            modifier = Modifier.fillMaxWidth(.60f)
                        ) {
                            val showPopup = remember { mutableStateOf(false) }

                            Box {
                                Text(
                                    text = recipeTitle,
                                    modifier = Modifier
                                        .padding(16.dp, top = 16.dp)
                                        .clickable { showPopup.value = true },
                                    color = Color.White,
                                    style = Typography.headlineMedium
                                )
                                if (showPopup.value) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { showPopup.value = false },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(Color.White, shape = RoundedCornerShape(8.dp))
                                                .padding(16.dp)
                                        ) {
                                            Text(
                                                text = recipeTitle,
                                                color = Primary,
                                                style = Typography.titleMedium,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                            if (creator != null) CreatorSection(creator)
                            Text(
                                text = "Cook Time: ${recipe.preparationTime} minutes",
                                modifier = Modifier.padding(start = 16.dp),
                                color = Color.White,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                Spacer(modifier = Modifier.width(16.dp))
                                Row() {
                                    if (saveable) {
                                        if (favoritedRecipes.value.contains(recipe)) {
                                            Button(
                                                onClick = {
                                                    model.setSavedRecipes(favoritedRecipes.value.filter { it.id != recipe.id })
                                                    updateSavedRecipesInDatabase(
                                                        Firebase.firestore,
                                                        Firebase.auth.currentUser?.uid ?: "",
                                                        favoritedRecipes.value.filter { it.id != recipe.id })
                                                    removeRecipeFromAllFolders(model, Firebase.firestore, Firebase.auth.currentUser?.uid, recipe.id)
                                                },
                                                colors = ButtonColors(
                                                    containerColor = Color(0xFFFFD700),
                                                    contentColor = Color(0xFFFFD700),
                                                    disabledContentColor = Color.Gray,
                                                    disabledContainerColor = Color.DarkGray
                                                ),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.width(100.dp)
                                            ) {
                                                Text(
                                                    text = "Saved",
                                                    color = Color.White,
                                                    style = Typography.bodyLarge.copy(letterSpacing = 2.sp)
                                                )
                                            }
                                        } else {
                                            Button(
                                                onClick = {
                                                    model.setSavedRecipes(favoritedRecipes.value + recipe)
                                                    updateSavedRecipesInDatabase(
                                                        Firebase.firestore,
                                                        Firebase.auth.currentUser?.uid ?: "",
                                                        favoritedRecipes.value + recipe
                                                    )
                                                },
                                                colors = ButtonColors(
                                                    containerColor = Color.White,
                                                    contentColor = Color.White,
                                                    disabledContentColor = Color.Gray,
                                                    disabledContainerColor = Color.DarkGray
                                                ),
                                                shape = RoundedCornerShape(4.dp),
                                                modifier = Modifier.width(100.dp)
                                            ) {
                                                Text(
                                                    text = "Save",
                                                    color = Color(0xFFFFD700),
                                                    style = Typography.bodyLarge.copy(letterSpacing = 2.sp)
                                                )
                                            }
                                        }
                                    }
                                    if (recipe.owner != "Anonymous" && recipe.owner ==  Firebase.auth.currentUser?.uid)
                                    {
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Button(
                                            onClick = {
                                                onEditClick(recipe)
                                            },
                                            colors = ButtonColors(
                                                containerColor = Secondary,
                                                contentColor = Color.White,
                                                disabledContentColor = Color.Gray,
                                                disabledContainerColor = Color.DarkGray
                                            ),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier.width(100.dp)
                                        ) {
                                            Text(
                                                text = "Edit",
                                                color = Color.White,
                                                style = Typography.bodyLarge.copy(letterSpacing = 2.sp)
                                            )
                                        }
                                    }
                                }
                            }



                        }

                        AsyncImage(
                            model = recipe.imageUrl.ifEmpty { com.example.recipefinder.R.drawable.alfredo },
                            contentDescription = "Recipe Image",
                            modifier = Modifier.size(150.dp).padding(top = 14.dp, end = 8.dp),
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                        Spacer(
                            modifier = Modifier.fillMaxWidth(.1f)
                        )
                    }
                    Text(
                        text = recipe.description,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 16.dp).fillMaxWidth(),
                        color = Color.White,
                        style = Typography.bodyLarge,
                    )
                    if (recipe.importedFromUrl.isNotBlank()) {
                        val annotated = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.7f))) {
                                append("Imported from link: ")
                            }
                            withLink(
                                LinkAnnotation.Url(
                                    url = recipe.importedFromUrl,
                                    styles = androidx.compose.ui.text.TextLinkStyles(
                                        style = SpanStyle(
                                            color = Color.White.copy(alpha = 0.85f),
                                            textDecoration = TextDecoration.Underline,
                                        )
                                    )
                                )
                            ) {
                                append(recipe.importedFromUrl)
                            }
                        }
                        Text(
                            text = annotated,
                            style = Typography.bodySmall,
                            modifier = Modifier
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                                .fillMaxWidth(),
                        )
                    }
                    if (saveable) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                        ) {
                            RatingStars(rating = liveAvg, starSize = 18.dp)
                            if (liveCount > 0) {
                                Text(
                                    text = "($liveCount)",
                                    color = Color.White.copy(alpha = 0.8f),
                                    style = Typography.bodySmall,
                                )
                            } else {
                                Text("No ratings yet", color = Color.White.copy(alpha = 0.6f), style = Typography.bodySmall)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .padding(start = 16.dp, top = 8.dp, end = 16.dp)
                    ) {
                        Tag.sortedByPriority(recipe.tags).forEachIndexed { index, tag ->
                            Text(
                                text = tag.displayName,
                                color = Primary,
                                style = Typography.labelMedium,
                                modifier = Modifier
                                    .background(
                                        color = Color.White,
                                        shape = RoundedCornerShape(
                                            8.dp
                                        )
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                            if (index != recipe.tags.lastIndex) {
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                }
                Column (
                    modifier = Modifier
                ) {
                    // Ingredients
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                            .background(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = Secondary,
                                shape = RoundedCornerShape(8.dp)
                            )
                    ) {
                        recipe.ingredients.forEachIndexed { index, ingredient ->
                            if (index > 0) {
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    thickness = 0.5.dp,
                                    color = Secondary.copy(alpha = 0.4f)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = "\u2022", // Bullet point
                                    color = Secondary,
                                    modifier = Modifier.padding(end = 8.dp)
                                )
                                Text(
                                    text = androidx.compose.ui.text.buildAnnotatedString {
                                        append("${ingredient.quantity.fractionString()} ${ingredient.unit.toString().lowercase()} ")
                                        pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold))
                                        append(ingredient.name)
                                        pop()
                                        if (ingredient.note.isNotBlank()) {
                                            append(" ")
                                            pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.Gray, fontStyle = FontStyle.Italic))
                                            append(ingredient.note)
                                            pop()
                                        }
                                    },
                                    color = Color.Black,
                                    style = Typography.bodyLarge,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    // Steps
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth()
                            .background(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(8.dp)
                            )

                    ) {
                        recipe.steps.forEach { step ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .border(1.dp, Secondary.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Step ${step.index}: ${step.title}",
                                    modifier = Modifier.fillMaxWidth(),
                                    style = Typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = step.description,
                                    modifier = Modifier.fillMaxWidth(),
                                    style = Typography.bodyLarge.copy(fontWeight = FontWeight.Normal, lineHeight = 24.sp)
                                )
                            }
                        }
                        // Clearance so the FAB never covers the last step
                        Spacer(modifier = Modifier.height(if (saveable) 16.dp else 88.dp))
                    }

                    if (saveable && Firebase.auth.currentUser != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 88.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            OutlinedButton(
                                onClick = { showRatingModal = true },
                                colors = ButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Secondary,
                                    disabledContainerColor = Color.Transparent,
                                    disabledContentColor = Color.Gray,
                                ),
                                border = BorderStroke(1.dp, Secondary),
                            ) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rate this recipe")
                            }
                        }
                    }
                }

            }

            if (showRatingModal) {
                RatingModal(recipe = recipe, onDismiss = {
                    showRatingModal = false
                    fetchRatings(Firebase.firestore, recipe.id) { avg, count, _ ->
                        liveAvg = avg; liveCount = count
                    }
                    kotlin.Unit
                })
            }

            // Overlay collapsed bar at top
            CollapsedHeaderBar(
                recipe = recipe,
                isVisible = isCollapsed,
                onExpand = {
                    val job = coroutineScope.launch {
                        scrollState.animateScrollTo(
                            value = 0,
                            animationSpec = tween(
                                durationMillis = 300,
                                easing = FastOutSlowInEasing
                            )
                        )
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }

}

@Composable
private fun CollapsedHeaderBar(
    recipe: Recipe,
    isVisible: Boolean,
    onExpand: () -> kotlin.Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = isVisible,
        enter = fadeIn(animationSpec = tween(200)) + expandVertically(),
        exit = fadeOut(animationSpec = tween(200)) + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable { onExpand() },
            color = Primary,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = recipe.title,
                    color = Color.White,
                    style = Typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expand header",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview(showBackground = true)
@Composable
fun SingleRecipeScreenPreview() {
    val example = Recipe(1, "Example Recipe 1", "Description of Example Recipe 1", 40, tags = listOf(Tag.SOUP, Tag.LUNCH, Tag.PASTA, Tag.DAIRY_FREE, Tag.TOFU, Tag.GLUTEN_FREE), ingredients = listOf(
        Ingredient(1, "Ingredient 1", 2.0, Unit.CUP, note = "Example note for ingredient 1"),
        Ingredient(2, "Ingredient 2", 1.0, Unit.TABLESPOON),
        Ingredient(3, "Ingredient 3", 3.0, Unit.TEASPOON)
    ), steps = listOf(
        Step(1, "This would be step 1", "This is the first step of the recipe. This is long winded to show that it can handle much longer descriptions."),
        Step(2, "This would be step 2", "This is the second step of the recipe. It can also be long. For example, you might need to explain how to prepare the ingredients or how to cook them."),
        Step(3, "Step 3", "This is the third step of the recipe. It can also be long. For example, you might need to explain how to prepare the ingredients or how to cook them.")
    ))
    RecipeFinderTheme {
        SingleRecipeScreen(example, RecipeViewModel())
    }

}