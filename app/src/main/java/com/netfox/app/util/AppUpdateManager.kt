package com.netfox.app.util

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AlertDialog
import com.google.firebase.firestore.FirebaseFirestore
import com.netfox.app.BuildConfig
import com.netfox.app.R

object AppUpdateManager {

    fun checkForUpdate(activity: Activity) {
        val db = FirebaseFirestore.getInstance()
        db.collection("app_config").document("netfox").get()
            .addOnSuccessListener { doc ->
                if (doc.exists()) {
                    val latestVersion = doc.getLong("latest_version_code") ?: 0
                    val forceUpdate = doc.getBoolean("force_update") ?: false
                    val updateUrl = doc.getString("update_url") ?: ""
                    val updateMessage = doc.getString("update_message") ?: "A new version is available."

                    val currentVersion = BuildConfig.VERSION_CODE

                    if (latestVersion > currentVersion) {
                        showUpdateDialog(activity, updateMessage, updateUrl, forceUpdate)
                    }
                }
            }
    }

    private fun showUpdateDialog(activity: Activity, message: String, url: String, force: Boolean) {
        val builder = AlertDialog.Builder(activity, R.style.Theme_NetFox)
            .setTitle("Update Available")
            .setMessage(message)
            .setCancelable(!force)
            .setPositiveButton("Update") { _, _ ->
                if (url.isNotEmpty()) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    activity.startActivity(intent)
                }
                if (force) activity.finish()
            }

        if (!force) {
            builder.setNegativeButton("Later", null)
        }

        builder.show()
    }
}
