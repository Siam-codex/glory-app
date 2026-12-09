package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConsoleLogEntry
import com.example.data.LoginRole
import com.example.data.RunnerState
import com.example.data.WorkspaceSummary
import com.example.ui.components.FloatingConsoleOverlay
import com.example.ui.components.logLevelColor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SiamColors
import com.example.viewmodel.SiamUiState
import kotlinx.coroutines.launch

@Composable
fun ConsoleScreen(
    uiState: SiamUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onSubmitInput: (String) -> Unit,
    onGetLogsText: () -> String,
    onClearWorkspace: () -> Unit,
    onEnterFloating: () -> Unit,
    onMinimizeFloating: () -> Unit,
    onExpandFloating: () -> Unit,
    onCloseFloating: () -> Unit,
    onOpenAdminPanel: (() -> Unit)?,
    onLogout: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val copiedMsg = stringResource(id = R.string.console_copied_snackbar)
    var inputText by rememberSaveable { mutableStateOf("") }
    var showStorageDialog by remember { mutableStateOf(false) }

    val isRegionPrompt = uiState.runnerState == RunnerState.AWAITING_INPUT &&
        (uiState.activePrompt?.contains("choice", ignoreCase = true) == true ||
            uiState.activePrompt?.contains("Region", ignoreCase = true) == true)

    Scaffold(
        containerColor = SiamColors.DeepNavy,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        modifier = Modifier
            .fillMaxSize()
            .testTag("console_screen")
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (uiState.isFloatingMode) 0.22f else 1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val isWideLandscape = maxWidth >= 680.dp && maxHeight < 560.dp

                Column(modifier = Modifier.fillMaxSize()) {
                    ConsoleTopBar(
                        runnerState = uiState.runnerState,
                        installedVersion = uiState.installedVersion.ifBlank { uiState.manifest.version },
                        isAdmin = uiState.loggedInRole == LoginRole.ADMIN,
                        onOpenStorageDialog = { showStorageDialog = true },
                        onOpenAdminPanel = onOpenAdminPanel,
                        onLogout = onLogout
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (isWideLandscape) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiveConsoleCard(
                                logs = uiState.logs,
                                runnerState = uiState.runnerState,
                                modifier = Modifier
                                    .weight(1.65f)
                                    .fillMaxHeight()
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                ConsoleActionButtons(
                                    runnerState = uiState.runnerState,
                                    onStart = onStart,
                                    onStop = onStop,
                                    onRestart = onRestart,
                                    onCopyLog = {
                                        val all = onGetLogsText()
                                        clipboardManager.setText(AnnotatedString(all))
                                        scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                                    },
                                    onFloating = onEnterFloating
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RegionQuickReplyRow(
                                        visible = isRegionPrompt,
                                        onSelectRegion = { code -> onSubmitInput(code) }
                                    )
                                    ConsoleInputBar(
                                        value = inputText,
                                        onValueChange = { inputText = it },
                                        isAwaitingInput = uiState.runnerState == RunnerState.AWAITING_INPUT,
                                        activePrompt = uiState.activePrompt,
                                        onSend = {
                                            onSubmitInput(inputText)
                                            inputText = ""
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LiveConsoleCard(
                            logs = uiState.logs,
                            runnerState = uiState.runnerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        ConsoleActionButtons(
                            runnerState = uiState.runnerState,
                            onStart = onStart,
                            onStop = onStop,
                            onRestart = onRestart,
                            onCopyLog = {
                                val all = onGetLogsText()
                                clipboardManager.setText(AnnotatedString(all))
                                scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                            },
                            onFloating = onEnterFloating
                        )

                        AnimatedVisibility(visible = isRegionPrompt) {
                            RegionQuickReplyRow(
                                visible = true,
                                onSelectRegion = { code -> onSubmitInput(code) },
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        ConsoleInputBar(
                            value = inputText,
                            onValueChange = { inputText = it },
                            isAwaitingInput = uiState.runnerState == RunnerState.AWAITING_INPUT,
                            activePrompt = uiState.activePrompt,
                            onSend = {
                                onSubmitInput(inputText)
                                inputText = ""
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = stringResource(id = R.string.footer_made_by),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = SiamColors.SlateGrey,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (uiState.isFloatingMode) {
                FloatingConsoleOverlay(
                    logs = uiState.logs,
                    runnerState = uiState.runnerState,
                    isMinimized = uiState.isFloatingMinimized,
                    onStart = onStart,
                    onStop = onStop,
                    onSubmitInput = onSubmitInput,
                    onMinimize = onMinimizeFloating,
                    onExpand = onExpandFloating,
                    onCloseToFullScreen = onCloseFloating
                )
            }
        }
    }

    if (showStorageDialog) {
        WorkspaceStorageDialog(
            summary = uiState.workspaceSummary,
            installedVersion = uiState.installedVersion.ifBlank { "Not synced yet" },
            onClearCache = {
                onClearWorkspace()
                showStorageDialog = false
            },
            onDismiss = { showStorageDialog = false }
        )
    }
}

@Composable
private fun RegionQuickReplyRow(
    visible: Boolean,
    onSelectRegion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = { onSelectRegion("1") },
            shape = RoundedCornerShape(12.dp),
            color = SiamColors.NeonGreen.copy(alpha = 0.16f),
            border = BorderStroke(1.2.dp, SiamColors.NeonGreen),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("quick_region_bd")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "1) Bangladesh (BD)",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = SiamColors.NeonGreen
                )
            }
        }
        Surface(
            onClick = { onSelectRegion("2") },
            shape = RoundedCornerShape(12.dp),
            color = SiamColors.NeonBlue.copy(alpha = 0.16f),
            border = BorderStroke(1.2.dp, SiamColors.NeonBlue),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .testTag("quick_region_ind")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = "2) India (IND)",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = SiamColors.NeonBlue
                )
            }
        }
    }
}

@Composable
private fun WorkspaceStorageDialog(
    summary: WorkspaceSummary,
    installedVersion: String,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SiamColors.SurfaceNavy,
        titleContentColor = SiamColors.PureWhite,
        textContentColor = SiamColors.SoftWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.SdStorage,
                    contentDescription = null,
                    tint = SiamColors.NeonBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "App Storage & Workspace",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SiamColors.NeonGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SiamColors.NeonGreen.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Private App Storage: ACTIVE (No broad device permissions required on Android 6–16)",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = SiamColors.NeonGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "Installed Version: $installedVersion",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = SiamColors.NeonBlue
                )
                Text(
                    text = "Workspace Files (${summary.fileCount}): ${summary.fileNames.joinToString(", ").ifBlank { "Empty" }}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = SiamColors.SoftWhite
                )
                Text(
                    text = "Storage Used: ${(summary.totalBytes / 1024.0).let { String.format("%.1f KB", it) }}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = SiamColors.SlateGrey
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onClearCache,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SiamColors.NeonRed.copy(alpha = 0.2f),
                    contentColor = SiamColors.NeonRed
                ),
                border = BorderStroke(1.dp, SiamColors.NeonRed)
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear & Re-Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = SiamColors.NeonBlue)
            }
        }
    )
}

