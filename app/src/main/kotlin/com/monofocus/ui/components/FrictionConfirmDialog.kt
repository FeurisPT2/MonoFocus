package com.monofocus.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.monofocus.ui.FrictionGuard
import com.monofocus.ui.theme.MonoFocusThemeDefaults
import kotlinx.coroutines.delay

@Composable
fun FrictionConfirmDialog(
    title: String,
    cooldownSeconds: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var remainingSeconds by remember(cooldownSeconds) {
        mutableIntStateOf(cooldownSeconds.coerceAtLeast(1))
    }
    var phraseInput by remember { mutableStateOf("") }
    val statusColors = MonoFocusThemeDefaults.statusColors

    LaunchedEffect(cooldownSeconds) {
        while (remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds -= 1
        }
    }

    val canConfirm = remainingSeconds == 0 && FrictionGuard.isPhraseValid(phraseInput)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Strict Mode đang bật. Để tạm tắt trong giờ chặn, vui lòng chờ hết đếm ngược và nhập chính xác: \"${FrictionGuard.REQUIRED_PHRASE}\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (remainingSeconds > 0) {
                        "Vui lòng chờ thêm ${remainingSeconds}s..."
                    } else {
                        "Đã hết thời gian chờ."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (remainingSeconds > 0) statusColors.amber else statusColors.emerald,
                )
                OutlinedTextField(
                    value = phraseInput,
                    onValueChange = { phraseInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Câu xác nhận") },
                    placeholder = { Text(FrictionGuard.REQUIRED_PHRASE) },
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
                Text(if (remainingSeconds > 0) "Chờ ${remainingSeconds}s" else "Xác nhận tắt")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Giữ bảo vệ")
            }
        },
    )
}
