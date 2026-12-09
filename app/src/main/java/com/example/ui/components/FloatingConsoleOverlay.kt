package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ConsoleLogEntry
import com.example.data.LogLevel
import com.example.data.RunnerState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SiamColors
import kotlin.math.roundToInt

@Composable
fun FloatingConsoleOverlay(
    logs: List<ConsoleLogEntry>,
    runnerState: RunnerState,
    isMinimized: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onSubmitInput: (String) -> Unit,
    onMinimize: () -> Unit,
    onExpand: () -> Unit,
    onCloseToFullScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }

        val cardWidthDp = minOf(maxWidth - 24.dp, 310.dp)
        val cardHeightDp = if (runnerState == RunnerState.AWAITING_INPUT) 295.dp else 252.dp
        val bubbleSizeDp = 64.dp

        val cardWidthPx = with(density) { cardWidthDp.toPx() }
        val cardHeightPx = with(density) { (cardHeightDp + 28.dp).toPx() }
        val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }

        var offsetX by remember { mutableFloatStateOf(with(density) { 18.dp.toPx() }) }
        var offsetY by remember { mutableFloatStateOf(with(density) { 96.dp.toPx() }) }

        val clampedX = offsetX.coerceIn(
            0f,
            (maxW - if (isMinimized) bubbleSizePx else cardWidthPx).coerceAtLeast(0f)
        )
        val clampedY = offsetY.coerceIn(
            0f,
            (maxH - if (isMinimized) bubbleSizePx else cardHeightPx).coerceAtLeast(0f)
        )

        if (isMinimized) {
            // Draggable floating circular logo bubble
            Box(
                modifier = Modifier
                    .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                    .size(bubbleSizeDp)
                    .shadow(12.dp, CircleShape, ambientColor = SiamColors.NeonBlue, spotColor = SiamColors.NeonBlue)
                    .clip(CircleShape)
                    .background(SiamColors.DeepNavy)
                    .border(2.5.dp, SiamColors.BrandRingBrush, CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(0f, (maxW - bubbleSizePx).coerceAtLeast(0f))
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, (maxH - bubbleSizePx).coerceAtLeast(0f))
                        }
                    }
                    .clickable(onClick = onExpand)
                    .testTag("floating_minimized_bubble"),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.siam_codex_badge),
                    contentDescription = stringResource(id = R.string.cd_open_floating),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
                        .clip(CircleShape)
                )
                // Active status dot
                val dotColor = if (runnerState == RunnerState.IDLE) SiamColors.SlateGrey else SiamColors.NeonGreen
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                        .border(1.5.dp, SiamColors.DeepNavy, CircleShape)
                )
            }
        } else {
            // Draggable Floating Mini-Console Window with overlapping top badge
            val listState = rememberLazyListState()
            var miniInput by remember { mutableStateOf("") }

            LaunchedEffect(logs.size) {
                if (logs.isNotEmpty()) {
                    listState.animateScrollToItem(logs.lastIndex)
                }
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(clampedX.roundToInt(), clampedY.roundToInt()) }
                    .width(cardWidthDp)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount.x).coerceIn(0f, (maxW - cardWidthPx).coerceAtLeast(0f))
                            offsetY = (offsetY + dragAmount.y).coerceIn(0f, (maxH - cardHeightPx).coerceAtLeast(0f))
                        }
                    }
                    .testTag("floating_console_window")
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SiamColors.DeepNavy.copy(alpha = 0.96f),
                    border = BorderStroke(1.5.dp, SiamColors.NeonBlue),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .padding(top = 22.dp)
                        .fillMaxWidth()
                        .height(cardHeightDp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        // Header row (drag handle)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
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
                                        .background(
                                            if (runnerState == RunnerState.IDLE) SiamColors.NeonBlue
                                            else SiamColors.NeonGreen
                                        )
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.brand_title),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = SiamColors.NeonBlue
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onMinimize,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("floating_minimize_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Remove,
                                        contentDescription = stringResource(id = R.string.cd_minimize_floating),
                                        tint = SiamColors.SoftWhite,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onCloseToFullScreen,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("floating_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(id = R.string.cd_close_floating),
                                        tint = SiamColors.NeonRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        // Compact live log viewport
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SiamColors.ConsoleBlack,
                            border = BorderStroke(1.dp, SiamColors.MutedBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(logs.takeLast(60), key = { it.id }) { entry ->
                                    Text(
                                        text = entry.text,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                        color = logLevelColor(entry.level)
                                    )
                                }
                            }
                        }

                        if (runnerState == RunnerState.AWAITING_INPUT) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SiamColors.ConsoleBlack)
                                    .border(1.dp, SiamColors.NeonGreen, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$ ",
                                    color = SiamColors.NeonGreen,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp
                                )
                                BasicTextField(
                                    value = miniInput,
                                    onValueChange = { miniInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = SiamColors.PureWhite,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp
                                    ),
                                    cursorBrush = SolidColor(SiamColors.NeonGreen),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (miniInput.isNotBlank()) {
                                                onSubmitInput(miniInput)
                                                miniInput = ""
                                            }
                                        }
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (miniInput.isNotBlank()) {
                                            onSubmitInput(miniInput)
                                            miniInput = ""
                                        }
                                    },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = stringResource(id = R.string.cd_send_input),
                                        tint = SiamColors.NeonBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Bottom action row: START | STOP | OPEN
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MiniPillButton(
                                label = stringResource(id = R.string.console_btn_start),
                                borderColor = SiamColors.NeonGreen,
                                textColor = SiamColors.NeonGreen,
                                icon = Icons.Filled.PlayArrow,
                                onClick = onStart,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("floating_start_button")
                            )
                            MiniPillButton(
                                label = stringResource(id = R.string.console_btn_stop),
                                borderColor = SiamColors.NeonRed,
                                textColor = SiamColors.NeonRed,
                                icon = Icons.Filled.Stop,
                                onClick = onStop,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("floating_stop_button")
                            )
                            MiniPillButton(
                                label = stringResource(id = R.string.console_btn_open),
                                borderColor = SiamColors.NeonBlue,
                                textColor = SiamColors.NeonBlue,
                                icon = null,
                                onClick = onCloseToFullScreen,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("floating_open_button")
                            )
                        }
                    }
                }

                // Overlapping circular SIAM CODEX emblem at top center (matching reference screenshot)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SiamColors.DeepNavy)
                        .border(2.dp, SiamColors.NeonBlue, CircleShape)
                        .padding(2.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.siam_codex_badge),
                        contentDescription = stringResource(id = R.string.cd_app_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniPillButton(
    label: String,
    borderColor: Color,
    textColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = borderColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(36.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.SYSTEM -> SiamColors.SlateGrey
    LogLevel.INFO -> SiamColors.NeonBlue
    LogLevel.SUCCESS -> SiamColors.NeonGreen
    LogLevel.WARNING -> SiamColors.WarmGold
    LogLevel.ERROR -> SiamColors.NeonRed
    LogLevel.PROMPT -> SiamColors.WarmGold
    LogLevel.INPUT -> SiamColors.PureWhite
}
