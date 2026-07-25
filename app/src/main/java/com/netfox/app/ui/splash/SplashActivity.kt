package com.netfox.app.ui.splash

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.netfox.app.R
import com.netfox.app.data.local.PrefsManager
import com.netfox.app.data.repository.AuthRepository
import com.netfox.app.ui.home.HomeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SplashActivity : AppCompatActivity() {

    @Inject
    lateinit var authRepository: AuthRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val tvLogo = findViewById<View>(R.id.tvLogo)
        val loadingDots = findViewById<View>(R.id.loadingDots)
        val dot1 = findViewById<View>(R.id.dot1)
        val dot2 = findViewById<View>(R.id.dot2)
        val dot3 = findViewById<View>(R.id.dot3)

        val fadeIn = ObjectAnimator.ofFloat(tvLogo, "alpha", 0f, 1f).apply {
            duration = 600
        }
        val scaleX = ObjectAnimator.ofFloat(tvLogo, "scaleX", 0.3f, 1f).apply {
            duration = 800
            interpolator = OvershootInterpolator(1.5f)
        }
        val scaleY = ObjectAnimator.ofFloat(tvLogo, "scaleY", 0.3f, 1f).apply {
            duration = 800
            interpolator = OvershootInterpolator(1.5f)
        }

        AnimatorSet().apply {
            playTogether(fadeIn, scaleX, scaleY)
            startDelay = 200
            start()
        }

        val dotsAppear = ObjectAnimator.ofFloat(loadingDots, "alpha", 0f, 1f).apply {
            duration = 400
            startDelay = 800
        }
        dotsAppear.start()

        lifecycleScope.launch {
            delay(900)
            startDotAnimation(dot1, dot2, dot3)
        }

        lifecycleScope.launch {
            syncUserData()
            delay(2200)
            navigateNext()
        }
    }

    private suspend fun syncUserData() {
        val userId = PrefsManager.getUserId(this@SplashActivity) ?: return
        try {
            val user = authRepository.getUser(userId) ?: return
            PrefsManager.saveUserPlan(this@SplashActivity, user.plan)
            PrefsManager.saveUserName(this@SplashActivity, user.name)
            PrefsManager.saveUserEmail(this@SplashActivity, user.email)
            PrefsManager.saveExpiryDate(this@SplashActivity, user.expiryDate)
        } catch (_: Exception) {
        }
    }

    private fun startDotAnimation(dot1: View, dot2: View, dot3: View) {
        val dots = listOf(dot1, dot2, dot3)
        dots.forEachIndexed { index, dot ->
            val bounce = ObjectAnimator.ofFloat(dot, "translationY", 0f, -12f, 0f).apply {
                duration = 500
                startDelay = (index * 150).toLong()
                repeatCount = ObjectAnimator.INFINITE
                interpolator = AccelerateDecelerateInterpolator()
            }
            bounce.start()
        }
    }

    private fun navigateNext() {
        startActivity(Intent(this, HomeActivity::class.java))
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
        finish()
    }
}
