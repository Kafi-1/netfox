package com.netfox.app.ui.home

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.netfox.app.R
import com.netfox.app.databinding.ActivityHomeBinding
import com.netfox.app.ui.downloads.DownloadsFragment
import com.netfox.app.ui.hub.HubFragment
import com.netfox.app.ui.profile.ProfileFragment
import com.netfox.app.ui.search.SearchFragment
import com.netfox.app.util.AppUpdateManager
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            loadFragment(HomeFragment())
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> loadFragment(HomeFragment())
                R.id.nav_hub -> loadFragment(HubFragment())
                R.id.nav_search -> loadFragment(SearchFragment())
                R.id.nav_downloads -> loadFragment(DownloadsFragment())
                R.id.nav_profile -> loadFragment(ProfileFragment())
                else -> false
            }
        }

        AppUpdateManager.checkForUpdate(this)
    }

    private fun loadFragment(fragment: Fragment): Boolean {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment)
            .commit()
        return true
    }
}
