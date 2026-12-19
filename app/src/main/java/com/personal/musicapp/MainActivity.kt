package com.personal.musicapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.musicapp.ui.MainViewModel
import com.personal.musicapp.ui.navigation.AppNavigation
import com.personal.musicapp.ui.theme.PersonalMusicTheme
import com.personal.musicapp.widget.WidgetContracts
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val pendingNavigationDest = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNavigationIntent(intent)

        setContent {
            val preferences by viewModel.userPreferences.collectAsStateWithLifecycle()
            val extractedPalette by viewModel.extractedPalette.collectAsStateWithLifecycle()
            val navDest by pendingNavigationDest.collectAsStateWithLifecycle()

            val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

            var hasAudioPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED
                )
            }

            val permissionsToRequest = remember {
                buildList {
                    add(audioPermission)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val granted = results[audioPermission] == true ||
                    ContextCompat.checkSelfPermission(this, audioPermission) == PackageManager.PERMISSION_GRANTED
                hasAudioPermission = granted
                if (granted) {
                    viewModel.scanLibrary()
                }
            }

            val lyricsFolderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { treeUri ->
                if (treeUri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            treeUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    viewModel.setLyricsTreeUri(treeUri.toString())
                }
            }

            LaunchedEffect(hasAudioPermission) {
                if (hasAudioPermission) {
                    viewModel.scanLibrary()
                }
            }

            val accentSeed = if (preferences.useDynamicAlbumColors && extractedPalette != null) {
                extractedPalette!!.accent
            } else {
                Color(preferences.accentColorArgb)
            }

            PersonalMusicTheme(
                themeMode = preferences.themeMode,
                accentSeed = accentSeed
            ) {
                AppNavigation(
                    viewModel = viewModel,
                    hasAudioPermission = hasAudioPermission,
                    pendingExternalDestination = navDest,
                    onConsumeExternalDestination = { pendingNavigationDest.value = null },
                    onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
                    onPickLyricsFolder = { lyricsFolderLauncher.launch(null) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        val dest = intent?.getStringExtra(WidgetContracts.EXTRA_OPEN_DESTINATION)
        if (!dest.isNullOrBlank()) {
            pendingNavigationDest.value = dest
            intent.removeExtra(WidgetContracts.EXTRA_OPEN_DESTINATION)
        }
    }
}
