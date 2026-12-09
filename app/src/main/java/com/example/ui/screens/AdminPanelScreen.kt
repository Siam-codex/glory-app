package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.GitHubSettings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SiamColors
import com.example.viewmodel.SiamUiState
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    uiState: SiamUiState,
    onSaveGitHubSettings: (repo: String, branch: String, pat: String) -> Unit,
    onTestGitHubConnection: (repo: String, branch: String, pat: String) -> Unit,
    onSyncFromGitHub: () -> Unit,
    onFilePicked: (android.net.Uri) -> Unit,
    onClearPendingUpload: () -> Unit,
    onVersionChange: (String) -> Unit,
    onBumpVersion: () -> Unit,
    onRequirementsChange: (String) -> Unit,
    onSaveAndPublish: () -> Unit,
    onCreateUserKey: (String) -> Unit,
    onDeleteUserKey: (String) -> Unit,
    onOpenConsole: () -> Unit,
    onLogout: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current

    var repoInput by rememberSaveable { mutableStateOf(uiState.githubSettings.repo) }
    var branchInput by rememberSaveable { mutableStateOf(uiState.githubSettings.branch) }
    var patInput by rememberSaveable { mutableStateOf(uiState.githubSettings.pat) }
    var showPat by rememberSaveable { mutableStateOf(false) }
    var newKeyInput by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(uiState.githubSettings) {
        repoInput = uiState.githubSettings.repo
        branchInput = uiState.githubSettings.branch
        if (patInput.isEmpty() && uiState.githubSettings.pat.isNotEmpty()) {
            patInput = uiState.githubSettings.pat
        }
    }

    // Zero-permission Android Storage Access Framework document picker (API 23-36 compliant)
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onFilePicked(uri)
        }
    }

    Scaffold(
        containerColor = SiamColors.DeepNavy,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_panel_screen")
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val isExpanded = maxWidth >= 760.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 980.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AdminTopBar(
                        onOpenConsole = onOpenConsole,
                        onLogout = onLogout
                    )

                    AnimatedVisibility(visible = !uiState.adminStatusMessage.isNullOrBlank()) {
                        val accent = if (uiState.adminIsError) SiamColors.NeonRed else SiamColors.NeonGreen
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.2.dp, accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (uiState.adminIsError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = uiState.adminStatusMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SiamColors.PureWhite
                                )
                            }
                        }
                    }

                    // Section 6: All Users Status Dashboard
                    SectionCard(
                        title = stringResource(id = R.string.admin_section_status),
                        icon = Icons.Filled.People,
                        accent = SiamColors.NeonGreen
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusMetricBox(
                                label = stringResource(id = R.string.admin_stat_online),
                                value = "${uiState.accessKeys.userKeys.size} keys",
                                valueColor = SiamColors.NeonGreen,
                                modifier = Modifier.weight(1f)
                            )
                            StatusMetricBox(
                                label = stringResource(id = R.string.admin_stat_version),
                                value = uiState.manifest.version,
                                valueColor = SiamColors.NeonBlue,
                                modifier = Modifier.weight(1f)
                            )
                            StatusMetricBox(
                                label = stringResource(id = R.string.admin_stat_last_update),
                                value = uiState.lastSyncTime,
                                valueColor = SiamColors.WarmGold,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onSyncFromGitHub,
                            enabled = !uiState.isSyncingAdmin,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SiamColors.NeonBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_sync_button")
                        ) {
                            if (uiState.isSyncingAdmin) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = SiamColors.NeonBlue,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = null,
                                    tint = SiamColors.NeonBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = stringResource(id = R.string.admin_btn_refresh_repo),
                                color = SiamColors.NeonBlue,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (isExpanded) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                GitHubSettingsSection(
                                    repoInput = repoInput,
                                    onRepoChange = { repoInput = it },
                                    branchInput = branchInput,
                                    onBranchChange = { branchInput = it },
                                    patInput = patInput,
                                    onPatChange = { patInput = it },
                                    showPat = showPat,
                                    onToggleShowPat = { showPat = !showPat },
                                    isTestingConnection = uiState.isTestingConnection,
                                    onSave = { onSaveGitHubSettings(repoInput, branchInput, patInput) },
                                    onTestConnection = { onTestGitHubConnection(repoInput, branchInput, patInput) }
                                )
                                UserKeysSection(
                                    userKeys = uiState.accessKeys.userKeys,
                                    newKeyInput = newKeyInput,
                                    onNewKeyInputChange = { newKeyInput = it },
                                    onCreateKey = {
                                        onCreateUserKey(newKeyInput)
                                        newKeyInput = ""
                                    },
                                    onDeleteKey = onDeleteUserKey,
                                    onCopyKey = { key ->
                                        clipboardManager.setText(AnnotatedString(key))
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Copied key: $key")
                                        }
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ReleasePackageSection(
                                    uiState = uiState,
                                    onPickFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                                    onClearUpload = onClearPendingUpload,
                                    onVersionChange = onVersionChange,
                                    onBumpVersion = onBumpVersion,
                                    onRequirementsChange = onRequirementsChange,
                                    onPublish = onSaveAndPublish
                                )
                            }
                        }
                    } else {
                        GitHubSettingsSection(
                            repoInput = repoInput,
                            onRepoChange = { repoInput = it },
                            branchInput = branchInput,
                            onBranchChange = { branchInput = it },
                            patInput = patInput,
                            onPatChange = { patInput = it },
                            showPat = showPat,
                            onToggleShowPat = { showPat = !showPat },
                            isTestingConnection = uiState.isTestingConnection,
                            onSave = { onSaveGitHubSettings(repoInput, branchInput, patInput) },
                            onTestConnection = { onTestGitHubConnection(repoInput, branchInput, patInput) }
                        )

                        ReleasePackageSection(
                            uiState = uiState,
                            onPickFile = { filePickerLauncher.launch(arrayOf("*/*")) },
                            onClearUpload = onClearPendingUpload,
                            onVersionChange = onVersionChange,
                            onBumpVersion = onBumpVersion,
                            onRequirementsChange = onRequirementsChange,
                            onPublish = onSaveAndPublish
                        )

                        UserKeysSection(
                            userKeys = uiState.accessKeys.userKeys,
                            newKeyInput = newKeyInput,
                            onNewKeyInputChange = { newKeyInput = it },
                            onCreateKey = {
                                onCreateUserKey(newKeyInput)
                                newKeyInput = ""
                            },
                            onDeleteKey = onDeleteUserKey,
                            onCopyKey = { key ->
                                clipboardManager.setText(AnnotatedString(key))
                                scope.launch {
                                    snackbarHostState.showSnackbar("Copied key: $key")
                                }
                            }
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.footer_admin_only),
                            style = MaterialTheme.typography.labelSmall,
                            color = SiamColors.WarmGold
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = stringResource(id = R.string.footer_made_by),
                            style = MaterialTheme.typography.labelSmall,
                            color = SiamColors.SlateGrey
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminTopBar(
    onOpenConsole: () -> Unit,
    onLogout: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SiamColors.SurfaceNavy,
        border = BorderStroke(1.3.dp, SiamColors.BrandRingBrush),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.siam_codex_badge),
                    contentDescription = stringResource(id = R.string.cd_app_logo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(2.dp, SiamColors.BrandRingBrush, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(id = R.string.admin_header_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        ),
                        color = SiamColors.PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(id = R.string.brand_subtitle_runner),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SiamColors.NeonBlue
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenConsole,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("admin_open_console_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = stringResource(id = R.string.admin_btn_open_console),
                        tint = SiamColors.NeonGreen
                    )
                }
                IconButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("admin_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(id = R.string.cd_logout),
                        tint = SiamColors.NeonRed
                    )
                }
            }
        }
    }
}

