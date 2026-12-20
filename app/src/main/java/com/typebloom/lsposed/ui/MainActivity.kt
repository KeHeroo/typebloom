package com.typebloom.lsposed.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.typebloom.lsposed.R

class MainActivity : AppCompatActivity() {

    private val previewFragment = PreviewFragment()
    private val settingsFragment = SettingsFragment()
    private val appsFragment = AppsFragment()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottom_nav)
        if (savedInstanceState == null) {
            showFragment(previewFragment)
        }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_preview -> showFragment(previewFragment)
                R.id.nav_settings -> showFragment(settingsFragment)
                R.id.nav_apps -> showFragment(appsFragment)
            }
            true
        }
    }

    private fun showFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}
