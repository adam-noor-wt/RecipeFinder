package com.example.recipefinder.database

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

private const val FEED = "FEED"

/** All feed post types. Add new subtypes here as the feed grows. */
sealed class FeedPost {
    abstract val id: String
    abstract val authorUid: String
    abstract val authorName: String
    abstract val createdAt: Timestamp?

    data class NewRecipe(
        override val id: String,
        override val authorUid: String,
        override val authorName: String,
        override val createdAt: Timestamp?,
        val recipeId: Int,
        val recipeTitle: String,
        val recipeDescription: String,
        val prepTime: Int,
        val imageUrl: String,
        val avgRating: Double = 0.0,
        val ratingCount: Int = 0,
    ) : FeedPost()
}

/** Writes a new-recipe feed event. Called after a recipe is successfully saved. */
fun writeFeedNewRecipe(
    db: FirebaseFirestore,
    authorUid: String,
    authorName: String,
    recipeId: Int,
    recipeTitle: String,
    recipeDescription: String,
    prepTime: Int,
    imageUrl: String
) {
    val docId = "${authorUid}_${recipeId}"
    val data = hashMapOf(
        "type" to "new_recipe",
        "authorUid" to authorUid,
        "authorName" to authorName,
        "recipeId" to recipeId,
        "recipeTitle" to recipeTitle,
        "recipeDescription" to recipeDescription,
        "prepTime" to prepTime,
        "imageUrl" to imageUrl,
        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
    )
    db.collection(FEED).document(docId).set(data)
        .addOnFailureListener { android.util.Log.e("FeedDB", "writeFeedNewRecipe FAILED: ${it.message}") }
}

/** Permanently dismisses a feed post for the current user by recording its ID in USERS/{uid}. */
fun dismissFeedPost(db: FirebaseFirestore, uid: String, postId: String) {
    db.collection("USERS").document(uid)
        .set(mapOf("dismissedPosts" to com.google.firebase.firestore.FieldValue.arrayUnion(postId)),
            com.google.firebase.firestore.SetOptions.merge())
        .addOnFailureListener { android.util.Log.e("FeedDB", "dismissFeedPost FAILED: ${it.message}") }
}

/** Reads the set of post IDs the user has dismissed. */
fun readDismissedPosts(db: FirebaseFirestore, uid: String, onResult: (Set<String>) -> kotlin.Unit) {
    db.collection("USERS").document(uid).get()
        .addOnSuccessListener { doc ->
            val dismissed = (doc.get("dismissedPosts") as? List<*>)?.mapNotNull { it as? String }?.toSet() ?: emptySet()
            onResult(dismissed)
        }
        .addOnFailureListener { onResult(emptySet()) }
}

private fun docToFeedPost(doc: com.google.firebase.firestore.DocumentSnapshot): FeedPost? {
    return when (doc.getString("type")) {
        "new_recipe" -> FeedPost.NewRecipe(
            id = doc.id,
            authorUid = doc.getString("authorUid") ?: "",
            authorName = doc.getString("authorName") ?: "",
            createdAt = doc.getTimestamp("createdAt"),
            recipeId = (doc.getLong("recipeId") ?: 0L).toInt(),
            recipeTitle = doc.getString("recipeTitle") ?: "",
            recipeDescription = doc.getString("recipeDescription") ?: "",
            prepTime = (doc.getLong("prepTime") ?: 0L).toInt(),
            imageUrl = doc.getString("imageUrl") ?: ""
        )
        else -> null
    }
}

/**
 * Real-time listener for feed posts authored by any uid in [followedUids], newest first.
 * Calls [onChange] whenever the feed changes. Returns a [ListenerRegistration] to cancel it.
 */
fun listenToFeed(
    db: FirebaseFirestore,
    followedUids: List<String>,
    onChange: (List<FeedPost>) -> Unit
): List<ListenerRegistration> {
    if (followedUids.isEmpty()) { onChange(emptyList()); return emptyList() }
    // Firestore whereIn supports up to 30 values; chunk if needed
    val chunks = followedUids.distinct().chunked(30)
    // Each chunk maintains its own snapshot; merge all into one sorted list
    val chunkResults = Array<List<FeedPost>>(chunks.size) { emptyList() }
    val registrations = mutableListOf<ListenerRegistration>()
    chunks.forEachIndexed { i, chunk ->
        val reg = db.collection(FEED)
            .whereIn("authorUid", chunk)
            .addSnapshotListener { snap, error ->
                if (error != null) {
                    android.util.Log.e("FeedDB", "listenToFeed FAILED: ${error.message}")
                    return@addSnapshotListener
                }
                chunkResults[i] = snap?.documents?.mapNotNull { docToFeedPost(it) } ?: emptyList()
                onChange(chunkResults.flatMap { it }.sortedByDescending { it.createdAt?.seconds ?: 0L })
            }
        registrations.add(reg)
    }
    return registrations
}
