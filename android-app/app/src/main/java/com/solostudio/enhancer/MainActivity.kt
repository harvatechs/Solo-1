package com.solostudio.enhancer

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solostudio.enhancer.audio.AbAudioPlayer
import com.solostudio.enhancer.audio.MicRecorder
import com.solostudio.enhancer.engine.Solo1Engine
import com.solostudio.enhancer.model.AudioSession
import com.solostudio.enhancer.model.BatchQueueItem
import com.solostudio.enhancer.model.BatchStatus
import com.solostudio.enhancer.model.BrandConfig
import com.solostudio.enhancer.model.EnhancementParams
import com.solostudio.enhancer.model.NavDestination
import com.solostudio.enhancer.model.ProcessingProgress
import com.solostudio.enhancer.ui.screens.BatchScreen
import com.solostudio.enhancer.ui.screens.BrandSettingsScreen
import com.solostudio.enhancer.ui.screens.PresetsScreen
import com.solostudio.enhancer.ui.screens.StudioScreen
import com.solostudio.enhancer.ui.theme.SoloStudioTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID

class Solo1ViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("solo_brand_prefs", Context.MODE_PRIVATE)
    private val engine = Solo1Engine(app)
    val micRecorder = MicRecorder(app)
    val abPlayer = AbAudioPlayer()

    private val _brand = MutableStateFlow(loadInitialBrand(app))
    val brand: StateFlow<BrandConfig> = _brand

    private val _params = MutableStateFlow(EnhancementParams())
    val params: StateFlow<EnhancementParams> = _params

    private val _pendingUri = MutableStateFlow<Uri?>(null)
    private val _pendingName = MutableStateFlow<String?>(null)
    val pendingName: StateFlow<String?> = _pendingName

    private val _progress = MutableStateFlow(ProcessingProgress())
    val progress: StateFlow<ProcessingProgress> = _progress

    private val _sessions = MutableStateFlow<List<AudioSession>>(emptyList())
    val sessions: StateFlow<List<AudioSession>> = _sessions

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId

    private val _batchQueue = MutableStateFlow<List<BatchQueueItem>>(emptyList())
    val batchQueue: StateFlow<List<BatchQueueItem>> = _batchQueue

    private val _snackMessage = MutableStateFlow<String?>(null)
    val snackMessage: StateFlow<String?> = _snackMessage

    private fun loadInitialBrand(ctx: Context): BrandConfig {
        val savedJson = prefs.getString("brand_json", null)
        val raw = savedJson ?: runCatching {
            ctx.assets.open("brand_config.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        if (raw != null) {
            runCatching {
                val obj = JSONObject(raw)
                return BrandConfig(
                    brandName = obj.optString("brandName", "Solo Studio"),
                    tagline = obj.optString("tagline", "Full-Band Edge Speech Enhancement"),
                    monogram = obj.optString("monogram", "Solo"),
                    seedColorHex = obj.optString("seedColorHex", "#4E3FE0"),
                    themeMode = obj.optString("themeMode", "light"),
                    useDynamicColor = obj.optBoolean("useDynamicColor", false),
                    supportUrl = obj.optString("supportUrl", "https://asimovsuperintelligence.ai/docs/solo-1"),
                    showModelBadge = obj.optBoolean("showModelBadge", true),
                    modelLabel = obj.optString("modelLabel", "Solo-1 48kHz TFLite")
                )
            }
        }
        return BrandConfig()
    }

    fun updateBrandPreview(next: BrandConfig) {
        _brand.value = next
    }

    fun saveBrand(next: BrandConfig) {
        _brand.value = next
        val obj = JSONObject().apply {
            put("brandName", next.brandName)
            put("tagline", next.tagline)
            put("monogram", next.monogram)
            put("seedColorHex", next.seedColorHex)
            put("themeMode", next.themeMode)
            put("useDynamicColor", next.useDynamicColor)
            put("supportUrl", next.supportUrl)
            put("showModelBadge", next.showModelBadge)
            put("modelLabel", next.modelLabel)
        }
        prefs.edit().putString("brand_json", obj.toString()).apply()
        _snackMessage.value = "Brand configuration saved"
    }

    fun resetBrand() {
        prefs.edit().remove("brand_json").apply()
        _brand.value = BrandConfig()
        _snackMessage.value = "Reset to Solo Studio defaults"
    }

    fun toggleThemeMode() {
        val nextMode = if (_brand.value.themeMode == "dark") "light" else "dark"
        saveBrand(_brand.value.copy(themeMode = nextMode))
    }

    fun updateParams(next: EnhancementParams) {
        _params.value = next
    }

    fun setPendingFile(uri: Uri) {
        _pendingUri.value = uri
        _pendingName.value = resolveName(uri) ?: "selected_audio"
    }

    fun runSingleEnhancement(overrideUri: Uri? = null, overrideName: String? = null) {
        val uri = overrideUri ?: _pendingUri.value ?: return
        val name = overrideName ?: _pendingName.value ?: "audio_take.wav"
        viewModelScope.launch {
            _progress.value = ProcessingProgress(active = true, filename = name, stage = "Initializing", fraction = 0.05f)
            runCatching {
                engine.enhanceUri(uri, _params.value) { stage, frac ->
                    _progress.value = ProcessingProgress(active = true, filename = name, stage = stage, fraction = frac)
                }
            }.onSuccess { session ->
                _sessions.value = listOf(session) + _sessions.value
                selectSession(session)
                _pendingUri.value = null
                _pendingName.value = null
                _progress.value = ProcessingProgress()
            }.onFailure { err ->
                _progress.value = ProcessingProgress()
                _snackMessage.value = err.message ?: "Enhancement failed"
            }
        }
    }

    fun selectSession(session: AudioSession) {
        _activeSessionId.value = session.id
        abPlayer.load(session.originalPath, session.enhancedPath, viewModelScope)
    }

    fun toggleSessionActive(id: String) {
        _sessions.value = _sessions.value.map { if (it.id == id) it.copy(active = !it.active) else it }
    }

    fun deleteSession(id: String) {
        val target = _sessions.value.find { it.id == id } ?: return
        if (_activeSessionId.value == id) {
            abPlayer.release()
        }
        val remaining = _sessions.value.filterNot { it.id == id }
        _sessions.value = remaining
        if (_activeSessionId.value == id) {
            val next = remaining.firstOrNull()
            _activeSessionId.value = next?.id
            if (next != null) {
                abPlayer.load(next.originalPath, next.enhancedPath, viewModelScope)
            }
        }
        runCatching { File(target.originalPath).delete() }
        runCatching { File(target.enhancedPath).delete() }
    }

    fun addBatchFiles(uris: List<Uri>) {
        val added = uris.map { uri ->
            BatchQueueItem(
                id = UUID.randomUUID().toString().take(8),
                filename = resolveName(uri) ?: "audio_clip.wav",
                uriString = uri.toString()
            )
        }
        _batchQueue.value = _batchQueue.value + added
    }

    fun removeBatchItem(id: String) {
        _batchQueue.value = _batchQueue.value.filterNot { it.id == id }
    }

    fun runBatchQueue() {
        viewModelScope.launch {
            for (item in _batchQueue.value) {
                if (item.status == BatchStatus.DONE) continue
                _batchQueue.value = _batchQueue.value.map {
                    if (it.id == item.id) it.copy(status = BatchStatus.PROCESSING, error = null) else it
                }
                _progress.value = ProcessingProgress(active = true, filename = item.filename, stage = "Starting", fraction = 0.05f)
                val res = runCatching {
                    engine.enhanceUri(Uri.parse(item.uriString), _params.value) { stage, frac ->
                        _progress.value = ProcessingProgress(active = true, filename = item.filename, stage = stage, fraction = frac)
                    }
                }
                res.onSuccess { session ->
                    _sessions.value = listOf(session) + _sessions.value
                    _batchQueue.value = _batchQueue.value.map {
                        if (it.id == item.id) it.copy(status = BatchStatus.DONE, session = session) else it
                    }
                }.onFailure { err ->
                    _batchQueue.value = _batchQueue.value.map {
                        if (it.id == item.id) it.copy(status = BatchStatus.ERROR, error = err.message ?: "Failed") else it
                    }
                }
            }
            _progress.value = ProcessingProgress()
        }
    }

    fun clearSnack() {
        _snackMessage.value = null
    }

    private fun resolveName(uri: Uri): String? {
        val app = getApplication<Application>()
        if (uri.scheme == "file") return File(uri.path ?: "").name
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx)
            }
        }
        return null
    }

    override fun onCleared() {
        abPlayer.release()
        super.onCleared()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoloStudioApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoloStudioApp(vm: Solo1ViewModel = viewModel()) {
    val brand by vm.brand.collectAsState()
    val params by vm.params.collectAsState()
    val pendingName by vm.pendingName.collectAsState()
    val progress by vm.progress.collectAsState()
    val sessions by vm.sessions.collectAsState()
    val activeSessionId by vm.activeSessionId.collectAsState()
    val batchQueue by vm.batchQueue.collectAsState()
    val snackMessage by vm.snackMessage.collectAsState()

    val isRecording by vm.micRecorder.isRecording.collectAsState()
    val micLevel by vm.micRecorder.level.collectAsState()
    val micElapsed by vm.micRecorder.elapsedSec.collectAsState()

    val isPlaying by vm.abPlayer.isPlaying.collectAsState()
    val abMode by vm.abPlayer.mode.collectAsState()
    val positionMs by vm.abPlayer.positionMs.collectAsState()
    val durationMs by vm.abPlayer.durationMs.collectAsState()

    val activeSession = sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()
    var currentNav by remember { mutableStateOf(NavDestination.STUDIO) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    if (snackMessage != null) {
        androidx.compose.runtime.LaunchedEffect(snackMessage) {
            snackbarHostState.showSnackbar(snackMessage!!)
            vm.clearSnack()
        }
    }

    val singlePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.setPendingFile(uri)
        }
    }

    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            vm.addBatchFiles(uris)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.micRecorder.start(scope)
        } else {
            scope.launch { snackbarHostState.showSnackbar("Microphone permission is required to record") }
        }
    }

    val onToggleRecord = {
        if (isRecording) {
            val wavFile = vm.micRecorder.stopAndSaveWav()
            if (wavFile != null) {
                vm.runSingleEnhancement(Uri.fromFile(wavFile), wavFile.name)
            }
        } else {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                vm.micRecorder.start(scope)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val onExportSession: (AudioSession) -> Unit = { session ->
        val file = File(session.enhancedPath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/wav"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Export Mastered WAV"))
    }

    val isTablet = LocalConfiguration.current.screenWidthDp >= 600

    SoloStudioTheme(brand = brand) {
        val navIcons = mapOf(
            NavDestination.STUDIO to Icons.Rounded.GraphicEq,
            NavDestination.PRESETS to Icons.Rounded.Tune,
            NavDestination.BATCH to Icons.Rounded.Layers,
            NavDestination.BRAND to Icons.Rounded.Palette
        )

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = brand.monogram,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold)
                                )
                            }
                            Text(brand.brandName, style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        if (brand.showModelBadge) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ) {
                                Text(
                                    text = "48 kHz",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        IconButton(onClick = { vm.toggleThemeMode() }) {
                            Icon(
                                imageVector = if (brand.themeMode == "dark") Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle theme"
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isTablet) {
                    NavigationBar {
                        NavDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = currentNav == dest,
                                onClick = { currentNav = dest },
                                icon = { Icon(navIcons[dest]!!, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTablet) {
                    NavigationRail {
                        NavDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = currentNav == dest,
                                onClick = { currentNav = dest },
                                icon = { Icon(navIcons[dest]!!, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                val screenModifier = Modifier.weight(1f).fillMaxSize()
                when (currentNav) {
                    NavDestination.STUDIO -> StudioScreen(
                        params = params,
                        onParamsChange = vm::updateParams,
                        pendingFileName = pendingName,
                        onPickFile = { singlePicker.launch(arrayOf("audio/*")) },
                        isRecording = isRecording,
                        micLevel = micLevel,
                        micElapsedSec = micElapsed,
                        onToggleRecord = onToggleRecord,
                        onRunEnhancement = { vm.runSingleEnhancement() },
                        progress = progress,
                        sessions = sessions,
                        activeSession = activeSession,
                        isPlaying = isPlaying,
                        abMode = abMode,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        onSelectSession = vm::selectSession,
                        onTogglePlay = vm.abPlayer::togglePlay,
                        onSwitchAbMode = vm.abPlayer::switchMode,
                        onSeekMs = vm.abPlayer::seekTo,
                        onToggleSessionActive = vm::toggleSessionActive,
                        onExportSession = onExportSession,
                        onDeleteSession = vm::deleteSession,
                        modifier = screenModifier
                    )

                    NavDestination.PRESETS -> PresetsScreen(
                        params = params,
                        onApplyVariant = { vm.updateParams(params.copy(variant = it)) },
                        onApplyProfile = { vm.updateParams(params.copy(profile = it)) },
                        onReturnToStudio = { currentNav = NavDestination.STUDIO },
                        modifier = screenModifier
                    )

                    NavDestination.BATCH -> BatchScreen(
                        params = params,
                        queue = batchQueue,
                        progress = progress,
                        onAddFiles = { multiPicker.launch(arrayOf("audio/*")) },
                        onRunQueue = vm::runBatchQueue,
                        onRemoveItem = vm::removeBatchItem,
                        onExportSession = onExportSession,
                        modifier = screenModifier
                    )

                    NavDestination.BRAND -> BrandSettingsScreen(
                        brand = brand,
                        onUpdateBrand = vm::updateBrandPreview,
                        onSaveBrand = vm::saveBrand,
                        onResetBrand = vm::resetBrand,
                        modifier = screenModifier
                    )
                }
            }
        }
    }
}
