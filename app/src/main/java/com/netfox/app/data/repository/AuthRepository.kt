package com.netfox.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.netfox.app.data.model.User
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor() {

    private val db = FirebaseFirestore.getInstance()
    private val usersCol = db.collection("users")

    suspend fun login(email: String, pin: String, deviceId: String): AuthResult {
        return try {
            val snap = usersCol
                .whereEqualTo("email", email)
                .whereEqualTo("pin", pin)
                .get()
                .await()

            if (snap.isEmpty) return AuthResult.InvalidCredentials

            val doc = snap.documents[0]
            val data = doc.data ?: return AuthResult.InvalidCredentials

            @Suppress("UNCHECKED_CAST")
            val deviceIds = (data["deviceIds"] as? List<String>) ?: emptyList()
            val limit = (data["device_limit"] as? Long)?.toInt() ?: 2

            if (!deviceIds.contains(deviceId)) {
                if (deviceIds.size >= limit) {
                    return AuthResult.DeviceLimitReached
                }
                doc.reference.update("deviceIds", FieldValue.arrayUnion(deviceId)).await()
            }

            // Ensure netfox is in apps list
            @Suppress("UNCHECKED_CAST")
            val apps = (data["apps"] as? List<String>) ?: emptyList()
            if (!apps.contains("netfox")) {
                doc.reference.update("apps", FieldValue.arrayUnion("netfox")).await()
            }

            val user = User(
                id = doc.id,
                name = data["name"] as? String ?: "",
                email = data["email"] as? String ?: "",
                pin = data["pin"] as? String ?: "",
                plan = data["plan"] as? String ?: "free",
                expiryDate = data["expiry_date"] as? String ?: "",
                deviceIds = deviceIds,
                deviceLimit = limit,
                favorites = (data["favorites"] as? List<String>) ?: emptyList(),
                apps = apps + "netfox"
            )

            AuthResult.Success(doc.id, user)
        } catch (e: Exception) {
            AuthResult.Error(e.message ?: "Unknown error")
        }
    }

    suspend fun getUser(userId: String): User? {
        return try {
            val doc = usersCol.document(userId).get().await()
            val data = doc.data ?: return null
            User(
                id = doc.id,
                name = data["name"] as? String ?: "",
                email = data["email"] as? String ?: "",
                plan = data["plan"] as? String ?: "free",
                expiryDate = data["expiry_date"] as? String ?: "",
                favorites = (data["favorites"] as? List<String>) ?: emptyList()
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun addFavorite(userId: String, contentId: String) {
        try {
            usersCol.document(userId).update("favorites", FieldValue.arrayUnion(contentId)).await()
        } catch (_: Exception) {}
    }

    suspend fun removeFavorite(userId: String, contentId: String) {
        try {
            usersCol.document(userId).update("favorites", FieldValue.arrayRemove(contentId)).await()
        } catch (_: Exception) {}
    }
}

sealed class AuthResult {
    data class Success(val userId: String, val user: User) : AuthResult()
    data object InvalidCredentials : AuthResult()
    data object DeviceLimitReached : AuthResult()
    data class Error(val message: String) : AuthResult()
}
