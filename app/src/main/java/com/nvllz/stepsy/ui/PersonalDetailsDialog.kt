package com.nvllz.stepsy.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import com.nvllz.stepsy.R
import com.nvllz.stepsy.ui.components.StepsyDialog
import com.nvllz.stepsy.util.AppPreferences
import com.nvllz.stepsy.util.Util
import com.nvllz.stepsy.util.Util.UnitSystem
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Height and step length, saved together on Done. The step length follows the height while it is
 * the calculated one; typing another value sets it by hand, and emptying the field links it again.
 */
@Composable
fun PersonalDetailsDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val imperial = remember { AppPreferences.unitSystem == UnitSystem.IMPERIAL }
    val storedHeight = remember { AppPreferences.height }
    val storedStepLength = remember { AppPreferences.stepLength }

    fun inUnit(cm: Float) = if (imperial) cm / Util.CM_PER_INCH else cm
    fun estimateShown(heightCm: Int) = fmtNumber(inUnit(Util.estimatedStepLengthCm(heightCm)))

    val startInches = cmToTotalInches(storedHeight)
    var cmText by remember { mutableStateOf(storedHeight.toString()) }
    var ftText by remember { mutableStateOf((startInches / 12).toString()) }
    var inText by remember { mutableStateOf((startInches % 12).toString()) }
    fun heightCm(): Int? = if (imperial) {
        val total = (ftText.toIntOrNull() ?: 0) * 12 + (inText.toIntOrNull() ?: 0)
        if (total in 12..98) totalInchesToCm(total).coerceIn(1, 250) else null
    } else {
        cmText.toIntOrNull()?.takeIf { it in 1..250 }
    }

    var stepText by remember { mutableStateOf(fmtNumber(inUnit(storedStepLength))) }
    var follows by remember { mutableStateOf(stepText == estimateShown(storedHeight)) }
    fun parsedStep() = stepText.replace(',', '.').toFloatOrNull()
    fun heightEdited() {
        if (follows) heightCm()?.let { stepText = estimateShown(it) }
    }

    val stepRange = if (imperial) 0.5f..60f else 1f..150f
    val valid = heightCm() != null && (stepText.isBlank() || parsedStep()?.let { it in stepRange } == true)
    val cmUnit = stringResource(R.string.unit_cm)
    val stepUnit = if (imperial) stringResource(R.string.unit_in) else cmUnit

    // The step length to save by hand; null while it follows the height.
    fun manualCm(): Float? = if (follows || stepText.isBlank()) null
    else parsedStep()?.let { it * if (imperial) Util.CM_PER_INCH else 1f }

    // Done saves, like the other dialogs' single button; back or a tap outside leaves without saving.
    StepsyDialog(
        title = stringResource(R.string.header_personal_data),
        onDismiss = onDismiss,
        confirmText = stringResource(R.string.done),
        dismissText = null,
        confirmEnabled = valid,
        onConfirm = {
            val height = heightCm() ?: return@StepsyDialog
            val manualCm = manualCm()
            scope.launch {
                AppPreferences.dataStore.edit { prefs ->
                    prefs[AppPreferences.PreferenceKeys.HEIGHT] = height.toString()
                    if (manualCm == null) prefs.remove(AppPreferences.PreferenceKeys.STEP_LENGTH)
                    else prefs[AppPreferences.PreferenceKeys.STEP_LENGTH] = manualCm
                }
            }
            onDismiss()
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (imperial) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    DetailField(
                        ftText, { ftText = it; heightEdited() }, stringResource(R.string.pref_height),
                        suffix = stringResource(R.string.unit_ft), modifier = Modifier.weight(1f),
                    )
                    DetailField(
                        inText, { inText = it; heightEdited() }, "",
                        suffix = stringResource(R.string.unit_in), modifier = Modifier.weight(1f),
                    )
                }
            } else {
                DetailField(cmText, { cmText = it; heightEdited() }, stringResource(R.string.pref_height), suffix = cmUnit)
            }

            Column {
                DetailField(
                    stepText,
                    { text ->
                        stepText = text
                        val h = heightCm()
                        val estimate = h?.let { estimateShown(it).replace(',', '.').toFloatOrNull() }
                        follows = text.isBlank() || (estimate != null && parsedStep() == estimate)
                    },
                    stringResource(R.string.pref_step_length),
                    suffix = stepUnit,
                    decimal = true,
                )
                Text(
                    stringResource(if (follows) R.string.step_length_calculated else R.string.step_length_manual),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp),
                )
            }
        }
    }
}

