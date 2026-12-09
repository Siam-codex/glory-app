package com.example.data

data class AppManifest(
    val appName: String = "SIAM CODEX GLORY",
    val version: String = "v1.0",
    val zipUrl: String = "https://raw.githubusercontent.com/Siam-codex/glory-app-detabase/main/app.zip",
    val mainFile: String = "main.py",
    val requirementsFile: String = "requirements.txt",
    val updatedBy: String = "SIAM CODEX",
    val lastUpdate: String = "2026-01-01",
    val buildStamp: String = "1"
)

data class WorkspaceSummary(
    val fileCount: Int = 0,
    val totalBytes: Long = 0L,
    val fileNames: List<String> = emptyList()
)

data class AccessKeys(
    val userKeys: List<String> = listOf("X4QM"),
    val adminKeys: List<String> = listOf("SIAM ADMIN")
)

data class GitHubSettings(
    val repo: String = DEFAULT_REPO,
    val branch: String = DEFAULT_BRANCH,
    val pat: String = ""
) {
    companion object {
        const val DEFAULT_REPO = "Siam-codex/glory-app-detabase"
        const val DEFAULT_BRANCH = "main"
        const val PAT_PLACEHOLDER = "[YOUR_GITHUB_PAT_HERE]"
    }
}

enum class LoginRole {
    USER,
    ADMIN
}

enum class LogLevel {
    SYSTEM,
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
    PROMPT,
    INPUT
}

data class ConsoleLogEntry(
    val id: Long,
    val text: String,
    val level: LogLevel
)

enum class RunnerState {
    IDLE,
    CHECKING_UPDATE,
    DOWNLOADING,
    RUNNING,
    AWAITING_INPUT
}

data class PendingUpload(
    val fileName: String,
    val isZip: Boolean,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingUpload) return false
        return fileName == other.fileName && isZip == other.isZip && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + isZip.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

data class FetchResult<T>(
    val data: T,
    val fromGitHub: Boolean,
    val note: String? = null
)
