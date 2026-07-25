package com.netfox.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.netfox.app.util.Constants
import java.util.UUID

object PrefsManager {

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE)

    fun getUserId(context: Context): String? =
        prefs(context).getString(Constants.PREF_USER_ID, null)

    fun saveUserId(context: Context, userId: String) {
        prefs(context).edit().putString(Constants.PREF_USER_ID, userId).apply()
    }

    fun getUserPlan(context: Context): String =
        prefs(context).getString(Constants.PREF_USER_PLAN, Constants.PLAN_GUEST) ?: Constants.PLAN_GUEST

    fun saveUserPlan(context: Context, plan: String) {
        prefs(context).edit().putString(Constants.PREF_USER_PLAN, plan).apply()
    }

    fun saveUserName(context: Context, name: String) {
        prefs(context).edit().putString(Constants.PREF_USER_NAME, name).apply()
    }

    fun getUserName(context: Context): String =
        prefs(context).getString(Constants.PREF_USER_NAME, "Guest") ?: "Guest"

    fun saveUserEmail(context: Context, email: String) {
        prefs(context).edit().putString(Constants.PREF_USER_EMAIL, email).apply()
    }

    fun getUserEmail(context: Context): String =
        prefs(context).getString(Constants.PREF_USER_EMAIL, "") ?: ""

    fun isLoggedIn(context: Context): Boolean =
        getUserId(context) != null

    fun saveExpiryDate(context: Context, expiry: String) {
        prefs(context).edit().putString(Constants.PREF_EXPIRY_DATE, expiry).apply()
    }

    fun getExpiryDate(context: Context): String =
        prefs(context).getString(Constants.PREF_EXPIRY_DATE, "") ?: ""

    fun isPremium(context: Context): Boolean {
        val plan = getUserPlan(context)
        if (plan != Constants.PLAN_PREMIUM) return false
        val expiry = getExpiryDate(context)
        if (expiry.isBlank()) return true
        return try {
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val expiryDate = sdf.parse(expiry)
            expiryDate != null && expiryDate.after(java.util.Date())
        } catch (_: Exception) {
            true
        }
    }

    fun getDeviceId(context: Context): String {
        val existing = prefs(context).getString(Constants.PREF_DEVICE_ID, null)
        if (existing != null) return existing
        val newId = UUID.randomUUID().toString()
        prefs(context).edit().putString(Constants.PREF_DEVICE_ID, newId).apply()
        return newId
    }

    fun logout(context: Context) {
        val deviceId = getDeviceId(context)
        prefs(context).edit().clear().apply()
        prefs(context).edit().putString(Constants.PREF_DEVICE_ID, deviceId).apply()
    }
}
