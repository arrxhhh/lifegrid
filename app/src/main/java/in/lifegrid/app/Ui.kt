package `in`.lifegrid.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

class Palette(
    val dark: Boolean, val bg: Color, val bg2: Color, val card: Color, val cardStrong: Color,
    val text: Color, val muted: Color, val accent: Color, val accentSoft: Color,
    val border: Color, val success: Color, val warning: Color, val error: Color, val radius: Int
)

fun paletteFor(settings: Settings, systemDark: Boolean): Palette {
    val dark = when (settings.theme) { "Light" -> false; "System" -> systemDark; else -> true }
    val accent = when (settings.accent) {
        "Violet" -> Color(0xFF8B7CF6); "Silver" -> Color(0xFFC9CCD6); "Emerald" -> Color(0xFF4CC9A0)
        "Amber" -> Color(0xFFE8B86B); "Rose" -> Color(0xFFE88BB0); else -> Color(0xFFB7A8E8)
    }
    val g = settings.glass.coerceIn(0.3f, 1f)
    return if (dark) Palette(true, Color(0xFF0E0E13), Color(0xFF171722), Color(0xFF23232F).copy(alpha = 0.55f + 0.4f * g),
        Color(0xFF2B2B3A).copy(alpha = 0.75f + 0.25f * g), Color(0xFFF4F2EE), Color(0xFFA7A7B5), accent,
        accent.copy(alpha = 0.18f), Color.White.copy(alpha = 0.10f), Color(0xFF4CC9A0), Color(0xFFE8B86B),
        Color(0xFFE57373), settings.radius)
    else Palette(false, Color(0xFFF2F1F6), Color(0xFFE7E4F2), Color.White.copy(alpha = 0.55f + 0.4f * g),
        Color.White.copy(alpha = 0.85f), Color(0xFF1B1B24), Color(0xFF6E6E7E), accent,
        accent.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.08f), Color(0xFF2E9E77), Color(0xFFC98A2D),
        Color(0xFFC94F4F), settings.radius)
}

val LocalPal = staticCompositionLocalOf<Palette> { error("palette") }

@Composable
fun AppBackground(content: @Composable () -> Unit) {
    val pal = LocalPal.current
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.bg2, pal.bg, pal.bg)))) {
        Box(Modifier.size(340.dp).offset(x = 190.dp, y = (-90).dp).clip(CircleShape)
            .background(pal.accent.copy(alpha = if (pal.dark) 0.16f else 0.20f)))
        Box(Modifier.size(260.dp).offset(x = (-110).dp, y = 520.dp).clip(CircleShape)
            .background(pal.accent.copy(alpha = if (pal.dark) 0.08f else 0.12f)))
        content()
    }
}

@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(pal.radius.dp)
    Column(
        modifier.clip(shape).background(pal.card).border(1.dp, pal.border, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun ScreenTitle(title: String, subtitle: String = "", action: @Composable (() -> Unit)? = null) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = pal.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotBlank()) Text(subtitle, color = pal.muted, fontSize = 14.sp)
        }
        action?.invoke()
    }
}

@Composable
fun BackHeader(title: String, onBack: () -> Unit, action: @Composable (() -> Unit)? = null) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = pal.text) }
        Text(title, color = pal.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        action?.invoke()
    }
}

@Composable
fun SectionHeader(title: String, actionLabel: String = "", onAction: (() -> Unit)? = null) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = pal.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (actionLabel.isNotBlank() && onAction != null)
            Text(actionLabel, color = pal.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onAction() }.padding(4.dp))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, actionLabel: String = "", onAction: (() -> Unit)? = null) {
    val pal = LocalPal.current
    GlassCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(pal.accentSoft), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = pal.accent, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, color = pal.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(body, color = pal.muted, fontSize = 14.sp)
            if (actionLabel.isNotBlank() && onAction != null) {
                Spacer(Modifier.height(12.dp))
                PrimaryButton(actionLabel) { onAction() }
            }
        }
    }
}

