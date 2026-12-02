package com.example.recipefinder.database

import com.example.recipefinder.data.PublicProfile
import com.example.recipefinder.data.Recipe
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import java.util.concurrent.atomic.AtomicInteger

private val PUBLIC_ID_CHARS = ('A'..'Z') + ('0'..'9')
private fun generatePublicId() = (1..6).map { PUBLIC_ID_CHARS.random() }.joinToString("")

private fun docToProfile(uid: String, doc: com.google.firebase.firestore.DocumentSnapshot) = PublicProfile(
    uid = uid,
    displayName = doc.getString("displayName") ?: "",
    isPublic = doc.getBoolean("isPublic") ?: false,
    publicId = doc.getString("publicId")
)

private const val PROFILES = "PUBLIC_PROFILES"

/** Social state stored on USERS/{uid}: followed user ids and the recipe ids already viewed. */
data class SocialState(val follows: List<String>, val viewed: Set<Int>)

fun readPublicProfile(db: FirebaseFirestore, uid: String, onResult: (PublicProfile?) -> kotlin.Unit) {
    db.collection(PROFILES).document(uid).get()
        .addOnSuccessListener { doc ->
            if (doc.exists()) onResult(docToProfile(uid, doc)) else onResult(null)
        }
        .addOnFailureListener { onResult(null) }
}

fun readPublicProfiles(db: FirebaseFirestore, uids: Collection<String>, onResult: (Map<String, PublicProfile>) -> kotlin.Unit) {
    val distinct = uids.distinct()
    if (distinct.isEmpty()) { onResult(emptyMap()); return }
    val remaining = AtomicInteger(distinct.size)
    val result = java.util.concurrent.ConcurrentHashMap<String, PublicProfile>()
    distinct.forEach { uid ->
        readPublicProfile(db, uid) { profile ->
            if (profile != null) result[uid] = profile
            if (remaining.decrementAndGet() == 0) onResult(result.toMap())
        }
    }
}

/**
 * Creates/updates the public profile fields. When [isPublic] is true and no publicId exists yet,
 * generates and assigns one atomically before writing.
 */
fun writePublicProfile(
    db: FirebaseFirestore,
    uid: String,
    displayName: String? = null,
    isPublic: Boolean? = null,
    onResult: ((PublicProfile) -> Unit)? = null
) {
    val ref = db.collection(PROFILES).document(uid)
    if (isPublic == true) {
        // Read first so we only generate a publicId if one doesn't already exist
        ref.get().addOnSuccessListener { doc ->
            val data = HashMap<String, Any>()
            displayName?.let { data["displayName"] = it }
            data["isPublic"] = true
            if (doc.getString("publicId") == null) data["publicId"] = generatePublicId()
            ref.set(data, SetOptions.merge())
                .addOnSuccessListener {
                    android.util.Log.d("SocialDB", "writePublicProfile success uid=$uid")
                    ref.get().addOnSuccessListener { updated ->
                        onResult?.invoke(docToProfile(uid, updated))
                    }
                }
                .addOnFailureListener { android.util.Log.e("SocialDB", "writePublicProfile FAILED uid=$uid: ${it.message}") }
        }.addOnFailureListener { android.util.Log.e("SocialDB", "writePublicProfile read FAILED uid=$uid: ${it.message}") }
    } else {
        val data = HashMap<String, Any>()
        displayName?.let { data["displayName"] = it }
        isPublic?.let { data["isPublic"] = it }
        if (data.isEmpty()) return
        ref.set(data, SetOptions.merge())
            .addOnSuccessListener {
                android.util.Log.d("SocialDB", "writePublicProfile success uid=$uid")
                ref.get().addOnSuccessListener { updated ->
                    onResult?.invoke(docToProfile(uid, updated))
                }
            }
            .addOnFailureListener { android.util.Log.e("SocialDB", "writePublicProfile FAILED uid=$uid: ${it.message}") }
    }
}

/**
 * Creates a Private public-profile document for accounts that don't have one yet, then
 * calls [onResult] with the resolved profile so callers can update the ViewModel immediately.
 */
