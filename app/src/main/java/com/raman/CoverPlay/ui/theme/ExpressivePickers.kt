@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.raman.CoverPlay.ui.theme

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.raman.CoverPlay.R
import com.raman.CoverPlay.util.rememberCoverPlayHaptic

/*
 * Ready-made Expressive pickers (Kuroha's ChoiceDialog / MultiChoiceDialog / TextInputDialog / ConfirmDialog).
 * Use these instead of AlertDialog with radio rows, so every picker in the app shares one anatomy.
 */

/** Single choice: tapping a row selects it and dismisses. */
@Composable
fun ExpressiveChoiceDialog(
    title: String,
    entries: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    icon: Int? = null,
) {
    val ui = LocalAppUiSettings.current
    val haptic = rememberCoverPlayHaptic()
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp
    ExpressiveDialogWindow(onDismiss) {
        ExpressiveDialogCard(
            title = title,
            icon = icon?.let { painterResource(it) },
            cornerAction = DialogCornerAction(painterResource(R.drawable.ic_close_custom), "Cancel", onClick = onDismiss),
            onOutsideTap = onDismiss,
            modifier = Modifier.heightIn(max = maxHeight),
        ) {
            entries.forEachIndexed { index, entry ->
                val isSelected = index == selectedIndex
                ExpressiveOptionGroupItem(
                    index = index,
                    count = entries.size,
                    selected = isSelected,
                    onClick = { haptic(); onSelect(index); onDismiss() },
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = ui.accent,
                            unselectedColor = ui.palette.textTertiary,
                        ),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                        color = if (isSelected) ui.accent else ui.palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Multi choice: the corner tick confirms. */
@Composable
fun ExpressiveMultiChoiceDialog(
    title: String,
    entries: List<String>,
    selectedIndices: Set<Int>,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
    icon: Int? = null,
) {
    val ui = LocalAppUiSettings.current
    val haptic = rememberCoverPlayHaptic()
    var current by remember { mutableStateOf(selectedIndices) }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp
    ExpressiveDialogWindow(onDismiss) {
        ExpressiveDialogCard(
            title = title,
            icon = icon?.let { painterResource(it) },
            cornerAction = DialogCornerAction(
                painterResource(R.drawable.ic_check_custom), "OK",
                onClick = { onConfirm(current); onDismiss() },
            ),
            onOutsideTap = onDismiss,
            modifier = Modifier.heightIn(max = maxHeight),
        ) {
            entries.forEachIndexed { index, entry ->
                val checked = index in current
                ExpressiveOptionGroupItem(
                    index = index,
                    count = entries.size,
                    selected = checked,
                    onClick = { haptic(); current = if (checked) current - index else current + index },
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = ui.accent,
                            checkmarkColor = ui.accent.onFill(),
                            uncheckedColor = ui.palette.textTertiary,
                        ),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                        color = if (checked) ui.accent else ui.palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Text input: the corner tick stays disabled while [isValid] rejects the text. */
@Composable
fun ExpressiveTextInputDialog(
    title: String,
    initialValue: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
    icon: Int? = null,
    message: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    isValid: (String) -> Boolean = { true },
) {
    var value by remember { mutableStateOf(initialValue) }
    val submit = { if (isValid(value)) { onConfirm(value); onDismiss() } }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp
    ExpressiveDialogWindow(onDismiss) {
        ExpressiveDialogCard(
            title = title,
            icon = icon?.let { painterResource(it) },
            message = message,
            cornerAction = DialogCornerAction(
                painterResource(R.drawable.ic_check_custom), "OK",
                enabled = isValid(value), onClick = { submit() },
            ),
            onOutsideTap = onDismiss,
            modifier = Modifier.heightIn(max = maxHeight),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = hint?.let { { Text(it) } },
                singleLine = true,
                visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = RoundedCornerShape(16.dp),
                colors = coverPlayDialogFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Confirm / info popup with a single full-width pill; the corner cross cancels. */
@Composable
fun ExpressiveConfirmDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmLabel: String = "OK",
    dismissLabel: String? = "Cancel",
    icon: Int? = null,
    destructive: Boolean = false,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.92f).dp
    ExpressiveDialogWindow(onDismiss) {
        ExpressiveDialogCard(
            title = title,
            icon = icon?.let { painterResource(it) },
            message = message,
            destructive = destructive,
            cornerAction = DialogCornerAction(
                painterResource(R.drawable.ic_close_custom), dismissLabel ?: "Close", onClick = onDismiss,
            ),
            onOutsideTap = onDismiss,
            modifier = Modifier.heightIn(max = maxHeight),
            footer = {
                ExpressivePillButton(
                    text = confirmLabel,
                    primary = true,
                    destructive = destructive,
                    onClick = { onConfirm(); onDismiss() },
                )
            },
        )
    }
}
