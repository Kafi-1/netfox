package com.netfox.app.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.netfox.app.R
import com.netfox.app.data.ultimate.ApiConfigManager
import com.netfox.app.data.ultimate.ApiRouteMode

class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ultimate_settings)

        val switchEnabled = findViewById<Switch>(R.id.switchUltimateEnabled)
        val spinnerRoute = findViewById<Spinner>(R.id.spinnerRouteMode)
        val etBaseUrl = findViewById<EditText>(R.id.etBaseUrl)
        val etLanguage = findViewById<EditText>(R.id.etLanguage)
        val etAuthToken = findViewById<EditText>(R.id.etAuthToken)
        val etCookie = findViewById<EditText>(R.id.etCookie)
        val etReferer = findViewById<EditText>(R.id.etReferer)
        val switchStaging = findViewById<Switch>(R.id.switchForceStaging)
        val btnSave = findViewById<Button>(R.id.btnSaveSettings)
        val btnBack = findViewById<View>(R.id.btnSettingsBack)

        val modes = ApiRouteMode.values()
        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            modes.map { it.name }
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerRoute.adapter = adapter

        val config = ApiConfigManager.getConfig(this)
        switchEnabled.isChecked = ApiConfigManager.isUltimateEnabled(this)
        spinnerRoute.setSelection(modes.indexOf(config.routeMode).coerceAtLeast(0))
        etBaseUrl.setText(config.baseUrl)
        etLanguage.setText(config.language)
        etAuthToken.setText(config.authToken)
        etCookie.setText(config.cookieHeader)
        etReferer.setText(config.referer)
        switchStaging.isChecked = config.forceStaging

        btnBack.setOnClickListener { finish() }

        btnSave.setOnClickListener {
            val position = spinnerRoute.selectedItemPosition.coerceIn(0, modes.size - 1)
            val updated = config.copy(
                baseUrl = etBaseUrl.text.toString().trim(),
                routeMode = modes[position],
                language = etLanguage.text.toString().trim().ifEmpty { "en" },
                authToken = etAuthToken.text.toString().trim(),
                cookieHeader = etCookie.text.toString().trim(),
                referer = etReferer.text.toString().trim(),
                forceStaging = switchStaging.isChecked
            )
            ApiConfigManager.setUltimateEnabled(this, switchEnabled.isChecked)
            ApiConfigManager.saveConfig(this, updated)
            Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
