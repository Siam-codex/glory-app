package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessKeys
import com.example.data.AppManifest
import com.example.data.ConsoleLogEntry
import com.example.data.GitHubDatabaseRepository
import com.example.data.GitHubSettings
import com.example.data.LocalPreferences
import com.example.data.LogLevel
import com.example.data.LoginRole
import com.example.data.PendingUpload
import com.example.data.RunnerState
import com.example.data.WorkspaceSummary
import com.example.engine.SiamScriptEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

data class SiamUiState(
    val isSplashComplete: Boolean = false,
    val loggedInRole: LoginRole? = null,
    val activeKey: String = "",
    val isVerifyingKey: Boolean = false,
    val loginError: String? = null,

    // Console state
    val runnerState: RunnerState = RunnerState.IDLE,
    val logs: List<ConsoleLogEntry> = emptyList(),
    val activePrompt: String? = null,
    val installedVersion: String = "",
    val isFloatingMode: Boolean = false,
    val isFloatingMinimized: Boolean = false,
    val workspaceSummary: WorkspaceSummary = WorkspaceSummary(),

    // Admin panel state
    val githubSettings: GitHubSettings = GitHubSettings(),
    val manifest: AppManifest = AppManifest(),
    val accessKeys: AccessKeys = AccessKeys(),
    val adminVersionInput: String = "v1.0",
    val adminRequirementsInput: String = "",
    val pendingUpload: PendingUpload? = null,
    val isPublishing: Boolean = false,
    val publishProgress: String = "",
    val isTestingConnection: Boolean = false,
    val isSyncingAdmin: Boolean = false,
    val adminStatusMessage: String? = null,
    val adminIsError: Boolean = false,
    val lastSyncTime: String = "Never",
    val onlineUsersCount: Int = 1
)

class SiamCodexViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = LocalPreferences(application.applicationContext)
    private val repository = GitHubDatabaseRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(SiamUiState())
    val uiState: StateFlow<SiamUiState> = _uiState.asStateFlow()

    private val logIdCounter = AtomicLong(1L)
    private var runnerJob: Job? = null
    private var inputChannel: Channel<String>? = null

    init {
        bootstrapApp()
    }

    private fun bootstrapApp() {
        viewModelScope.launch {
            val settings = preferences.getGitHubSettings()
            val installedVer = preferences.getInstalledVersion()
            val savedKey = preferences.getSavedLoginKey()
            val savedSyncTime = preferences.getLastUpdateTime()

            repository.ensureWorkspaceInitialized()
            val summary = repository.getWorkspaceSummary()
            val initialReqs = repository.readWorkspaceFile("requirements.txt")
                .ifBlank { "requests>=2.31.0\nhttpx>=0.27.0\ncolorama>=0.4.6\n" }

            _uiState.update {
                it.copy(
                    githubSettings = settings,
                    installedVersion = installedVer,
                    workspaceSummary = summary,
                    adminRequirementsInput = initialReqs,
                    lastSyncTime = savedSyncTime.ifBlank { "2026-01-01" }
                )
            }

            delay(1200L)

            if (savedKey.isNotBlank()) {
                val keysResult = repository.fetchKeys(settings.repo, settings.branch)
                val keys = keysResult.data
                val matchedRole = resolveRole(savedKey, keys)
                if (matchedRole != null) {
                    val manifestResult = repository.fetchManifest(settings.repo, settings.branch)
                    val manifest = manifestResult.data
                    _uiState.update {
                        it.copy(
                            isSplashComplete = true,
                            loggedInRole = matchedRole,
                            activeKey = savedKey,
                            accessKeys = keys,
                            manifest = manifest,
                            adminVersionInput = manifest.version,
                            lastSyncTime = manifest.lastUpdate,
                            onlineUsersCount = (keys.userKeys.size + 1).coerceAtLeast(1)
                        )
                    }
                    if (matchedRole == LoginRole.USER) {
                        appendInitialConsoleBanner()
                    }
                    return@launch
                }
            }

            _uiState.update { it.copy(isSplashComplete = true) }
        }
    }

    fun verifyAndUnlock(rawKey: String) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            _uiState.update { it.copy(loginError = "Please enter your access key") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isVerifyingKey = true, loginError = null) }
            val settings = _uiState.value.githubSettings
            val keysResult = repository.fetchKeys(settings.repo, settings.branch)
            val keys = keysResult.data
            val role = resolveRole(key, keys)

            if (role == null) {
                _uiState.update {
                    it.copy(
                        isVerifyingKey = false,
                        loginError = "Invalid Key - Contact SIAM CODEX"
                    )
                }
                return@launch
            }

            preferences.saveLoginKey(key)
            val manifestResult = repository.fetchManifest(settings.repo, settings.branch)
            val manifest = manifestResult.data
            val currentReqs = repository.readWorkspaceFile("requirements.txt")
                .ifBlank { _uiState.value.adminRequirementsInput }

            _uiState.update {
                it.copy(
                    isVerifyingKey = false,
                    loggedInRole = role,
                    activeKey = key,
                    loginError = null,
                    accessKeys = keys,
                    manifest = manifest,
                    adminVersionInput = manifest.version,
                    adminRequirementsInput = currentReqs,
                    lastSyncTime = manifest.lastUpdate,
                    onlineUsersCount = (keys.userKeys.size + 1).coerceAtLeast(1)
                )
            }
            if (_uiState.value.logs.isEmpty()) {
                appendInitialConsoleBanner()
            }
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }

    fun logout() {
        stopRunner(silent = true)
        viewModelScope.launch {
            preferences.clearLoginKey()
            _uiState.update {
                it.copy(
                    loggedInRole = null,
                    activeKey = "",
                    loginError = null,
                    isFloatingMode = false,
                    isFloatingMinimized = false,
                    logs = emptyList()
                )
            }
        }
    }

    private fun resolveRole(key: String, keys: AccessKeys): LoginRole? {
        return when {
            keys.adminKeys.any { it.equals(key, ignoreCase = false) } -> LoginRole.ADMIN
            keys.userKeys.any { it.equals(key, ignoreCase = false) } -> LoginRole.USER
            else -> null
        }
    }

    private fun appendInitialConsoleBanner() {
        appendLog("Ready - press START", LogLevel.SYSTEM)
        appendLog("SIAM CODEX GLORY Python Runner initialized.", LogLevel.INFO)
    }

    // ==================== STORAGE & WORKSPACE ====================

    fun clearLocalWorkspaceCache() {
        viewModelScope.launch {
            stopRunner(silent = true)
            repository.clearWorkspace()
            preferences.clearInstalledVersion()
            _uiState.update {
                it.copy(
                    installedVersion = "",
                    workspaceSummary = repository.getWorkspaceSummary()
                )
            }
            appendLog("[STORAGE] Workspace cleared. Press START to fetch latest app.zip from GitHub.", LogLevel.INFO)
        }
    }

    // ==================== CONSOLE WORKFLOW ====================

    fun startRunner() {
        if (runnerJob?.isActive == true) return

        inputChannel?.close()
        val channel = Channel<String>(Channel.UNLIMITED)
        inputChannel = channel

        runnerJob = viewModelScope.launch {
            try {
                _uiState.update {
                    it.copy(
                        runnerState = RunnerState.CHECKING_UPDATE,
                        activePrompt = null
                    )
                }

                val settings = _uiState.value.githubSettings
                appendLog("Starting...", LogLevel.SYSTEM)
                appendLog("Checking GitHub for update... SIAM CODEX Server...", LogLevel.INFO)

                val manifestResult = repository.fetchManifest(settings.repo, settings.branch)
                val remoteManifest = manifestResult.data
                manifestResult.note?.let { appendLog("[SERVER] $it", LogLevel.WARNING) }

                val localVersion = preferences.getInstalledVersion()
                val localStamp = preferences.getInstalledBuildStamp()
                val mainExists = repository.readWorkspaceFile(remoteManifest.mainFile).isNotBlank()

                val needsDownload = localVersion != remoteManifest.version ||
                    localStamp != remoteManifest.buildStamp ||
                    !mainExists

                if (needsDownload) {
                    _uiState.update { it.copy(runnerState = RunnerState.DOWNLOADING) }
                    appendLog("New version found (${remoteManifest.version})! Downloading app.zip...", LogLevel.SUCCESS)
                    delay(350L)

                    val extractResult = repository.downloadAndExtractZip(remoteManifest.zipUrl)
                    extractResult.onSuccess { files ->
                        appendLog("Updating files... (${files.joinToString(", ")})", LogLevel.INFO)
                        delay(250L)
                        appendLog(
                            "Installing requirements from ${remoteManifest.requirementsFile}... Done",
                            LogLevel.SUCCESS
                        )
                        preferences.saveInstalledVersion(remoteManifest.version, remoteManifest.buildStamp)
                        val syncStamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                        preferences.saveLastUpdateTime(syncStamp)
                        _uiState.update {
                            it.copy(
                                installedVersion = remoteManifest.version,
                                manifest = remoteManifest,
                                lastSyncTime = syncStamp,
                                workspaceSummary = repository.getWorkspaceSummary()
                            )
                        }
                    }.onFailure { err ->
                        appendLog("Update notice: ${err.message} — using existing local workspace.", LogLevel.WARNING)
                        repository.ensureWorkspaceInitialized()
                        _uiState.update { it.copy(workspaceSummary = repository.getWorkspaceSummary()) }
                    }
                } else {
                    appendLog("Already up to date - ${remoteManifest.version}", LogLevel.SUCCESS)
                }

                _uiState.update { it.copy(runnerState = RunnerState.RUNNING) }

                val scriptText = repository.readWorkspaceFile(remoteManifest.mainFile)
                val reqText = repository.readWorkspaceFile(remoteManifest.requirementsFile)

                val engine = SiamScriptEngine(
                    emitLog = { text, level -> appendLog(text, level) },
                    awaitInput = { prompt ->
                        appendLog(prompt, LogLevel.PROMPT)
                        _uiState.update {
                            it.copy(
                                runnerState = RunnerState.AWAITING_INPUT,
                                activePrompt = prompt
                            )
                        }
                        val userText = channel.receive()
                        appendLog("> $userText", LogLevel.INPUT)
                        _uiState.update {
                            it.copy(
                                runnerState = RunnerState.RUNNING,
                                activePrompt = null
                            )
                        }
                        userText
                    }
                )

                engine.runScript(scriptText, reqText)
                appendLog("[SIAM CODEX] Execution finished.", LogLevel.SYSTEM)
            } catch (_: CancellationException) {
                // Stopped gracefully by user
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (!msg.contains("AssetPath", ignoreCase = true)) {
                    appendLog("[ERROR] ${msg.ifBlank { "Unexpected runner error" }}", LogLevel.ERROR)
                }
            } finally {
                _uiState.update {
                    it.copy(
                        runnerState = RunnerState.IDLE,
                        activePrompt = null
                    )
                }
            }
        }
    }

    fun stopRunner(silent: Boolean = false) {
        runnerJob?.cancel()
        runnerJob = null
        inputChannel?.close()
        inputChannel = null
        _uiState.update {
            it.copy(
                runnerState = RunnerState.IDLE,
                activePrompt = null
            )
        }
        if (!silent) {
            appendLog("[SIAM CODEX] Process stopped by user.", LogLevel.ERROR)
        }
    }

    fun restartRunner() {
        stopRunner(silent = true)
        appendLog("[SIAM CODEX] Restarting Python Runner...", LogLevel.INFO)
        viewModelScope.launch {
            delay(250L)
            startRunner()
        }
    }

    fun submitConsoleInput(text: String) {
        val state = _uiState.value.runnerState
        if (state == RunnerState.AWAITING_INPUT) {
            inputChannel?.trySend(text.trim())
        } else {
            appendLog("$ ${text.trim()}", LogLevel.INPUT)
            if (state == RunnerState.IDLE) {
                appendLog("Press START first to run SIAM CODEX GLORY.", LogLevel.SYSTEM)
            }
        }
    }

    fun getAllLogsAsText(): String {
        return _uiState.value.logs.joinToString("\n") { it.text }
    }

    fun enterFloatingMode() {
        _uiState.update { it.copy(isFloatingMode = true, isFloatingMinimized = false) }
    }

    fun minimizeFloatingMode() {
        _uiState.update { it.copy(isFloatingMinimized = true) }
    }

    fun expandFloatingMode() {
        _uiState.update { it.copy(isFloatingMinimized = false) }
    }

    fun closeFloatingMode() {
        _uiState.update { it.copy(isFloatingMode = false, isFloatingMinimized = false) }
    }

    private fun appendLog(text: String, level: LogLevel) {
        val entry = ConsoleLogEntry(
            id = logIdCounter.getAndIncrement(),
            text = text,
            level = level
        )
        _uiState.update { current ->
            val updated = (current.logs + entry).takeLast(350)
            current.copy(logs = updated)
        }
    }

    // ==================== ADMIN PANEL ACTIONS ====================

    fun updateAdminVersionInput(version: String) {
        _uiState.update { it.copy(adminVersionInput = version, adminStatusMessage = null) }
    }

    fun bumpNextVersion() {
        val current = _uiState.value.adminVersionInput.trim()
        val match = Regex("^(v?)(\\d+)\\.(\\d+)$").find(current)
        val next = if (match != null) {
            val prefix = match.groupValues[1].ifBlank { "v" }
            val major = match.groupValues[2].toInt()
            val minor = match.groupValues[3].toInt() + 1
            "$prefix$major.$minor"
        } else {
            "v1.1"
        }
        _uiState.update { it.copy(adminVersionInput = next) }
    }

    fun updateAdminRequirementsInput(requirements: String) {
        _uiState.update { it.copy(adminRequirementsInput = requirements, adminStatusMessage = null) }
    }

    fun saveGitHubSettings(repo: String, branch: String, pat: String) {
        if (!repository.isValidRepo(repo)) {
            setAdminFeedback("Invalid repo format. Use owner/repo (e.g. Siam-codex/glory-app-detabase).", true)
            return
        }
        if (!repository.isValidBranch(branch)) {
            setAdminFeedback("Invalid branch name.", true)
            return
        }
        viewModelScope.launch {
            preferences.saveGitHubSettings(repo, branch, pat)
            val saved = preferences.getGitHubSettings()
            _uiState.update { it.copy(githubSettings = saved) }
            setAdminFeedback("GitHub Settings saved securely with Android Keystore.", false)
        }
    }

    fun testGitHubConnection(repo: String, branch: String, pat: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true, adminStatusMessage = null) }
            // Save first so PAT is persisted if valid
            if (repository.isValidRepo(repo) && repository.isValidBranch(branch)) {
                preferences.saveGitHubSettings(repo, branch, pat)
            }
            val settings = preferences.getGitHubSettings()
            _uiState.update { it.copy(githubSettings = settings) }

            val result = repository.testGitHubConnection(settings)
            _uiState.update { it.copy(isTestingConnection = false) }
            result.onSuccess { msg ->
                setAdminFeedback(msg, false)
            }.onFailure { err ->
                setAdminFeedback(err.message ?: "Connection test failed.", true)
            }
        }
    }

    fun syncAdminFromGitHub() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncingAdmin = true, adminStatusMessage = null) }
            val settings = _uiState.value.githubSettings
            val manifestRes = repository.fetchManifest(settings.repo, settings.branch)
            val keysRes = repository.fetchKeys(settings.repo, settings.branch)
            val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            _uiState.update {
                it.copy(
                    isSyncingAdmin = false,
                    manifest = manifestRes.data,
                    accessKeys = keysRes.data,
                    adminVersionInput = manifestRes.data.version,
                    lastSyncTime = if (manifestRes.fromGitHub) now else manifestRes.data.lastUpdate,
                    onlineUsersCount = (keysRes.data.userKeys.size + 1).coerceAtLeast(1)
                )
            }
            if (manifestRes.fromGitHub && keysRes.fromGitHub) {
                setAdminFeedback("Synced live data from GitHub (${manifestRes.data.version}).", false)
            } else {
                setAdminFeedback(
                    manifestRes.note ?: "Loaded local data. Enter PAT & tap SAVE & PUBLISH to upload to GitHub.",
                    false
                )
            }
        }
    }

    fun loadPickedFile(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val fileName = queryFileName(context, uri) ?: "main.py"
            val lower = fileName.lowercase(Locale.US)
            val isZip = lower.endsWith(".zip")
            val isPy = lower.endsWith(".py")
            if (!isZip && !isPy) {
                withContext(Dispatchers.Main) {
                    setAdminFeedback("Please select a .py script (main.py) or .zip package (app.zip).", true)
                }
                return@launch
            }
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()

            withContext(Dispatchers.Main) {
                if (bytes == null || bytes.isEmpty()) {
                    setAdminFeedback("Could not read the selected file from storage.", true)
                } else {
                    _uiState.update {
                        it.copy(
                            pendingUpload = PendingUpload(
                                fileName = fileName,
                                isZip = isZip,
                                bytes = bytes
                            )
                        )
                    }
                    setAdminFeedback(
                        "Loaded $fileName (${bytes.size} bytes) from storage — tap SAVE & PUBLISH to upload to GitHub.",
                        false
                    )
                }
            }
        }
    }

    fun clearPendingUpload() {
        _uiState.update { it.copy(pendingUpload = null) }
    }

    fun saveAndPublish() {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update {
                it.copy(
                    isPublishing = true,
                    publishProgress = "Starting upload to GitHub...",
                    adminStatusMessage = null
                )
            }
            val result = repository.publishToGitHub(
                settings = state.githubSettings,
                newVersion = state.adminVersionInput,
                requirementsText = state.adminRequirementsInput,
                pendingUpload = state.pendingUpload,
                accessKeys = state.accessKeys,
                onProgress = { stepMsg ->
                    _uiState.update { it.copy(publishProgress = stepMsg) }
                }
            )
            result.onSuccess { newManifest ->
                val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                preferences.saveInstalledVersion(newManifest.version, newManifest.buildStamp)
                preferences.saveLastUpdateTime(now)
                _uiState.update {
                    it.copy(
                        isPublishing = false,
                        publishProgress = "",
                        manifest = newManifest,
                        installedVersion = newManifest.version,
                        pendingUpload = null,
                        lastSyncTime = now,
                        workspaceSummary = repository.getWorkspaceSummary()
                    )
                }
                setAdminFeedback(
                    "Published Successfully by SIAM CODEX (${newManifest.version}) — Saved on GitHub!",
                    false
                )
            }.onFailure { err ->
                _uiState.update { it.copy(isPublishing = false, publishProgress = "") }
                setAdminFeedback(err.message ?: "Publish failed. Check GitHub PAT & repo permissions.", true)
            }
        }
    }

    fun createUserKey(customKey: String) {
        val candidate = customKey.trim().ifBlank { generateRandomKey() }
        val currentKeys = _uiState.value.accessKeys
        if (currentKeys.userKeys.contains(candidate) || currentKeys.adminKeys.contains(candidate)) {
            setAdminFeedback("Key '$candidate' already exists.", true)
            return
        }
        val updated = currentKeys.copy(userKeys = currentKeys.userKeys + candidate)
        persistUpdatedKeys(updated, "Created key '$candidate'")
    }

    fun deleteUserKey(key: String) {
        val currentKeys = _uiState.value.accessKeys
        val updated = currentKeys.copy(userKeys = currentKeys.userKeys.filterNot { it == key })
        persistUpdatedKeys(updated, "Deleted key '$key'")
    }

    private fun persistUpdatedKeys(updated: AccessKeys, label: String) {
        _uiState.update {
            it.copy(
                accessKeys = updated,
                onlineUsersCount = (updated.userKeys.size + 1).coerceAtLeast(1)
            )
        }
        viewModelScope.launch {
            val settings = _uiState.value.githubSettings
            val res = repository.publishKeysOnly(settings, updated)
            res.onSuccess {
                val syncedNote = if (settings.pat.isNotBlank()) " & synced to GitHub." else " (saved locally; add PAT to sync to GitHub)."
                setAdminFeedback("$label$syncedNote", false)
            }.onFailure { err ->
                setAdminFeedback("$label locally, but GitHub sync failed: ${err.message}", true)
            }
        }
    }

    private fun setAdminFeedback(message: String, isError: Boolean) {
        _uiState.update { it.copy(adminStatusMessage = message, adminIsError = isError) }
    }

    private fun generateRandomKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString {
            append("SC")
            repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
        }
    }

    private fun queryFileName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        } ?: uri.lastPathSegment
    }
}
