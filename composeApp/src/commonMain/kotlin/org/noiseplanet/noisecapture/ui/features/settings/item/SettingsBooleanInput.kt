package org.noiseplanet.noisecapture.ui.features.settings.item

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import org.noiseplanet.noisecapture.ui.theme.Noise

/**
 * Switch that controls a given boolean setting's value.
 */
@Composable
fun SettingsBooleanInput(
    viewModel: SettingsItemViewModel<Boolean>,
    modifier: Modifier = Modifier,
) {
    val value by viewModel.getValueFlow()
        .collectAsState(viewModel.getValue())

    val isEnabled by viewModel.isEnabled.collectAsState(true)

    Switch(
        checked = value,
        onCheckedChange = { newValue ->
            viewModel.setValue(newValue)
        },
        enabled = isEnabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.Noise.one.light,
            checkedTrackColor = Color.Noise.one.dark,
            checkedBorderColor = Color.Noise.one.dark,
            checkedIconColor = Color.Noise.one.dark,
            uncheckedThumbColor = Color.Noise.one.dark,
            uncheckedTrackColor = Color.Noise.one.light,
            uncheckedBorderColor = Color.Noise.one.dark,
            uncheckedIconColor = Color.Noise.one.dark,
            disabledCheckedThumbColor = Color.Noise.one.light.copy(alpha = 0.5f),
            disabledCheckedTrackColor = Color.Noise.one.dark.copy(alpha = 0.5f),
            disabledCheckedBorderColor = Color.Noise.one.dark.copy(alpha = 0.5f),
            disabledCheckedIconColor = Color.Noise.one.dark.copy(alpha = 0.5f),
            disabledUncheckedThumbColor = Color.Noise.one.dark.copy(alpha = 0.5f),
            disabledUncheckedTrackColor = Color.Noise.one.light.copy(alpha = 0.5f),
            disabledUncheckedBorderColor = Color.Noise.one.dark.copy(alpha = 0.5f),
            disabledUncheckedIconColor = Color.Noise.one.dark.copy(alpha = 0.5f),
        ),
        modifier = modifier
    )
}
