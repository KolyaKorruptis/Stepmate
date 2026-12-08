package com.nvllz.stepsy.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.nvllz.stepsy.R

@Composable
fun NumberFieldDialog(
    title: String,
    initial: String,
    suffix: String? = null,
    isValid: (String) -> Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    allowDecimal: Boolean = false,
    supporting: (@Composable () -> Unit)? = null,
) {
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    StepsyDialog(
        title = title,
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = { onConfirm(value.text.trim()) },
        confirmEnabled = isValid(value.text.trim()),
        dismissText = stringResource(android.R.string.cancel),
    ) {
        Column {
            OutlinedTextField(
                value = value,
                onValueChange = { next ->
                    val filtered = next.text.filter { char ->
                        char.isDigit() || (allowDecimal && (char == '.' || char == ','))
                    }
                    value = next.copy(text = filtered, selection = TextRange(filtered.length))
                },
                suffix = suffix?.let { { Text(it) } },
                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            supporting?.invoke()
        }
    }
}

