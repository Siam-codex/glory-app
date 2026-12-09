package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.siamDataStore by preferencesDataStore(name = "siam_codex_prefs")

class LocalPreferences(private val context: Context) {

    private object Keys {
        val LAST_LOGIN_KEY = stringPreferencesKey("last_login_key")
        val INSTALLED_VERSION = stringPreferencesKey("installed_version")
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val GITHUB_BRANCH = stringPreferencesKey("github_branch")
        val ENCRYPTED_PAT = stringPreferencesKey("encrypted_pat")
        val LAST_UPDATE_TIME = stringPreferencesKey("last_update_time")
        val INSTALLED_BUILD_STAMP = stringPreferencesKey("installed_build_stamp")
    }

    val githubSettingsFlow: Flow<GitHubSettings> = context.siamDataStore.data.map { prefs ->
        val rawEncryptedPat = prefs[Keys.ENCRYPTED_PAT].orEmpty()
        GitHubSettings(
            repo = prefs[Keys.GITHUB_REPO]?.takeIf { it.isNotBlank() }
                ?: GitHubSettings.DEFAULT_REPO,
            branch = prefs[Keys.GITHUB_BRANCH]?.takeIf { it.isNotBlank() }
                ?: GitHubSettings.DEFAULT_BRANCH,
            pat = CryptoHelper.decrypt(rawEncryptedPat)
        )
    }

    suspend fun getGitHubSettings(): GitHubSettings = githubSettingsFlow.first()

    suspend fun saveGitHubSettings(repo: String, branch: String, pat: String) {
        val sanitizedPat = if (pat.trim() == GitHubSettings.PAT_PLACEHOLDER) "" else pat.trim()
        context.siamDataStore.edit { prefs ->
            prefs[Keys.GITHUB_REPO] = repo.trim().ifBlank { GitHubSettings.DEFAULT_REPO }
            prefs[Keys.GITHUB_BRANCH] = branch.trim().ifBlank { GitHubSettings.DEFAULT_BRANCH }
            prefs[Keys.ENCRYPTED_PAT] = CryptoHelper.encrypt(sanitizedPat)
        }
    }

    suspend fun getSavedLoginKey(): String {
        return context.siamDataStore.data.first()[Keys.LAST_LOGIN_KEY].orEmpty()
    }

    suspend fun saveLoginKey(key: String) {
        context.siamDataStore.edit { prefs ->
            prefs[Keys.LAST_LOGIN_KEY] = key.trim()
        }
    }

    suspend fun clearLoginKey() {
        context.siamDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_LOGIN_KEY)
        }
    }

    suspend fun getInstalledVersion(): String {
        return context.siamDataStore.data.first()[Keys.INSTALLED_VERSION].orEmpty()
    }

    suspend fun getInstalledBuildStamp(): String {
        return context.siamDataStore.data.first()[Keys.INSTALLED_BUILD_STAMP].orEmpty()
    }

    suspend fun saveInstalledVersion(version: String, buildStamp: String = "") {
        context.siamDataStore.edit { prefs ->
            prefs[Keys.INSTALLED_VERSION] = version
            if (buildStamp.isNotBlank()) {
                prefs[Keys.INSTALLED_BUILD_STAMP] = buildStamp
            }
        }
    }

    suspend fun clearInstalledVersion() {
        context.siamDataStore.edit { prefs ->
            prefs.remove(Keys.INSTALLED_VERSION)
            prefs.remove(Keys.INSTALLED_BUILD_STAMP)
        }
    }

    suspend fun getLastUpdateTime(): String {
        return context.siamDataStore.data.first()[Keys.LAST_UPDATE_TIME].orEmpty()
    }

    suspend fun saveLastUpdateTime(timestamp: String) {
        context.siamDataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_TIME] = timestamp
        }
    }
}
