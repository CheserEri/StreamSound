package com.cheseri.saltplayer

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.cheseri.saltplayer.ui.SaltPlayerRoot
import com.cheseri.saltplayer.ui.theme.isDarkTheme
import com.cheseri.saltplayer.ui.theme.SaltPlayerTheme

class MainActivity : AppCompatActivity() {
    private val container: AppContainer
        get() = (application as SaltPlayerApp).container

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialLanguage = container.settingsStore.current.language
        syncLocale(initialLanguage)
        requestNotificationPermissionIfNeeded()

        setContent {
            val settings by container.settingsStore.settings.collectAsState()
            LaunchedEffect(settings.language) {
                syncLocale(settings.language)
            }
            SaltPlayerTheme(settings) {
                val dark = isDarkTheme(settings)
                LaunchedEffect(dark) {
                    window.decorView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                }
                SaltPlayerRoot(container)
            }
        }
    }

    private fun syncLocale(tag: String) {
        val desired = if (tag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        if (AppCompatDelegate.getApplicationLocales() != desired) {
            AppCompatDelegate.setApplicationLocales(desired)
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
