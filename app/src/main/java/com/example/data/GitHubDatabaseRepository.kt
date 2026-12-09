package com.example.data

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class GitHubDatabaseRepository(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    val workspaceDir: File
        get() = File(context.filesDir, "siam_workspace").apply { mkdirs() }

    private val cachedKeysFile: File
        get() = File(context.filesDir, "cached_keys.json")

    private val cachedManifestFile: File
        get() = File(context.filesDir, "cached_manifest.json")

    companion object {
        private val REPO_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
        private val BRANCH_REGEX = Regex("^[A-Za-z0-9._/-]+$")
        private val ALLOWED_HOSTS = setOf(
            "raw.githubusercontent.com",
            "github.com",
            "codeload.github.com",
            "objects.githubusercontent.com",
            "api.github.com"
        )
        private val BLOCKED_EXTENSIONS = setOf(".dex", ".jar", ".apk", ".so", ".elf")
        private const val MAX_ZIP_UNCOMPRESSED_BYTES = 15L * 1024L * 1024L
    }

    fun isValidRepo(repo: String): Boolean = REPO_REGEX.matches(repo.trim())

    fun isValidBranch(branch: String): Boolean =
        BRANCH_REGEX.matches(branch.trim()) && !branch.contains("..")

    private fun isAllowedDownloadUrl(url: String): Boolean {
        return try {
            val uri = URI(url)
            uri.scheme.equals("https", ignoreCase = true) &&
                uri.host != null &&
                ALLOWED_HOSTS.contains(uri.host.lowercase(Locale.US))
        } catch (_: Exception) {
            false
        }
    }

    private fun rawUrl(repo: String, branch: String, filePath: String): String {
        val safeRepo = repo.trim().takeIf { isValidRepo(it) } ?: GitHubSettings.DEFAULT_REPO
        val safeBranch = branch.trim().takeIf { isValidBranch(it) } ?: GitHubSettings.DEFAULT_BRANCH
        val cacheBuster = System.currentTimeMillis()
        return "https://raw.githubusercontent.com/$safeRepo/$safeBranch/$filePath?t=$cacheBuster"
    }

    private fun withCacheBuster(url: String): String {
        val sep = if (url.contains("?")) "&" else "?"
        return "$url${sep}t=${System.currentTimeMillis()}"
    }

    suspend fun testGitHubConnection(settings: GitHubSettings): Result<String> =
        withContext(Dispatchers.IO) {
            val repo = settings.repo.trim()
            val pat = settings.pat.trim()
            if (!isValidRepo(repo)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid repo format. Use owner/repo."))
            }
            if (pat.isBlank() || pat == GitHubSettings.PAT_PLACEHOLDER) {
                return@withContext Result.failure(IllegalArgumentException("Paste your GitHub PAT first to verify write access."))
            }
            runCatching {
                val request = Request.Builder()
                    .url("https://api.github.com/repos/$repo")
                    .header("Authorization", "Bearer $pat")
                    .header("Accept", "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28")
                    .header("User-Agent", "SiamCodexGlory-Android/1.0")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        val msg = runCatching { JSONObject(body).optString("message") }.getOrDefault("")
                        throw IllegalStateException("GitHub HTTP ${response.code}${if (msg.isNotBlank()) ": $msg" else ""}")
                    }
                    val json = JSONObject(body)
                    val perms = json.optJSONObject("permissions")
                    val canPush = perms?.optBoolean("push", false) ?: false
                    val defaultBranch = json.optString("default_branch", settings.branch)
                    if (canPush) {
                        "Connected to $repo (branch: $defaultBranch) — Write Access Verified"
                    } else {
                        "Connected to $repo (Read-Only — enable Contents: Read & Write on your PAT)"
                    }
                }
            }
        }

    suspend fun fetchManifest(repo: String, branch: String): FetchResult<AppManifest> =
        withContext(Dispatchers.IO) {
            val url = rawUrl(repo, branch, "manifest.json")
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .header("User-Agent", "SiamCodexGlory-Android/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty().trim()
                        if (body.startsWith("{")) {
                            val parsed = parseManifest(body)
                            cachedManifestFile.writeText(body)
                            return@withContext FetchResult(parsed, fromGitHub = true)
                        }
                    }
                    val fallback = loadFallbackManifest()
                    FetchResult(
                        data = fallback,
                        fromGitHub = false,
                        note = "GitHub HTTP ${response.code} — using local SIAM CODEX package (${fallback.version})"
                    )
                }
            } catch (_: Exception) {
                val fallback = loadFallbackManifest()
                FetchResult(
                    data = fallback,
                    fromGitHub = false,
                    note = "Offline or repo not synced yet — using local SIAM CODEX package (${fallback.version})"
                )
            }
        }

    suspend fun fetchKeys(repo: String, branch: String): FetchResult<AccessKeys> =
        withContext(Dispatchers.IO) {
            val url = rawUrl(repo, branch, "keys.json")
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache, no-store")
                    .header("Pragma", "no-cache")
                    .header("User-Agent", "SiamCodexGlory-Android/1.0")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val body = response.body?.string().orEmpty().trim()
                        if (body.startsWith("{")) {
                            val parsed = parseKeys(body)
                            cachedKeysFile.writeText(body)
                            return@withContext FetchResult(parsed, fromGitHub = true)
                        }
                    }
                    FetchResult(
                        data = loadFallbackKeys(),
                        fromGitHub = false,
                        note = "GitHub HTTP ${response.code} — using local key store"
                    )
                }
            } catch (_: Exception) {
                FetchResult(
                    data = loadFallbackKeys(),
                    fromGitHub = false,
                    note = "Offline mode — verifying against local key store"
                )
            }
        }

    suspend fun downloadAndExtractZip(zipUrl: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            var zipBytes: ByteArray? = null
            if (isAllowedDownloadUrl(zipUrl)) {
                try {
                    val request = Request.Builder()
                        .url(withCacheBuster(zipUrl))
                        .header("Cache-Control", "no-cache, no-store")
                        .header("Pragma", "no-cache")
                        .header("User-Agent", "SiamCodexGlory-Android/1.0")
                        .build()
                    client.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            zipBytes = response.body?.bytes()
                        }
                    }
                } catch (_: Exception) {
                    zipBytes = null
                }
            }

            if (zipBytes == null || zipBytes!!.isEmpty()) {
                zipBytes = runCatching {
                    context.assets.open("app.zip").use { it.readBytes() }
                }.getOrNull()
            }

            val bytes = zipBytes ?: return@withContext Result.failure(
                IllegalStateException("Unable to download app.zip from SIAM CODEX server")
            )

            // Clean old extracted workspace files before writing the fresh update
            workspaceDir.listFiles()?.forEach { it.deleteRecursively() }
            extractZipSafely(bytes, workspaceDir)
        }

    fun ensureWorkspaceInitialized(): Boolean {
        val mainPy = File(workspaceDir, "main.py")
        if (mainPy.exists() && mainPy.length() > 0) return true
        return runCatching {
            val bytes = context.assets.open("app.zip").use { it.readBytes() }
            extractZipSafely(bytes, workspaceDir).isSuccess
        }.getOrDefault(false)
    }

    fun clearWorkspace() {
        workspaceDir.listFiles()?.forEach { it.deleteRecursively() }
    }

    fun getWorkspaceSummary(): WorkspaceSummary {
        val files = workspaceDir.walkTopDown().filter { it.isFile }.toList()
        return WorkspaceSummary(
            fileCount = files.size,
            totalBytes = files.sumOf { it.length() },
            fileNames = files.map { it.relativeTo(workspaceDir).path }.sorted()
        )
    }

    fun readWorkspaceFile(fileName: String): String {
        val safeName = File(fileName).name
        val direct = File(workspaceDir, safeName)
        if (direct.exists() && direct.isFile) {
            return runCatching { direct.readText(Charsets.UTF_8) }.getOrDefault("")
        }
        // Fallback: search nested subdirectories inside workspace in case uploaded zip had a wrapper folder
        val nested = workspaceDir.walkTopDown()
            .firstOrNull { it.isFile && it.name.equals(safeName, ignoreCase = true) }
        return if (nested != null) {
            runCatching { nested.readText(Charsets.UTF_8) }.getOrDefault("")
        } else {
            ""
        }
    }

    fun extractZipSafely(zipBytes: ByteArray, destDir: File): Result<List<String>> {
        return runCatching {
            if (!destDir.exists()) destDir.mkdirs()
            val canonicalBase = destDir.canonicalPath + File.separator
            val extractedFiles = mutableListOf<String>()
            var totalBytes = 0L

            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                var entry: ZipEntry? = zis.nextEntry
                while (entry != null) {
                    val entryName = entry.name
                    if (!entry.isDirectory && entryName.isNotBlank()) {
                        val lower = entryName.lowercase(Locale.US)
                        if (BLOCKED_EXTENSIONS.any { lower.endsWith(it) }) {
                            zis.closeEntry()
                            entry = zis.nextEntry
                            continue
                        }
                        val outFile = File(destDir, entryName)
                        val canonicalOut = outFile.canonicalPath
                        if (!canonicalOut.startsWith(canonicalBase)) {
                            throw SecurityException("Blocked unsafe archive path: $entryName")
                        }
                        outFile.parentFile?.mkdirs()
                        val buffer = ByteArray(4096)
                        outFile.outputStream().use { fos ->
                            var count = zis.read(buffer)
                            while (count != -1) {
                                totalBytes += count
                                if (totalBytes > MAX_ZIP_UNCOMPRESSED_BYTES) {
                                    throw IllegalStateException("Archive exceeds 15 MB safety limit")
                                }
                                fos.write(buffer, 0, count)
                                count = zis.read(buffer)
                            }
                        }
                        extractedFiles.add(entryName)
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            extractedFiles
        }
    }

    suspend fun publishToGitHub(
        settings: GitHubSettings,
        newVersion: String,
        requirementsText: String,
        pendingUpload: PendingUpload?,
        accessKeys: AccessKeys,
        onProgress: (String) -> Unit = {}
    ): Result<AppManifest> = withContext(Dispatchers.IO) {
        val repo = settings.repo.trim()
        val branch = settings.branch.trim()
        val pat = settings.pat.trim()

        if (!isValidRepo(repo)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid GitHub repo format. Expected owner/repo."))
        }
        if (!isValidBranch(branch)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid GitHub branch name."))
        }
        if (pat.isBlank() || pat == GitHubSettings.PAT_PLACEHOLDER) {
            return@withContext Result.failure(IllegalArgumentException("Enter your GitHub PAT in GitHub Settings and tap SAVE SETTINGS first."))
        }
        val cleanVersion = newVersion.trim().ifBlank { "v1.1" }

        runCatching {
            onProgress("Packaging app.zip...")
            val zipBytes = buildReleaseZip(pendingUpload, requirementsText)

            onProgress("Uploading app.zip to GitHub ($repo/$branch)...")
            putGitHubFile(
                repo = repo,
                branch = branch,
                pat = pat,
                path = "app.zip",
                contentBytes = zipBytes,
                commitMessage = "SIAM CODEX GLORY: Release $cleanVersion app.zip"
            )

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val stamp = System.currentTimeMillis().toString()
            val manifest = AppManifest(
                appName = "SIAM CODEX GLORY",
                version = cleanVersion,
                zipUrl = "https://raw.githubusercontent.com/$repo/$branch/app.zip",
                mainFile = "main.py",
                requirementsFile = "requirements.txt",
                updatedBy = "SIAM CODEX",
                lastUpdate = today,
                buildStamp = stamp
            )
            val manifestJson = JSONObject().apply {
                put("app_name", manifest.appName)
                put("version", manifest.version)
                put("zip_url", manifest.zipUrl)
                put("main_file", manifest.mainFile)
                put("requirements_file", manifest.requirementsFile)
                put("updated_by", manifest.updatedBy)
                put("last_update", manifest.lastUpdate)
                put("build_stamp", manifest.buildStamp)
            }.toString(2)

            onProgress("Updating manifest.json ($cleanVersion)...")
            putGitHubFile(
                repo = repo,
                branch = branch,
                pat = pat,
                path = "manifest.json",
                contentBytes = manifestJson.toByteArray(Charsets.UTF_8),
                commitMessage = "SIAM CODEX GLORY: Update manifest to $cleanVersion"
            )

            val keysJson = JSONObject().apply {
                put("user_keys", JSONArray(accessKeys.userKeys))
                put("admin_keys", JSONArray(accessKeys.adminKeys))
            }.toString(2)

            onProgress("Syncing keys.json...")
            putGitHubFile(
                repo = repo,
                branch = branch,
                pat = pat,
                path = "keys.json",
                contentBytes = keysJson.toByteArray(Charsets.UTF_8),
                commitMessage = "SIAM CODEX GLORY: Sync access keys"
            )

            // Ensure README.md exists on GitHub repo too
            val readmeSha = fetchFileSha("https://api.github.com/repos/$repo/contents/README.md", branch, pat)
            if (readmeSha == null) {
                runCatching {
                    putGitHubFile(
                        repo = repo,
                        branch = branch,
                        pat = pat,
                        path = "README.md",
                        contentBytes = "SIAM CODEX GLORY - Official App Database by SIAM CODEX\n".toByteArray(Charsets.UTF_8),
                        commitMessage = "SIAM CODEX GLORY: Add README.md"
                    )
                }
            }

            // Update local cache & workspace immediately
            cachedManifestFile.writeText(manifestJson)
            cachedKeysFile.writeText(keysJson)
            workspaceDir.listFiles()?.forEach { it.deleteRecursively() }
            extractZipSafely(zipBytes, workspaceDir)

            manifest
        }
    }

    suspend fun publishKeysOnly(
        settings: GitHubSettings,
        accessKeys: AccessKeys
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val repo = settings.repo.trim()
        val branch = settings.branch.trim()
        val pat = settings.pat.trim()

        if (!isValidRepo(repo) || !isValidBranch(branch)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid repository or branch settings."))
        }

        val keysJson = JSONObject().apply {
            put("user_keys", JSONArray(accessKeys.userKeys))
            put("admin_keys", JSONArray(accessKeys.adminKeys))
        }.toString(2)
        cachedKeysFile.writeText(keysJson)

        if (pat.isBlank() || pat == GitHubSettings.PAT_PLACEHOLDER) {
            return@withContext Result.success(Unit)
        }

        runCatching {
            putGitHubFile(
                repo = repo,
                branch = branch,
                pat = pat,
                path = "keys.json",
                contentBytes = keysJson.toByteArray(Charsets.UTF_8),
                commitMessage = "SIAM CODEX GLORY: Update user keys"
            )
        }
    }

    private fun buildReleaseZip(
        pendingUpload: PendingUpload?,
        requirementsText: String
    ): ByteArray {
        val baos = ByteArrayOutputStream()
        if (pendingUpload != null && pendingUpload.isZip) {
            val entries = linkedMapOf<String, ByteArray>()
            var foundRootMain = false
            var firstPyBytes: ByteArray? = null

            ZipInputStream(ByteArrayInputStream(pendingUpload.bytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name.trimStart('/')
                    val lower = name.lowercase(Locale.US)
                    if (!entry.isDirectory && name.isNotBlank() && !name.contains("..") &&
                        BLOCKED_EXTENSIONS.none { lower.endsWith(it) }
                    ) {
                        val bytes = zis.readBytes()
                        entries[name] = bytes
                        if (lower == "main.py") foundRootMain = true
                        if (lower.endsWith("main.py") && firstPyBytes == null) {
                            firstPyBytes = bytes
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            if (!foundRootMain && firstPyBytes != null) {
                entries["main.py"] = firstPyBytes!!
            }
            if (requirementsText.isNotBlank()) {
                entries["requirements.txt"] = requirementsText.toByteArray(Charsets.UTF_8)
            } else if (!entries.containsKey("requirements.txt")) {
                entries["requirements.txt"] = "requests>=2.31.0\n".toByteArray(Charsets.UTF_8)
            }
            ZipOutputStream(baos).use { zos ->
                entries.forEach { (name, data) ->
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(data)
                    zos.closeEntry()
                }
            }
            return baos.toByteArray()
        }

        val mainPyBytes = when {
            pendingUpload != null && !pendingUpload.isZip -> pendingUpload.bytes
            else -> {
                ensureWorkspaceInitialized()
                readWorkspaceFile("main.py").toByteArray(Charsets.UTF_8)
            }
        }
        val reqBytes = requirementsText.ifBlank {
            readWorkspaceFile("requirements.txt").ifBlank { "requests>=2.31.0\n" }
        }.toByteArray(Charsets.UTF_8)

        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("main.py"))
            zos.write(mainPyBytes)
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("requirements.txt"))
            zos.write(reqBytes)
            zos.closeEntry()
        }
        return baos.toByteArray()
    }

    private fun putGitHubFile(
        repo: String,
        branch: String,
        pat: String,
        path: String,
        contentBytes: ByteArray,
        commitMessage: String
    ) {
        val apiUrl = "https://api.github.com/repos/$repo/contents/$path"
        val existingSha = fetchFileSha(apiUrl, branch, pat)

        val payload = JSONObject().apply {
            put("message", commitMessage)
            put("content", Base64.encodeToString(contentBytes, Base64.NO_WRAP))
            put("branch", branch)
            if (existingSha != null) {
                put("sha", existingSha)
            }
        }

        val request = Request.Builder()
            .url(apiUrl)
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SiamCodexGlory-Android/1.0")
            .put(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val errDetail = runCatching {
                    JSONObject(response.body?.string().orEmpty()).optString("message")
                }.getOrDefault("")
                throw IllegalStateException(
                    "GitHub API error (${response.code}) for $path${if (errDetail.isNotBlank()) ": $errDetail" else ""}"
                )
            }
        }
    }

    private fun fetchFileSha(apiUrl: String, branch: String, pat: String): String? {
        val request = Request.Builder()
            .url("$apiUrl?ref=$branch")
            .header("Authorization", "Bearer $pat")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "SiamCodexGlory-Android/1.0")
            .get()
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string().orEmpty()
                JSONObject(body).optString("sha").takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadFallbackManifest(): AppManifest {
        if (cachedManifestFile.exists()) {
            runCatching { return parseManifest(cachedManifestFile.readText()) }
        }
        return runCatching {
            val text = context.assets.open("manifest.json").bufferedReader().use { it.readText() }
            parseManifest(text)
        }.getOrDefault(AppManifest())
    }

    private fun loadFallbackKeys(): AccessKeys {
        if (cachedKeysFile.exists()) {
            runCatching { return parseKeys(cachedKeysFile.readText()) }
        }
        return runCatching {
            val text = context.assets.open("keys.json").bufferedReader().use { it.readText() }
            parseKeys(text)
        }.getOrDefault(AccessKeys())
    }

    private fun parseManifest(jsonText: String): AppManifest {
        val obj = JSONObject(jsonText)
        return AppManifest(
            appName = obj.optString("app_name", "SIAM CODEX GLORY"),
            version = obj.optString("version", "v1.0"),
            zipUrl = obj.optString(
                "zip_url",
                "https://raw.githubusercontent.com/Siam-codex/glory-app-detabase/main/app.zip"
            ),
            mainFile = obj.optString("main_file", "main.py"),
            requirementsFile = obj.optString("requirements_file", "requirements.txt"),
            updatedBy = obj.optString("updated_by", "SIAM CODEX"),
            lastUpdate = obj.optString("last_update", "2026-01-01"),
            buildStamp = obj.optString("build_stamp", obj.optString("version", "v1.0"))
        )
    }

    private fun parseKeys(jsonText: String): AccessKeys {
        val obj = JSONObject(jsonText)
        val userArr = obj.optJSONArray("user_keys") ?: JSONArray()
        val adminArr = obj.optJSONArray("admin_keys") ?: JSONArray()
        val users = buildList {
            for (i in 0 until userArr.length()) {
                val item = userArr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
        val admins = buildList {
            for (i in 0 until adminArr.length()) {
                val item = adminArr.optString(i).trim()
                if (item.isNotBlank()) add(item)
            }
        }
        return AccessKeys(
            userKeys = users.ifEmpty { listOf("X4QM") },
            adminKeys = admins.ifEmpty { listOf("SIAM ADMIN") }
        )
    }
}
