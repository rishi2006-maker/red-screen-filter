package app.red.filter

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private val DeepRed = Color(0xFFC00000)
private val DimRed = Color(0xFF3A0808)
private val Panel = Color(0xFF141414)
private val Muted = Color(0xFF8C8C8C)

@Composable
fun RedTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = DeepRed,
            onPrimary = Color.White,
            secondary = DeepRed,
            onSecondary = Color.White,
            background = Color.Black,
            onBackground = Color.White,
            surface = Color.Black,
            onSurface = Color.White,
            surfaceVariant = Panel,
            onSurfaceVariant = Muted,
        ),
        content = content,
    )
}

private val presets = listOf(
    25 to R.string.preset_mild,
    50 to R.string.preset_medium,
    75 to R.string.preset_strong,
    100 to R.string.preset_maximum,
)

@Composable
fun RedScreen(
    state: UiState,
    onToggle: () -> Unit,
    onIntensity: (Int) -> Unit,
    onScheduleEnabled: (Boolean) -> Unit,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onGrantOverlay: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onGrantExactAlarm: () -> Unit,
    formatTime: (Int) -> String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = DeepRed,
            fontSize = 40.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 12.sp,
        )
        Spacer(Modifier.height(24.dp))

        if (!state.hasOverlayPermission) {
            PermissionCard(onGrantOverlay, onOpenAppInfo)
            Spacer(Modifier.height(24.dp))
        }

        PowerButton(on = state.enabled, onToggle = onToggle)
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(if (state.enabled) R.string.status_on else R.string.status_off),
            color = if (state.enabled) DeepRed else Muted,
            fontSize = 14.sp,
        )
        Spacer(Modifier.height(32.dp))

        // Intensity
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.intensity))
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.intensity_value, state.intensity),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = state.intensity.toFloat(),
            onValueChange = { onIntensity(it.roundToInt()) },
            valueRange = 0f..100f,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = DeepRed,
                activeTrackColor = DeepRed,
                inactiveTrackColor = DimRed,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.forEach { (value, label) ->
                PresetButton(
                    value = value,
                    label = label,
                    selected = state.intensity == value,
                    onClick = { onIntensity(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(32.dp))
        HorizontalDivider(color = Panel)
        Spacer(Modifier.height(16.dp))

        // Schedule
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.schedule))
            Spacer(Modifier.weight(1f))
            Switch(
                checked = state.scheduleEnabled,
                onCheckedChange = onScheduleEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = DeepRed,
                    uncheckedThumbColor = Muted,
                    uncheckedTrackColor = Panel,
                    uncheckedBorderColor = Muted,
                ),
            )
        }
        Spacer(Modifier.height(8.dp))
        TimeRow(
            label = stringResource(R.string.schedule_start),
            time = formatTime(state.startMinutes),
            active = state.scheduleEnabled,
            onClick = onPickStart,
        )
        TimeRow(
            label = stringResource(R.string.schedule_end),
            time = formatTime(state.endMinutes),
            active = state.scheduleEnabled,
            onClick = onPickEnd,
        )
        if (state.scheduleEnabled) {
            if (state.startMinutes == state.endMinutes) {
                Hint(stringResource(R.string.schedule_same_time))
            } else if (!state.canScheduleExact) {
                Hint(stringResource(R.string.schedule_exact_hint), onClick = onGrantExactAlarm)
            }
        }
    }
}

@Composable
private fun PowerButton(on: Boolean, onToggle: () -> Unit) {
    val description = stringResource(R.string.toggle_description)
    Box(
        modifier = Modifier
            .size(176.dp)
            .clip(CircleShape)
            .background(if (on) DeepRed else Panel)
            .border(3.dp, DeepRed, CircleShape)
            .toggleable(value = on, role = Role.Switch, onValueChange = { onToggle() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(if (on) R.string.toggle_on else R.string.toggle_off),
            color = if (on) Color.White else DeepRed,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PresetButton(
    value: Int,
    @StringRes label: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) DeepRed else Color.Transparent)
            .border(1.dp, DeepRed, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(PaddingValues(horizontal = 2.dp, vertical = 10.dp)),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.intensity_value, value),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(label),
            color = if (selected) Color.White else Muted,
            fontSize = 12.sp,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TimeRow(label: String, time: String, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = if (active) Color.White else Muted, fontSize = 16.sp)
        Spacer(Modifier.weight(1f))
        Text(
            text = time,
            color = if (active) DeepRed else Muted,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit, onOpenAppInfo: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Panel)
            .border(1.dp, DeepRed, shape)
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.permission_title),
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.permission_body), color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onGrant,
            colors = ButtonDefaults.buttonColors(containerColor = DeepRed, contentColor = Color.White),
        ) {
            Text(stringResource(R.string.permission_button))
        }
        // Android 13+ blocks this permission for apps sideloaded from an APK until the
        // user taps "Allow restricted settings" in App info.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.permission_restricted), color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onOpenAppInfo,
                border = BorderStroke(1.dp, DeepRed),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) {
                Text(stringResource(R.string.permission_app_info))
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String, onClick: (() -> Unit)? = null) {
    val base = Modifier
        .fillMaxWidth()
        .padding(top = 8.dp)
    Text(
        text = text,
        color = if (onClick != null) DeepRed else Muted,
        fontSize = 13.sp,
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base,
    )
}
