package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.PinLogo
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.SecurityLockManager
import com.example.i18n.AppStrings
import com.example.ui.theme.LocalLedgerColors

@Composable
fun PinLockScreen(
    strings: AppStrings,
    onVerifyPin: suspend (String) -> Boolean,
    retrySeconds: () -> Long,
    onUnlocked: () -> Unit,
    onSignOut: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    fun handleDigit(digit: String) {
        if (!busy && entered.length < 6) {
            entered += digit
            errorMessage = null
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 40.dp)
            ) {
                Box(Modifier.size(64.dp)) {
                    PinLogo(Modifier.fillMaxSize())
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = strings.pinLockTitle,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(3.dp)
                    )
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    text = strings.pinLockTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = strings.pinEnterPrompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(6) { idx ->
                        val filled = idx < entered.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (filled) MaterialTheme.colorScheme.primary
                                    else LocalLedgerColors.current.cardBorder,
                                    shape = CircleShape
                                )
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Spacer(Modifier.height(18.dp))
                }
            }

            Column(
                modifier = Modifier.widthIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL")
                )
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                    ) {
                        row.forEach { key ->
                            when (key) {
                                "" -> Spacer(Modifier.size(72.dp))
                                "DEL" -> Surface(
                                    onClick = {
                                        if (!busy && entered.isNotEmpty()) {
                                            entered = entered.dropLast(1)
                                            errorMessage = null
                                        }
                                    },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.tapMotion()
                                        .size(72.dp)
                                        .testTag("pin_key_del")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                            contentDescription = strings.delete,
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                else -> Surface(
                                    onClick = { handleDigit(key) },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.tapMotion()
                                        .size(72.dp)
                                        .border(
                                            1.dp,
                                            LocalLedgerColors.current.cardBorder,
                                            CircleShape
                                        )
                                        .testTag("pin_key_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = key,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Button(
                    enabled = !busy && entered.length in 4..6,
                    onClick = {
                        val candidate = entered
                        entered = ""
                        busy = true
                        scope.launch {
                            try {
                                if (onVerifyPin(candidate)) onUnlocked()
                                else {
                                    val wait = retrySeconds()
                                    errorMessage = if (wait > 0) "${strings.pinIncorrectError} (${wait}s)" else strings.pinIncorrectError
                                }
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.tapMotion(!busy && entered.length in 4..6).testTag("pin_unlock_button")
                ) { Text(strings.confirm) }
                TextButton(
                    onClick = onSignOut,
                    enabled = !busy,
                    modifier = Modifier.tapMotion(!busy).testTag("pin_sign_out_button")
                ) {
                    Text(strings.signOut)
                }
            }
        }
    }
}

@Composable
fun SetPinDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSavePin: suspend (String) -> Boolean
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(strings.setPinTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.setPinDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { raw ->
                        if (raw.length <= 6 && raw.all { it in '0'..'9' }) {
                            pin = raw
                            errorText = null
                        }
                    },
                    label = { Text(strings.newPinLabel) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_pin_input")
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { raw ->
                        if (raw.length <= 6 && raw.all { it in '0'..'9' }) {
                            confirmPin = raw
                            errorText = null
                        }
                    },
                    label = { Text(strings.confirmPinLabel) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_pin_input")
                )
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.tapMotion(!busy), onClick = onDismiss, enabled = !busy) { Text(strings.cancel) }
        },
        confirmButton = {
            Button(
                enabled = !busy,
                onClick = {
                    when {
                        !SecurityLockManager.isValidPinFormat(pin) -> {
                            errorText = strings.pinFormatError
                        }
                        pin != confirmPin -> {
                            errorText = strings.pinMismatchError
                        }
                        else -> {
                            busy = true
                            scope.launch {
                                try {
                                    if (!onSavePin(pin)) errorText = strings.pinFormatError
                                } finally { busy = false }
                            }
                        }
                    }
                },
                modifier = Modifier.tapMotion(!busy).testTag("save_pin_button")
            ) {
                Text(strings.saveEntry)
            }
        }
    )
}