@Composable
private fun ConsoleTopBar(
    runnerState: RunnerState,
    installedVersion: String,
    isAdmin: Boolean,
    onOpenStorageDialog: () -> Unit,
    onOpenAdminPanel: (() -> Unit)?,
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
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                        .size(42.dp)
                        .clip(CircleShape)
                        .border(2.dp, SiamColors.BrandRingBrush, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = stringResource(id = R.string.brand_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        ),
                        color = SiamColors.PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SiamColors.ConsoleBlack,
                            border = BorderStroke(0.8.dp, SiamColors.NeonBlue.copy(alpha = 0.75f))
                        ) {
                            Text(
                                text = stringResource(id = R.string.brand_subtitle_runner),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = SiamColors.NeonBlue,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SiamColors.NeonRed.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, SiamColors.NeonRed.copy(alpha = 0.7f))
                        ) {
                            Text(
                                text = installedVersion,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = SiamColors.PureWhite,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                val statusColor = when (runnerState) {
                    RunnerState.IDLE -> SiamColors.NeonGreen
                    RunnerState.CHECKING_UPDATE, RunnerState.DOWNLOADING -> SiamColors.WarmGold
                    RunnerState.RUNNING, RunnerState.AWAITING_INPUT -> SiamColors.NeonGreen
                }
                val statusLabel = when (runnerState) {
                    RunnerState.IDLE -> stringResource(id = R.string.status_ready)
                    RunnerState.CHECKING_UPDATE, RunnerState.DOWNLOADING -> stringResource(id = R.string.status_updating)
                    RunnerState.RUNNING, RunnerState.AWAITING_INPUT -> stringResource(id = R.string.status_ready)
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = SiamColors.ConsoleBlack,
                    border = BorderStroke(1.dp, SiamColors.NeonGreen.copy(alpha = 0.7f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = SiamColors.SoftWhite
                        )
                    }
                }

                IconButton(
                    onClick = onOpenStorageDialog,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("console_storage_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SdStorage,
                        contentDescription = "App Storage Status",
                        tint = SiamColors.NeonBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isAdmin && onOpenAdminPanel != null) {
                    IconButton(
                        onClick = onOpenAdminPanel,
                        modifier = Modifier
                            .size(42.dp)
                            .testTag("switch_to_admin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = stringResource(id = R.string.admin_header_title),
                            tint = SiamColors.WarmGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onLogout,
                    modifier = Modifier
                        .size(42.dp)
                        .testTag("console_logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = stringResource(id = R.string.cd_logout),
                        tint = SiamColors.NeonRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveConsoleCard(
    logs: List<ConsoleLogEntry>,
    runnerState: RunnerState,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) {
            listState.animateScrollToItem(logs.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = SiamColors.ConsoleBlack,
        border = BorderStroke(1.4.dp, SiamColors.NeonBlue),
        modifier = modifier.testTag("live_console_box")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SiamColors.SurfaceNavy.copy(alpha = 0.85f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SiamColors.NeonRed))
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SiamColors.WarmGold))
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SiamColors.NeonGreen))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(id = R.string.console_header_title),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            letterSpacing = 1.6.sp
                        ),
                        color = SiamColors.PureWhite
                    )
                }

                val isActive = runnerState != RunnerState.IDLE
                val rightLabel = when (runnerState) {
                    RunnerState.IDLE -> stringResource(id = R.string.status_idle)
                    RunnerState.CHECKING_UPDATE, RunnerState.DOWNLOADING -> stringResource(id = R.string.status_updating)
                    RunnerState.RUNNING -> stringResource(id = R.string.status_running)
                    RunnerState.AWAITING_INPUT -> "INPUT REQUIRED"
                }
                val badgeColor = when (runnerState) {
                    RunnerState.IDLE -> SiamColors.SlateGrey
                    RunnerState.AWAITING_INPUT -> SiamColors.WarmGold
                    else -> SiamColors.NeonGreen
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = if (isActive) 0.16f else 0.08f),
                    border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = rightLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = badgeColor,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                            .testTag("console_running_indicator")
                    )
                }
            }

            HorizontalDivider(color = SiamColors.NeonBlue.copy(alpha = 0.35f), thickness = 1.dp)

            if (logs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Text(
                        text = stringResource(id = R.string.console_empty_hint),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = SiamColors.SlateGrey
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(logs, key = { it.id }) { entry ->
                        Text(
                            text = entry.text,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = logLevelColor(entry.level)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleActionButtons(
    runnerState: RunnerState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    onCopyLog: () -> Unit,
    onFloating: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NeonActionButton(
                label = stringResource(id = R.string.console_btn_start),
                accentColor = SiamColors.NeonGreen,
                icon = Icons.Filled.PlayArrow,
                enabled = runnerState == RunnerState.IDLE,
                onClick = onStart,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_start")
            )
            NeonActionButton(
                label = stringResource(id = R.string.console_btn_stop),
                accentColor = SiamColors.NeonRed,
                icon = Icons.Filled.Stop,
                enabled = runnerState != RunnerState.IDLE,
                onClick = onStop,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_stop")
            )
            NeonActionButton(
                label = stringResource(id = R.string.console_btn_restart),
                accentColor = SiamColors.NeonBlue,
                icon = Icons.Filled.Refresh,
                enabled = true,
                onClick = onRestart,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_restart")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NeonActionButton(
                label = stringResource(id = R.string.console_btn_copy_log),
                accentColor = SiamColors.SlateGrey,
                icon = Icons.Filled.ContentCopy,
                enabled = true,
                onClick = onCopyLog,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_copy_log")
            )
            NeonActionButton(
                label = stringResource(id = R.string.console_btn_floating),
                accentColor = SiamColors.NeonPurple,
                icon = Icons.Filled.PictureInPictureAlt,
                enabled = true,
                onClick = onFloating,
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_floating")
            )
        }
    }
}

@Composable
private fun NeonActionButton(
    label: String,
    accentColor: Color,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val effectiveAlpha = if (enabled) 1f else 0.42f
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = accentColor.copy(alpha = if (enabled) 0.16f else 0.05f),
        border = BorderStroke(1.35.dp, accentColor.copy(alpha = effectiveAlpha)),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor.copy(alpha = effectiveAlpha),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp
                ),
                color = accentColor.copy(alpha = effectiveAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConsoleInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    isAwaitingInput: Boolean,
    activePrompt: String?,
    onSend: () -> Unit
) {
    val borderColor = if (isAwaitingInput) SiamColors.NeonGreen else SiamColors.MutedBorder
    val placeholder = when {
        isAwaitingInput && activePrompt?.contains("Guild", ignoreCase = true) == true ->
            "Enter Guild (Clan) UID and tap Send…"
        isAwaitingInput ->
            stringResource(id = R.string.console_input_prompt_active)
        else ->
            stringResource(id = R.string.console_input_placeholder)
    }

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = SiamColors.SurfaceNavy,
        border = BorderStroke(1.4.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$",
                color = SiamColors.NeonGreen,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        color = if (isAwaitingInput) SiamColors.NeonGreen.copy(alpha = 0.85f) else SiamColors.SlateGrey,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = SiamColors.PureWhite,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 14.sp
                    ),
                    cursorBrush = SolidColor(SiamColors.NeonBlue),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSend() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("console_input_field")
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                onClick = onSend,
                shape = CircleShape,
                color = if (isAwaitingInput) SiamColors.NeonGreen else SiamColors.NeonBlue,
                modifier = Modifier
                    .size(42.dp)
                    .testTag("console_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(id = R.string.cd_send_input),
                        tint = SiamColors.DeepNavy,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