@Composable
private fun GitHubSettingsSection(
    repoInput: String,
    onRepoChange: (String) -> Unit,
    branchInput: String,
    onBranchChange: (String) -> Unit,
    patInput: String,
    onPatChange: (String) -> Unit,
    showPat: Boolean,
    onToggleShowPat: () -> Unit,
    isTestingConnection: Boolean,
    onSave: () -> Unit,
    onTestConnection: () -> Unit
) {
    SectionCard(
        title = stringResource(id = R.string.admin_section_github),
        icon = Icons.Filled.Settings,
        accent = SiamColors.NeonBlue
    ) {
        OutlinedTextField(
            value = patInput,
            onValueChange = onPatChange,
            singleLine = true,
            label = { Text(stringResource(id = R.string.admin_pat_label)) },
            placeholder = {
                Text(
                    text = GitHubSettings.PAT_PLACEHOLDER,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.SlateGrey
                )
            },
            visualTransformation = if (showPat) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = onToggleShowPat) {
                    Icon(
                        imageVector = if (showPat) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = null,
                        tint = SiamColors.NeonBlue
                    )
                }
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                color = SiamColors.PureWhite
            ),
            colors = adminTextFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_pat_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = repoInput,
                onValueChange = onRepoChange,
                singleLine = true,
                label = { Text(stringResource(id = R.string.admin_repo_label)) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.PureWhite
                ),
                colors = adminTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.6f)
                    .testTag("admin_repo_input")
            )
            OutlinedTextField(
                value = branchInput,
                onValueChange = onBranchChange,
                singleLine = true,
                label = { Text(stringResource(id = R.string.admin_branch_label)) },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.PureWhite
                ),
                colors = adminTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(0.8f)
                    .testTag("admin_branch_input")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, SiamColors.NeonBlue),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiamColors.NeonBlue.copy(alpha = 0.18f),
                    contentColor = SiamColors.PureWhite
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_save_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Save,
                    contentDescription = null,
                    tint = SiamColors.NeonBlue,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "SAVE",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onTestConnection,
                enabled = !isTestingConnection,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, SiamColors.NeonGreen),
                modifier = Modifier
                    .weight(1.25f)
                    .height(48.dp)
                    .testTag("admin_test_connection_button")
            ) {
                if (isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = SiamColors.NeonGreen,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = SiamColors.NeonGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "TEST PAT",
                    color = SiamColors.NeonGreen,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun ReleasePackageSection(
    uiState: SiamUiState,
    onPickFile: () -> Unit,
    onClearUpload: () -> Unit,
    onVersionChange: (String) -> Unit,
    onBumpVersion: () -> Unit,
    onRequirementsChange: (String) -> Unit,
    onPublish: () -> Unit
) {
    SectionCard(
        title = stringResource(id = R.string.admin_section_upload),
        icon = Icons.Filled.FolderZip,
        accent = SiamColors.NeonPurple
    ) {
        // Storage Access Status pill (Play Policy compliant SAF document picker)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = SiamColors.NeonGreen.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, SiamColors.NeonGreen.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.SdStorage,
                    contentDescription = null,
                    tint = SiamColors.NeonGreen,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Storage Document Access Ready (Android 6–16) — Pick main.py or app.zip directly from device",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.sp),
                    color = SiamColors.SoftWhite
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedButton(
            onClick = onPickFile,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.3.dp, SiamColors.NeonPurple),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("admin_upload_file_button")
        ) {
            Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = null,
                tint = SiamColors.NeonPurple,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.admin_btn_upload_file),
                color = SiamColors.PureWhite,
                style = MaterialTheme.typography.labelLarge
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val upload = uiState.pendingUpload
        if (upload != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SiamColors.NeonPurple.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, SiamColors.NeonPurple.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${upload.fileName} (${upload.bytes.size} bytes)",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = SiamColors.PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearUpload, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = null,
                            tint = SiamColors.NeonRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Text(
                text = stringResource(id = R.string.admin_no_file_selected),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = SiamColors.SlateGrey
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Section 3: Version Input + 1-tap +0.1 version bump
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = uiState.adminVersionInput,
                onValueChange = onVersionChange,
                singleLine = true,
                label = { Text(stringResource(id = R.string.admin_section_version)) },
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.admin_version_placeholder),
                        color = SiamColors.SlateGrey
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.NeonBlue,
                    fontWeight = FontWeight.Bold
                ),
                colors = adminTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_version_input")
            )
            OutlinedButton(
                onClick = onBumpVersion,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, SiamColors.NeonBlue),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("admin_bump_version_button")
            ) {
                Text(
                    text = "+0.1",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = SiamColors.NeonBlue
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Section 4: Requirements Text Area
        OutlinedTextField(
            value = uiState.adminRequirementsInput,
            onValueChange = onRequirementsChange,
            minLines = 4,
            maxLines = 8,
            label = { Text(stringResource(id = R.string.admin_section_requirements)) },
            placeholder = {
                Text(
                    text = stringResource(id = R.string.admin_requirements_placeholder),
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.SlateGrey
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Code,
                    contentDescription = null,
                    tint = SiamColors.NeonBlue
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                color = SiamColors.SoftWhite
            ),
            colors = adminTextFieldColors(),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_requirements_input")
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onPublish,
            enabled = !uiState.isPublishing,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, SiamColors.NeonGreen),
            colors = ButtonDefaults.buttonColors(
                containerColor = SiamColors.NeonGreen.copy(alpha = 0.22f),
                contentColor = SiamColors.PureWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("admin_publish_button")
        ) {
            if (uiState.isPublishing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = SiamColors.NeonGreen,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = uiState.publishProgress.ifBlank { "PUBLISHING TO GITHUB…" },
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = SiamColors.NeonGreen,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(id = R.string.admin_btn_save_publish),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        letterSpacing = 1.4.sp
                    ),
                    color = SiamColors.NeonGreen
                )
            }
        }
    }
}