fun ensurePublicProfile(db: FirebaseFirestore, uid: String, displayName: String?, onResult: ((PublicProfile) -> Unit)? = null) {
    val ref = db.collection(PROFILES).document(uid)
    ref.get()
        .addOnSuccessListener { doc ->
            if (doc.exists()) {
                android.util.Log.d("SocialDB", "ensurePublicProfile: doc exists uid=$uid isPublic=${doc.getBoolean("isPublic")}")
                onResult?.invoke(docToProfile(uid, doc))
            } else {
                android.util.Log.d("SocialDB", "ensurePublicProfile: creating doc uid=$uid")
                val data = mapOf("displayName" to (displayName ?: ""), "isPublic" to false)
                ref.set(data, SetOptions.merge())
                    .addOnSuccessListener {
                        android.util.Log.d("SocialDB", "ensurePublicProfile: created doc uid=$uid")
                        onResult?.invoke(PublicProfile(uid = uid, displayName = displayName ?: "", isPublic = false))
                    }
                    .addOnFailureListener { android.util.Log.e("SocialDB", "ensurePublicProfile: create FAILED uid=$uid: ${it.message}") }
            }
        }
        .addOnFailureListener { android.util.Log.e("SocialDB", "ensurePublicProfile: get FAILED uid=$uid: ${it.message}") }
}

/** Public profiles whose name contains [query] (case-insensitive), or whose uid equals [query]. */
fun searchPublicProfiles(db: FirebaseFirestore, query: String, excludeUid: String?, onResult: (List<PublicProfile>) -> kotlin.Unit) {
    val q = query.trim()
    if (q.isEmpty()) { onResult(emptyList()); return }
    db.collection(PROFILES).whereEqualTo("isPublic", true).get()
        .addOnSuccessListener { snap ->
            val matches = snap.documents.mapNotNull { doc ->
                val name = doc.getString("displayName") ?: ""
                val publicId = doc.getString("publicId") ?: ""
                if (doc.id != excludeUid && (publicId == q || name.contains(q, ignoreCase = true)))
                    docToProfile(doc.id, doc) else null
            }
            onResult(matches)
        }
        .addOnFailureListener { onResult(emptyList()) }
}

fun readSocialState(db: FirebaseFirestore, uid: String, onResult: (SocialState) -> kotlin.Unit) {
    db.collection("USERS").document(uid).get()
        .addOnSuccessListener { doc ->
            val follows = (doc.get("follows") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val viewed = (doc.get("viewedRecipes") as? List<*>)?.mapNotNull { it?.toString()?.toIntOrNull() }?.toSet() ?: emptySet()
            onResult(SocialState(follows, viewed))
        }
        .addOnFailureListener {
            println("Error reading social state: ${it.message}")
            onResult(SocialState(emptyList(), emptySet()))
        }
}

/** Follows [targetUid]; their existing recipes ([existingRecipeIds]) are marked viewed so only later ones notify. */
fun followUser(db: FirebaseFirestore, uid: String, targetUid: String, existingRecipeIds: List<Int>) {
    val data = hashMapOf<String, Any>("follows" to FieldValue.arrayUnion(targetUid))
    if (existingRecipeIds.isNotEmpty())
        data["viewedRecipes"] = FieldValue.arrayUnion(*existingRecipeIds.map { it.toString() }.toTypedArray())
    db.collection("USERS").document(uid).set(data, SetOptions.merge())
        .addOnFailureListener { println("Error following user: ${it.message}") }
}

fun unfollowUser(db: FirebaseFirestore, uid: String, targetUid: String) {
    db.collection("USERS").document(uid)
        .set(mapOf("follows" to FieldValue.arrayRemove(targetUid)), SetOptions.merge())
        .addOnFailureListener { println("Error unfollowing user: ${it.message}") }
}

fun markRecipesViewed(db: FirebaseFirestore, uid: String, recipeIds: List<Int>) {
    if (recipeIds.isEmpty()) return
    db.collection("USERS").document(uid)
        .set(
            mapOf("viewedRecipes" to FieldValue.arrayUnion(*recipeIds.map { it.toString() }.toTypedArray())),
            SetOptions.merge()
        )
        .addOnFailureListener { println("Error marking recipes viewed: ${it.message}") }
}

/** Real-time listener on all recipes (drives new-recipe notifications). */
fun listenToRecipes(db: FirebaseFirestore, onChange: (List<Recipe>) -> kotlin.Unit): ListenerRegistration =
    db.collection("RECIPES").addSnapshotListener { snap, error ->
        if (error != null || snap == null) return@addSnapshotListener
        val recipes = snap.documents.mapNotNull { doc ->
            runCatching { doc.toObject(SafeRecipe::class.java)?.let { safeRecipeConverter(it) } }.getOrNull()
        }
        onChange(recipes)
    }
