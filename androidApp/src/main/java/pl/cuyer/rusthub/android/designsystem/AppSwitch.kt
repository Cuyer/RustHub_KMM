package pl.cuyer.rusthub.android.designsystem

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import pl.cuyer.rusthub.SharedRes
import androidx.compose.ui.res.stringResource

@Composable
fun AppSwitch(
    isChecked: () -> Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    val sd = if (isChecked()) {
        stringResource(SharedRes.strings.enabled.resourceId)
    } else {
        stringResource(SharedRes.strings.disabled.resourceId)
    }

    Switch(
        modifier = Modifier.semantics {
            role = Role.Switch
            stateDescription = sd
        },
        checked = isChecked(),
        onCheckedChange = {
            onCheckedChange(it)
        },
        enabled = enabled,
        thumbContent = {
            if (isChecked()) {
                // Decorative check mark shown inside the switch
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                    tint = SwitchDefaults.colors().checkedTrackColor
                )
            }
        }
    )
}