@Composable
private fun UserKeysSection(
    userKeys: List<String>,
    newKeyInput: String,
    onNewKeyInputChange: (String) -> Unit,
    onCreateKey: () -> Unit,
    onDeleteKey: (String) -> Unit,
    onCopyKey: (String) -> Unit
) {
    SectionCard(
        title = stringResource(id = R.string.admin_section_keys),
        icon = Icons.Filled.Key,
        accent = SiamColors.WarmGold
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = newKeyInput,
                onValueChange = onNewKeyInputChange,
                singleLine = true,
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.admin_new_key_placeholder),
                        fontSize = 12.sp,
                        color = SiamColors.SlateGrey
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = SiamColors.PureWhite
                ),
                colors = adminTextFieldColors(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("admin_new_key_input")
            )
            Button(
                onClick = onCreateKey,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.2.dp, SiamColors.WarmGold),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiamColors.WarmGold.copy(alpha = 0.18f),
                    contentColor = SiamColors.WarmGold
                ),
                modifier = Modifier
                    .height(54.dp)
                    .testTag("admin_create_key_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "NEW KEY",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (userKeys.isEmpty()) {
            Text(
                text = "No user keys configured yet. Tap NEW KEY to create one.",
                style = MaterialTheme.typography.bodyMedium,
                color = SiamColors.SlateGrey
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                userKeys.forEach { key ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SiamColors.ConsoleBlack,
                        border = BorderStroke(1.dp, SiamColors.MutedBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(SiamColors.NeonGreen)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = key,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = SiamColors.PureWhite
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onCopyKey(key) },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = stringResource(id = R.string.console_btn_copy_log),
                                        tint = SiamColors.NeonBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteKey(key) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("delete_key_$key")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = stringResource(id = R.string.admin_btn_delete_key),
                                        tint = SiamColors.NeonRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SiamColors.SurfaceNavy,
        border = BorderStroke(1.1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.sp),
                    color = accent
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun StatusMetricBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SiamColors.ConsoleBlack,
        border = BorderStroke(1.dp, SiamColors.MutedBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SiamColors.SlateGrey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = valueColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun adminTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = SiamColors.NeonBlue,
    unfocusedBorderColor = SiamColors.MutedBorder,
    focusedContainerColor = SiamColors.ConsoleBlack,
    unfocusedContainerColor = SiamColors.ConsoleBlack,
    focusedLabelColor = SiamColors.NeonBlue,
    unfocusedLabelColor = SiamColors.SlateGrey,
    cursorColor = SiamColors.NeonBlue
)
