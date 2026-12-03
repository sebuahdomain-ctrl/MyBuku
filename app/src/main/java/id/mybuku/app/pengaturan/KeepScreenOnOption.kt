package id.mybuku.app.pengaturan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Plain on/off toggle option for keeping the screen awake while reading. */
@Composable
fun KeepScreenOnOption(
    enabled: Boolean,
    contentColor: Color,
    backgroundColor: Color,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .toggleable(
                value = enabled,
                role = Role.Switch,
                onValueChange = onToggle,
            )
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("pilihan-layar-menyala"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Layar tetap menyala saat membaca",
            color = contentColor,
        )
        Switch(
            checked = enabled,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = backgroundColor,
                checkedTrackColor = contentColor,
                uncheckedThumbColor = contentColor,
                uncheckedTrackColor = backgroundColor,
                uncheckedBorderColor = contentColor,
            ),
        )
    }
}