@Composable
fun PrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val pal = LocalPal.current
    Button(onClick = onClick, enabled = enabled, modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = pal.accent, contentColor = if (pal.dark) Color(0xFF17131F) else Color.White)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun GhostButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pal = LocalPal.current
    OutlinedButton(onClick = onClick, modifier = modifier.height(50.dp), shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = pal.text)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun AddFab(label: String, onClick: () -> Unit) {
    val pal = LocalPal.current
    ExtendedFloatingActionButton(onClick = onClick, containerColor = pal.accent,
        contentColor = if (pal.dark) Color(0xFF17131F) else Color.White, shape = RoundedCornerShape(18.dp)) {
        Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier,
          singleLine: Boolean = true, numeric: Boolean = false, minLines: Int = 1) {
    val pal = LocalPal.current
    OutlinedTextField(value = value, onValueChange = onChange, label = { Text(label) },
        modifier = modifier.fillMaxWidth(), singleLine = singleLine, minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = pal.text, unfocusedTextColor = pal.text,
            focusedBorderColor = pal.accent, unfocusedBorderColor = pal.border,
            focusedLabelColor = pal.accent, unfocusedLabelColor = pal.muted,
            cursorColor = pal.accent, focusedContainerColor = pal.card, unfocusedContainerColor = pal.card))
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val pal = LocalPal.current
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options.size) { idx ->
            val opt = options[idx]
            val sel = opt == selected
            Box(Modifier.clip(RoundedCornerShape(50)).background(if (sel) pal.accent else pal.card)
                .border(1.dp, if (sel) pal.accent else pal.border, RoundedCornerShape(50))
                .clickable { onSelect(opt) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(opt, color = if (sel) (if (pal.dark) Color(0xFF17131F) else Color.White) else pal.text,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun ToggleRow(label: String, subtitle: String = "", checked: Boolean, onChange: (Boolean) -> Unit) {
    val pal = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) Text(subtitle, color = pal.muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = pal.accent))
    }
}

@Composable
fun ProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color? = null) {
    val pal = LocalPal.current
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(pal.border)) {
        Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight()
            .clip(RoundedCornerShape(50)).background(color ?: pal.accent))
    }
}

