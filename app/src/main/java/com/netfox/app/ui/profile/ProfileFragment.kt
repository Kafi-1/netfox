package com.netfox.app.ui.profile

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.netfox.app.R
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.repository.AuthRepository
import com.netfox.app.data.repository.AuthResult
import com.netfox.app.databinding.FragmentProfileBinding
import com.netfox.app.ui.pages.InfoPageActivity
import com.netfox.app.ui.settings.SettingsActivity
import com.netfox.app.ui.subscription.SubscriptionActivity
import com.netfox.app.util.Constants
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        updateUI()

        binding.btnLogin.setOnClickListener { attemptLogin() }
        binding.btnLogout.setOnClickListener { logout() }
        binding.btnUpgrade.setOnClickListener {
            startActivity(Intent(requireContext(), SubscriptionActivity::class.java))
        }

        // Info pages
        binding.btnPrivacy.setOnClickListener {
            openInfoPage(InfoPageActivity.PAGE_PRIVACY)
        }
        binding.btnSupport.setOnClickListener {
            openInfoPage(InfoPageActivity.PAGE_SUPPORT)
        }
        binding.btnPayment.setOnClickListener {
            openInfoPage(InfoPageActivity.PAGE_PAYMENT)
        }

        // UltimateStream source settings
        binding.btnUltimateSettings.setOnClickListener {
            startActivity(Intent(requireContext(), SettingsActivity::class.java))
        }

        // Share App
        binding.btnShareApp.setOnClickListener {
            shareApp()
        }
    }

    private fun shareApp() {
        val shareText = "Download NetFox - Watch movies & series for free!\nhttps://github.com/Kafi-1/netfox/releases"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "NetFox App")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, "Share NetFox via"))
    }

    private fun openInfoPage(pageId: String) {
        val intent = Intent(requireContext(), InfoPageActivity::class.java).apply {
            putExtra(InfoPageActivity.EXTRA_PAGE_ID, pageId)
        }
        startActivity(intent)
    }

    private fun updateUI() {
        val isLoggedIn = PrefsManager.isLoggedIn(requireContext())

        if (isLoggedIn) {
            binding.layoutLogin.visibility = View.GONE
            binding.layoutLoggedIn.visibility = View.VISIBLE
            binding.tvUserName.text = PrefsManager.getUserName(requireContext())
            binding.tvEmail.text = PrefsManager.getUserEmail(requireContext())
            binding.tvPlan.text = if (PrefsManager.isPremium(requireContext()))
                getString(R.string.plan_premium) else getString(R.string.plan_free)
            binding.btnUpgrade.visibility = if (PrefsManager.isPremium(requireContext())) View.GONE else View.VISIBLE
        } else {
            binding.layoutLogin.visibility = View.VISIBLE
            binding.layoutLoggedIn.visibility = View.GONE
            binding.tvGuestInfo.text = "Sign in to unlock premium features"
        }
    }

    private fun attemptLogin() {
        val email = binding.etEmail.text.toString().trim()
        val pin = binding.etPin.text.toString().trim()

        if (email.isEmpty()) {
            binding.tvLoginError.text = getString(R.string.error_empty_email)
            binding.tvLoginError.visibility = View.VISIBLE
            return
        }
        if (pin.isEmpty()) {
            binding.tvLoginError.text = getString(R.string.error_empty_pin)
            binding.tvLoginError.visibility = View.VISIBLE
            return
        }

        binding.btnLogin.isEnabled = false
        binding.tvLoginError.visibility = View.GONE

        val deviceId = PrefsManager.getDeviceId(requireContext())

        lifecycleScope.launch {
            when (val result = authRepository.login(email, pin, deviceId)) {
                is AuthResult.Success -> {
                    PrefsManager.saveUserId(requireContext(), result.userId)
                    PrefsManager.saveUserPlan(requireContext(), result.user.plan)
                    PrefsManager.saveUserName(requireContext(), result.user.name)
                    PrefsManager.saveUserEmail(requireContext(), result.user.email)
                    PrefsManager.saveExpiryDate(requireContext(), result.user.expiryDate)
                    Toast.makeText(requireContext(), "Welcome, ${result.user.name}!", Toast.LENGTH_SHORT).show()
                    updateUI()
                    // Notify HomeActivity to refresh content with new plan
                    activity?.recreate()
                }
                is AuthResult.InvalidCredentials -> {
                    binding.tvLoginError.text = getString(R.string.error_invalid_credentials)
                    binding.tvLoginError.visibility = View.VISIBLE
                }
                is AuthResult.DeviceLimitReached -> {
                    binding.tvLoginError.text = getString(R.string.error_device_limit)
                    binding.tvLoginError.visibility = View.VISIBLE
                }
                is AuthResult.Error -> {
                    binding.tvLoginError.text = result.message
                    binding.tvLoginError.visibility = View.VISIBLE
                }
            }
            binding.btnLogin.isEnabled = true
        }
    }

    private fun logout() {
        PrefsManager.logout(requireContext())
        Toast.makeText(requireContext(), "Signed out", Toast.LENGTH_SHORT).show()
        updateUI()
        activity?.recreate()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
