package com.personal.musicapp

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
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
import androidx.lifecycle.lifecycleScope
import com.personal.musicapp.data.backup.BackupPreviewSummary
import com.personal.musicapp.data.backup.PulseBackupPayload
import com.personal.musicapp.data.backup.RestoreMode
import com.personal.musicapp.ui.MainViewModel
import com.personal.musicapp.ui.navigation.AppNavigation
import com.personal.musicapp.ui.settings.BackupRestoreConfirmDialog
import com.personal.musicapp.ui.theme.PersonalMusicTheme
import com.personal.musicapp.widget.WidgetContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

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

            var hasRecordAudioPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(
                        this,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                )
            }

            var pendingBackupRestore by remember {
                mutableStateOf<Pair<PulseBackupPayload, BackupPreviewSummary>?>(null)
            }
            var isRestoringBackup by remember { mutableStateOf(false) }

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

            val recordAudioLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasRecordAudioPermission = granted
                viewModel.setVisualizerReactiveAudio(granted)
                if (!granted) {
                    Toast.makeText(
                        this,
                        "Permissão negada. O visualizador seguirá no modo rítmico suave.",
                        Toast.LENGTH_SHORT
                    ).show()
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

            val exportBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch {
                        val result = runCatching {
                            val json = viewModel.buildBackupJson()
                            withContext(Dispatchers.IO) {
                                contentResolver.openOutputStream(uri)?.use { stream ->
                                    stream.write(json.toByteArray(Charsets.UTF_8))
                                    stream.flush()
                                } ?: error("Não foi possível abrir o destino selecionado.")
                            }
                        }
                        Toast.makeText(
                            this@MainActivity,
                            if (result.isSuccess) {
                                "Backup exportado com sucesso!"
                            } else {
                                "Falha ao exportar backup: ${result.exceptionOrNull()?.message ?: "erro"}"
                            },
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }

            val importBackupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    lifecycleScope.launch {
                        val rawResult = runCatching {
                            withContext(Dispatchers.IO) {
                                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                                    it.readText()
                                } ?: error("Não foi possível ler o arquivo selecionado.")
                            }
                        }
                        rawResult.fold(
                            onSuccess = { raw ->
                                viewModel.parseBackupPreview(raw).fold(
                                    onSuccess = { preview ->
                                        pendingBackupRestore = preview
                                    },
                                    onFailure = { err ->
                                        Toast.makeText(
                                            this@MainActivity,
                                            err.message ?: "Backup inválido ou corrompido.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            },
                            onFailure = { err ->
                                Toast.makeText(
                                    this@MainActivity,
                                    err.message ?: "Erro ao abrir arquivo de backup.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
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
                    hasRecordAudioPermission = hasRecordAudioPermission,
                    pendingExternalDestination = navDest,
                    onConsumeExternalDestination = { pendingNavigationDest.value = null },
                    onRequestPermission = { permissionLauncher.launch(permissionsToRequest) },
                    onRequestRecordAudioPermission = {
                        recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onPickLyricsFolder = { lyricsFolderLauncher.launch(null) },
                    onExportBackup = {
                        val fileName = "PulseMusic_Backup_${LocalDate.now()}.json"
                        exportBackupLauncher.launch(fileName)
                    },
                    onImportBackup = {
                        importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                )

                pendingBackupRestore?.let { (payload, summary) ->
                    BackupRestoreConfirmDialog(
                        summary = summary,
                        isRestoring = isRestoringBackup,
                        onConfirm = { mode: RestoreMode ->
                            isRestoringBackup = true
                            lifecycleScope.launch {
                                val res = viewModel.restoreBackup(payload, mode)
                                isRestoringBackup = false
                                pendingBackupRestore = null
                                res.fold(
                                    onSuccess = { info ->
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Backup restaurado! (${info.restoredPlaylists} playlists, ${info.restoredHistory} registros, ${info.relinkedTracks} faixas religadas)",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    },
                                    onFailure = { err ->
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Falha ao restaurar backup: ${err.message ?: "erro"}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                )
                            }
                        },
                        onDismiss = {
                            if (!isRestoringBackup) {
                                pendingBackupRestore = null
                            }
                        }
                    )
                }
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
