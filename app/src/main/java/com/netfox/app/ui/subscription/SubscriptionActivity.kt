package com.netfox.app.ui.subscription

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.netfox.app.databinding.ActivitySubscriptionBinding
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class SubscriptionActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySubscriptionBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySubscriptionBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnSubscribe.setOnClickListener {
            // Future: integrate payment gateway
            // For now just show message
            binding.tvStatus.text = "Contact admin to upgrade your plan."
        }

        binding.btnBack.setOnClickListener { finish() }
    }
}
