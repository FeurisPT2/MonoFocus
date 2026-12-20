package com.monofocus.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monofocus.ui.FrictionGuard
import com.monofocus.ui.theme.MonoFocusRadii
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import kotlinx.coroutines.delay

@Composable
fun FrictionConfirmDialog(
    title: String,
    cooldownSeconds: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val totalSeconds = cooldownSeconds.coerceAtLeast(1)
    val totalMillis = totalSeconds * 1_000L
    val deadlineElapsedMs by rememberSaveable(totalSeconds) {
        mutableLongStateOf(SystemClock.elapsedRealtime() + totalMillis)
    }
    var remainingMillis by rememberSaveable(deadlineElapsedMs) {
        mutableLongStateOf((deadlineElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
    }
    var phraseInput by rememberSaveable { mutableStateOf("") }
    val statusColors = MonoFocusThemeDefaults.statusColors

    LaunchedEffect(deadlineElapsedMs) {
        while (true) {
            val left = (deadlineElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            remainingMillis = left
            if (left == 0L) break
            delay(200L)
        }
    }

    val remainingSeconds = ((remainingMillis + 999L) / 1_000L).toInt()
    val rawProgress = (remainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = 1f - rawProgress,
        animationSpec = tween(durationMillis = 220),
        label = "friction_progress",
    )

    val isPhraseValid = FrictionGuard.isPhraseValid(phraseInput)
    val showPhraseError = phraseInput.isNotEmpty() && !isPhraseValid
    val canConfirm = remainingMillis == 0L && isPhraseValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Chế độ nghiêm ngặt đang bật. Hãy hít thở chậm, chờ hết đếm ngược và gõ lại cụm từ xác nhận bên dưới (không dấu).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = RoundedCornerShape(MonoFocusRadii.Small),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = FrictionGuard.REQUIRED_PHRASE,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (remainingSeconds > 0) {
                                "Vui lòng chờ thêm ${remainingSeconds}s"
                            } else {
                                "Đã hết thời gian chờ"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (remainingSeconds > 0) statusColors.amber else statusColors.emerald,
                        )
                        Text(
                            text = if (remainingSeconds > 0) {
                                "${totalSeconds - remainingSeconds}/${totalSeconds}s"
                            } else {
                                "Sẵn sàng"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = if (remainingSeconds > 0) statusColors.amber else statusColors.emerald,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }

                OutlinedTextField(
                    value = phraseInput,
                    onValueChange = { phraseInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Câu xác nhận") },
                    placeholder = { Text(FrictionGuard.REQUIRED_PHRASE) },
                    isError = showPhraseError,
                    supportingText = {
                        when {
                            showPhraseError -> Text(
                                text = "Chưa khớp. Hãy nhập đúng \"${FrictionGuard.REQUIRED_PHRASE}\" (không dấu).",
                            )
                            isPhraseValid -> Text(
                                text = "Đã khớp câu xác nhận.",
                                color = statusColors.emerald,
                            )
                        }
                    },
                    trailingIcon = if (isPhraseValid) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Câu xác nhận hợp lệ",
                                tint = statusColors.emerald,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canConfirm) {
                                onConfirm()
                            }
                        },
                    ),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = statusColors.crimson,
                ),
            ) {
                AnimatedContent(
                    targetState = remainingSeconds > 0,
                    label = "friction_confirm_label",
                ) { waiting ->
                    Text(
                        text = if (waiting) "Chờ ${remainingSeconds}s" else "Xác nhận",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Giữ bảo vệ")
            }
        },
    )
}