@Composable
fun ProgressRing(progress: Float, size: Int = 92, label: String = "") {
    val pal = LocalPal.current
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(pal.border, -90f, 360f, false, Offset(stroke / 2, stroke / 2),
                Size(this.size.width - stroke, this.size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(pal.accent, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(stroke / 2, stroke / 2),
                Size(this.size.width - stroke, this.size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(progress * 100).toInt()}%", color = pal.text, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (label.isNotBlank()) Text(label, color = pal.muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier, color: Color? = null) {
    val pal = LocalPal.current
    val max = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    Row(modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Bottom) {
        values.forEachIndexed { idx, v ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(Modifier.width(18.dp).height((84 * (v / max)).dp.coerceAtLeast(3.dp))
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .background(if (v > 0) (color ?: pal.accent) else pal.border))
                Spacer(Modifier.height(6.dp))
                Text(labels.getOrElse(idx) { "" }, color = pal.muted, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun ConfirmDialog(title: String, body: String, confirmLabel: String = "Delete", onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val pal = LocalPal.current
    AlertDialog(onDismissRequest = onDismiss, containerColor = pal.cardStrong,
        title = { Text(title, color = pal.text, fontWeight = FontWeight.Bold) },
        text = { Text(body, color = pal.muted) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel, color = pal.error, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = pal.text) } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val pal = LocalPal.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = pal.cardStrong,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp)
            .verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = pal.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close", tint = pal.muted) }
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: Long, onChange: (Long) -> Unit, allowClear: Boolean = true) {
    val pal = LocalPal.current
    var show by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.card)
        .border(1.dp, pal.border, RoundedCornerShape(14.dp)).clickable { show = true }
        .padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = pal.muted, fontSize = 12.sp)
            Text(if (value == 0L) "Not set" else fmtDate(value), color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        if (allowClear && value != 0L) IconButton(onClick = { onChange(0) }) {
            Icon(Icons.Filled.Close, "Clear date", tint = pal.muted, modifier = Modifier.size(18.dp))
        }
    }
    if (show) {
        val state = rememberDatePickerState(initialSelectedDateMillis = if (value == 0L) nowMs() else value)
        DatePickerDialog(onDismissRequest = { show = false },
            confirmButton = { TextButton(onClick = {
                val sel = state.selectedDateMillis
                if (sel != null) {
                    val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = sel }
                    val local = Calendar.getInstance().apply {
                        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 9, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    onChange(local.timeInMillis)
                }
                show = false
            }) { Text("OK", color = pal.accent) } },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel", color = pal.text) } }) {
            DatePicker(state = state)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeField(label: String, value: Long, onChange: (Long) -> Unit, allowClear: Boolean = true) {
    val pal = LocalPal.current
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var pendingDate by remember { mutableLongStateOf(0L) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.card)
        .border(1.dp, pal.border, RoundedCornerShape(14.dp)).clickable { showDate = true }
        .padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = pal.muted, fontSize = 12.sp)
            Text(if (value == 0L) "Not set" else fmtDateTime(value), color = pal.text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        if (allowClear && value != 0L) IconButton(onClick = { onChange(0) }) {
            Icon(Icons.Filled.Close, "Clear", tint = pal.muted, modifier = Modifier.size(18.dp))
        }
    }
    if (showDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = if (value == 0L) nowMs() else value)
        DatePickerDialog(onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = {
                val sel = state.selectedDateMillis
                if (sel != null) {
                    val utc = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = sel }
                    val local = Calendar.getInstance().apply {
                        set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), 9, 0, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    pendingDate = local.timeInMillis; showDate = false; showTime = true
                } else showDate = false
            }) { Text("Next", color = pal.accent) } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel", color = pal.text) } }) {
            DatePicker(state = state)
        }
    }
    if (showTime) {
        val base = calOf(if (value == 0L) nowMs() else value)
        val state = rememberTimePickerState(base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), false)
        AlertDialog(onDismissRequest = { showTime = false }, containerColor = pal.cardStrong,
            title = { Text("Pick time", color = pal.text, fontWeight = FontWeight.Bold) },
            text = { TimePicker(state = state) },
            confirmButton = { TextButton(onClick = {
                val c = calOf(pendingDate).apply {
                    set(Calendar.HOUR_OF_DAY, state.hour); set(Calendar.MINUTE, state.minute); set(Calendar.SECOND, 0)
                }
                onChange(c.timeInMillis); showTime = false
            }) { Text("OK", color = pal.accent) } },
            dismissButton = { TextButton(onClick = { showTime = false }) { Text("Cancel", color = pal.text) } })
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, hint: String = "Search") {
    val pal = LocalPal.current
    OutlinedTextField(value = value, onValueChange = onChange, placeholder = { Text(hint, color = pal.muted) },
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = pal.muted) },
        trailingIcon = if (value.isNotEmpty()) ({ IconButton(onClick = { onChange("") }) {
            Icon(Icons.Filled.Close, "Clear", tint = pal.muted) } }) else null,
        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = pal.text, unfocusedTextColor = pal.text,
            focusedBorderColor = pal.accent, unfocusedBorderColor = pal.border,
            cursorColor = pal.accent, focusedContainerColor = pal.card, unfocusedContainerColor = pal.card))
}

@Composable
fun CheckCircle(done: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    Box(Modifier.size(28.dp).clip(CircleShape)
        .background(if (done) pal.accent else Color.Transparent)
        .border(2.dp, if (done) pal.accent else pal.muted, CircleShape)
        .clickable { onClick() }, contentAlignment = Alignment.Center) {
        if (done) Icon(Icons.Filled.Check, "Done", tint = if (pal.dark) Color(0xFF17131F) else Color.White, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun TagPill(text: String, color: Color? = null) {
    val pal = LocalPal.current
    Box(Modifier.clip(RoundedCornerShape(50)).background((color ?: pal.accent).copy(alpha = 0.16f))
        .padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(text, color = color ?: pal.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun DeleteIconButton(onClick: () -> Unit) {
    val pal = LocalPal.current
    IconButton(onClick = onClick) { Icon(Icons.Filled.Delete, "Delete", tint = pal.error) }
}

fun priorityColor(p: String, pal: Palette): Color = when (p) {
    "Urgent" -> pal.error; "High" -> pal.warning; "Low" -> pal.muted; else -> pal.accent
}