/** A number field whose text can also change from outside (the step length following the height). */
@Composable
private fun DetailField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    suffix: String? = null,
    decimal: Boolean = false,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    OutlinedTextField(
        value = field,
        onValueChange = { next ->
            val filtered = next.text.filter { it.isDigit() || (decimal && (it == '.' || it == ',')) }
            field = next.copy(text = filtered, selection = if (filtered == next.text) next.selection else TextRange(filtered.length))
            onValueChange(filtered)
        },
        label = if (label.isNotEmpty()) ({ Text(label) }) else null,
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier,
    )
}

private fun fmtNumber(value: Float): String {
    val fmt = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 2
        isGroupingUsed = false
    }
    return fmt.format(value.toDouble())
}

private fun cmToTotalInches(cm: Int): Int = (cm / Util.CM_PER_INCH).roundToInt()

private fun totalInchesToCm(inches: Int): Int = (inches * Util.CM_PER_INCH).roundToInt()

private fun inchesToFtIn(totalInches: Int): String {
    val ft = totalInches / 12
    val ins = totalInches % 12
    return "${ft}′${ins}″"
}

private fun heightDisplay(cm: Int, imperial: Boolean, unit: String): String = if (imperial) {
    inchesToFtIn(cmToTotalInches(cm))
} else {
    "$cm $unit"
}

private fun stepLengthDisplay(cm: Float, imperial: Boolean, unit: String): String =
    if (imperial) {
        "${fmtNumber(cm / Util.CM_PER_INCH)} $unit"
    } else {
        "${fmtNumber(cm)} $unit"
    }

@Composable
private fun HeightImperialDialog(
    initialCm: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val totalInches = cmToTotalInches(initialCm)
    var ft by remember { mutableStateOf((totalInches / 12).toString()) }
    var ins by remember { mutableStateOf((totalInches % 12).toString()) }

    val valid = (ft.toIntOrNull() ?: 0) * 12 + (ins.toIntOrNull() ?: 0) in 12..98

    StepsyDialog(
        title = stringResource(R.string.pref_height),
        onDismiss = onDismiss,
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            val total = (ft.toIntOrNull() ?: 0) * 12 + (ins.toIntOrNull() ?: 0)
            onConfirm(totalInchesToCm(total).coerceIn(1, 250))
        },
        confirmEnabled = valid,
        dismissText = stringResource(android.R.string.cancel),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberField(
                value = ft,
                digitsOnly = { ft = it },
                modifier = Modifier.weight(1f),
                focusOnMount = true,
                suffix = stringResource(R.string.unit_ft),
            )
            NumberField(
                value = ins,
                digitsOnly = { ins = it },
                modifier = Modifier.weight(1f),
                suffix = stringResource(R.string.unit_in),
            )
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    digitsOnly: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusOnMount: Boolean = false,
    suffix: String? = null,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(focusOnMount) {
        if (focusOnMount) focus.requestFocus()
    }
    var text by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    OutlinedTextField(
        value = text,
        onValueChange = { next ->
            val filtered = next.text.filter(Char::isDigit)
            text = next.copy(text = filtered, selection = TextRange(filtered.length))
            digitsOnly(filtered)
        },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.then(if (focusOnMount) Modifier.focusRequester(focus) else Modifier),
    )
}


internal fun bodyHeightText(cm: Int, imperial: Boolean, unit: String): String = heightDisplay(cm, imperial, unit)

internal fun bodyStepLengthText(cm: Float, imperial: Boolean, unit: String): String =
    stepLengthDisplay(cm, imperial, unit)

@Composable
internal fun BodyHeightImperialDialog(initialCm: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    HeightImperialDialog(initialCm, onConfirm, onDismiss)
}
