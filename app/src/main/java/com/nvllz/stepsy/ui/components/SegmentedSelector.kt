package com.nvllz.stepsy.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Material 3 segmented buttons for a short choice of two to five options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> SegmentedSelector(
    options: List<Pair<T, String>>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    iconOf: ((T) -> Int)? = null,
    /** With [iconOf]: the label under each icon, where there is room for it. */
    iconLabels: Boolean = false,
) {
    val showCheck = iconOf == null && options.size <= 3
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            val active = value == selected
            SegmentedButton(
                selected = active,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
                contentPadding = if (options.size > 3) PaddingValues(horizontal = 4.dp) else SegmentedButtonDefaults.ContentPadding,
                icon = { if (showCheck) SegmentedButtonDefaults.Icon(active) },
                label = {
                    if (iconOf != null && iconLabels) {
                        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(painterResource(iconOf(value)), contentDescription = null, Modifier.size(SegmentedButtonDefaults.IconSize))
                            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else if (iconOf != null) {
                        Icon(painterResource(iconOf(value)), contentDescription = label, Modifier.size(SegmentedButtonDefaults.IconSize))
                    } else {
                        // Five or more segments get tight (e.g. in a dialog): a size smaller fits "Custom".
                        Text(
                            label, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = if (options.size > 4) MaterialTheme.typography.labelMedium else LocalTextStyle.current,
                        )
                    }
                },
            )
        }
    }
}
