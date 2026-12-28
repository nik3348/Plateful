package com.eightbitstack.plateful

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun Kicker(
    text: String,
    color: Color = PlatefulTheme.ok,
    modifier: Modifier = Modifier
) {
    Text(
        text = PlatefulTheme.label(text),
        fontFamily = PlatefulTheme.mono,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = PlatefulTheme.tracking(1.5.sp),
        fontStyle = if (LocalSkin.current.style == SkinStyle.BOOK) FontStyle.Italic else null,
        color = color,
        modifier = modifier
    )
}

@Composable
fun ChunkyButton(
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    variant: String = "primary", // "primary", "outline", "ghost", "danger"
    size: String = "md", // "sm", "md", "lg"
    icon: (@Composable () -> Unit)? = null,
    fullWidth: Boolean = false,
    enabled: Boolean = true,
    pressed: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressedInteraction by interactionSource.collectIsPressedAsState()
    val actualPressed = (isPressedInteraction || pressed) && enabled

    val palette = PlatefulTheme.activePalette
    val flat = variant == "ghost" || variant == "danger"
    val sc = if (enabled) (if (variant == "primary") palette.deep else PlatefulTheme.shadowBase) else Color.Transparent

    val height = when (size) {
        "sm" -> 40.dp
        "lg" -> 52.dp
        else -> 48.dp
    }

    val paddingValues = when (size) {
        "sm" -> PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        "lg" -> PaddingValues(horizontal = 22.dp, vertical = 14.dp)
        else -> PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    }

    val fontSize = when (size) {
        "sm" -> 12.sp
        "lg" -> 15.sp
        else -> 13.sp
    }

    val bg = if (enabled) {
        when (variant) {
            "primary" -> palette.primary
            "ghost", "danger" -> Color.Transparent
            else -> PlatefulTheme.surface
        }
    } else {
        if (flat) Color.Transparent else PlatefulTheme.bgSubtle
    }

    val textColor = if (enabled) {
        when (variant) {
            "primary" -> PlatefulTheme.onPrimary
            "danger" -> PlatefulTheme.dangerText
            else -> PlatefulTheme.ink
        }
    } else {
        PlatefulTheme.inkMute
    }

    val borderColor = if (LocalDarkMode.current) PlatefulTheme.control else PlatefulTheme.ink
    val border = if (enabled) {
        when (variant) {
            "outline" -> Modifier.border(PlatefulTheme.stroke(2.dp), borderColor, PlatefulTheme.buttonCorner(12.dp))
            "ghost", "danger" -> Modifier
            else -> Modifier.border(PlatefulTheme.stroke(1.5.dp), if (variant == "primary") palette.primary else borderColor, PlatefulTheme.buttonCorner(12.dp))
        }
    } else {
        if (flat) Modifier else Modifier.border(PlatefulTheme.stroke(1.5.dp), PlatefulTheme.line, PlatefulTheme.buttonCorner(12.dp))
    }

    val raised = LocalSkin.current.shadows
    val offset = if (actualPressed && raised) 4.dp else 0.dp
    val shadowOffset = if (actualPressed) 0.dp else 4.dp

    Box(
        modifier = modifier
            // A flat button cannot sink when pressed, so it fades
            .alpha(if (actualPressed && !raised) 0.6f else 1f)
            // Size to content: the inner shadow/body boxes use fillMaxSize, which
            // would otherwise greedily fill the incoming max width and starve siblings
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier.width(IntrinsicSize.Max))
            .heightIn(min = 48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxWidth().height(height)) {
            // Shadow (drawn underneath offset button)
            if (raised && !flat && enabled && shadowOffset > 0.dp) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 4.dp, top = 4.dp)
                        .background(sc, PlatefulTheme.buttonCorner(12.dp))
                )
            }

            // Button body
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = if (actualPressed || !raised) 0.dp else 4.dp, bottom = if (actualPressed || !raised) 0.dp else 4.dp)
                    .offset(x = offset, y = offset)
                    .clip(PlatefulTheme.buttonCorner(12.dp))
                    .background(bg)
                    .then(border)
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.wrapContentSize()
                ) {
                    if (icon != null) {
                        icon()
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = PlatefulTheme.label(text),
                        color = textColor,
                        fontFamily = PlatefulTheme.mono,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = PlatefulTheme.tracking(1.2.sp)
                    )
                }
            }
        }
    }
}

@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val mod = modifier
        .cardFrame(if (border) PlatefulTheme.line else Color.Transparent)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)

    Box(modifier = mod, content = content)
}

@Composable
fun Toggle(
    value: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: String = "md"
) {
    val W = if (size == "sm") 36.dp else 44.dp
    val H = if (size == "sm") 22.dp else 26.dp
    val dot = H - 4.dp
    val palette = PlatefulTheme.activePalette

    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(value = value, role = Role.Switch, onValueChange = onChange),
        contentAlignment = Alignment.CenterEnd
    ) {
    Box(
        modifier = Modifier
            .size(W, H)
            .clip(RoundedCornerShape(H))
            .background(if (value) palette.primary else PlatefulTheme.control)
            .padding(2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dot)
                .offset(x = if (value) W - dot - 4.dp else 0.dp)
                .clip(RoundedCornerShape(50))
                .background(if (value) PlatefulTheme.onPrimary else Color.White)
        )
    }
    }
}

@Composable
fun CheckBox(checked: Boolean, label: String, onToggle: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(PlatefulTheme.corner(6.dp))
                .border(
                    PlatefulTheme.stroke(1.5.dp),
                    if (checked) PlatefulTheme.activePalette.primary else PlatefulTheme.outline,
                    PlatefulTheme.corner(6.dp)
                )
                .background(if (checked) PlatefulTheme.activePalette.primary else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            if (checked) GlyphIcon(Glyph.CHECK, PlatefulTheme.onPrimary, size = 14.dp)
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    ChunkyButton(
        onClick = onBack,
        text = "Back",
        variant = "ghost",
        size = "sm",
        icon = { GlyphIcon(Glyph.ARROW_LEFT, PlatefulTheme.ink, size = 14.dp) }
    )
}

/** A small icon button for screen headers. */
@Composable
fun HeaderIcon(icon: Glyph, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        GlyphIcon(icon, if (enabled) PlatefulTheme.inkMute else PlatefulTheme.line, size = 22.dp)
    }
}

/** Asks the screen of [tab] to open an item, or a new form when [id] is null. */
data class OpenRequest(val tab: String, val id: String?)

@Composable
fun HandleOpenRequest(request: OpenRequest?, onHandled: () -> Unit, open: (id: String?) -> Unit) {
    LaunchedEffect(request) {
        if (request != null) {
            open(request.id)
            onHandled()
        }
    }
}

/** The add button that floats above the tab bar. */
@Composable
fun BoxScope.AddButton(text: String, onClick: () -> Unit) {
    ChunkyButton(
        onClick = onClick,
        text = text,
        size = "sm",
        icon = { GlyphIcon(Glyph.PLUS, PlatefulTheme.onPrimary, size = 14.dp) },
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = 108.dp, end = 12.dp)
            .widthIn(min = 80.dp)
    )
}

@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PlatefulTheme.inkMute,
    bg: Color = PlatefulTheme.bgSubtle,
    icon: (@Composable () -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(bg, PlatefulTheme.corner(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        if (icon != null) {
            icon()
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(
            text = PlatefulTheme.label(text),
            fontFamily = PlatefulTheme.mono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = PlatefulTheme.tracking(0.8.sp),
            color = color
        )
    }
}

@Composable
fun FilterChip(
    active: Boolean,
    onClick: () -> Unit,
    text: String,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .selectable(selected = active, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(PlatefulTheme.corner(999.dp))
            .background(if (active) PlatefulTheme.ink else PlatefulTheme.surface)
            .border(PlatefulTheme.stroke(1.5.dp), if (active) PlatefulTheme.ink else PlatefulTheme.outline, PlatefulTheme.corner(999.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = PlatefulTheme.label(text),
            fontFamily = PlatefulTheme.mono,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = PlatefulTheme.tracking(1.sp),
            color = if (active) PlatefulTheme.bg else PlatefulTheme.ink
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(PlatefulTheme.corner(999.dp))
                    .background(if (active) PlatefulTheme.ink.copy(alpha = 0.18f) else PlatefulTheme.bgSubtle)
                    .padding(horizontal = 5.dp)
            ) {
                Text(
                    text = count.toString(),
                    fontSize = 12.sp,
                    color = if (active) PlatefulTheme.bg else PlatefulTheme.inkMute
                )
            }
        }
    }
    }
}

@Composable
fun Field(
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        Kicker(text = label, color = PlatefulTheme.inkMute, modifier = Modifier.padding(bottom = 6.dp))
        content()
        if (hint != null) {
            Text(
                text = hint,
                fontSize = 12.sp,
                color = PlatefulTheme.inkMute,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun TextInput(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    autoFocus: Boolean = false,
    singleLine: Boolean = true
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(autoFocus) {
        if (autoFocus) focusRequester.requestFocus()
    }

    Box(
        modifier = modifier
            .onFocusChanged { isFocused = it.hasFocus } // the field inside has the focus, not this box
            .border(
                PlatefulTheme.stroke(1.5.dp),
                if (isFocused) PlatefulTheme.activePalette.primary else PlatefulTheme.outline,
                PlatefulTheme.corner(10.dp)
            )
            .background(PlatefulTheme.bg, PlatefulTheme.corner(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusRequester.requestFocus()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            textStyle = TextStyle(
                fontFamily = PlatefulTheme.sans,
                fontSize = 15.sp,
                color = PlatefulTheme.ink
            ),
            cursorBrush = SolidColor(PlatefulTheme.ink), // black by default, which dark mode hides
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 15.sp,
                        color = PlatefulTheme.inkMute,
                        fontFamily = PlatefulTheme.sans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                innerTextField()
            }
        )
    }
}

@Composable
fun DateField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    PickerBox(icon = Glyph.CALENDAR, text = value, placeholder = "No date", modifier = modifier) {
        val (year, month, day) = value.ifEmpty { DateUtils.getTodayPlusDays(0) }.split("-").map { it.toInt() }
        DatePickerDialog(context, { _, y, m, d -> onChange("%04d-%02d-%02d".format(y, m + 1, d)) }, year, month - 1, day).show()
    }
}

@Composable
fun TimeField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    PickerBox(icon = Glyph.CLOCK, text = value, placeholder = "Select time", modifier = modifier) {
        val parts = value.split(":")
        TimePickerDialog(
            context,
            { _, hour, minute -> onChange("%02d:%02d".format(hour, minute)) },
            parts.getOrNull(0)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 9,
            parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 0..59 } ?: 0,
            true
        ).show()
    }
}

@Composable
private fun PickerBox(
    icon: Glyph,
    text: String,
    placeholder: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .border(PlatefulTheme.stroke(1.5.dp), PlatefulTheme.outline, PlatefulTheme.corner(10.dp))
            .background(PlatefulTheme.bg, PlatefulTheme.corner(10.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlyphIcon(icon, size = 16.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text.ifEmpty { placeholder },
                fontSize = 15.sp,
                color = if (text.isEmpty()) PlatefulTheme.inkMute else PlatefulTheme.ink,
                fontFamily = PlatefulTheme.mono
            )
        }
    }
}

/** "1 step", "2 steps" */
fun plural(count: Int, word: String) = if (count == 1) "1 $word" else "$count ${word}s"

@Composable
fun ConfirmDialog(title: String, text: String?, confirm: String, dismiss: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontFamily = PlatefulTheme.serif) },
        text = text?.let { { Text(it) } },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirm, color = PlatefulTheme.dangerText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismiss, color = PlatefulTheme.ink) }
        },
        containerColor = PlatefulTheme.surface,
        titleContentColor = PlatefulTheme.ink,
        textContentColor = PlatefulTheme.inkSoft
    )
}

/** Lets a form inside a [Sheet] protect unsaved typing. */
class SheetGuard {
    /** Set by the form. While true, closing the sheet asks first. */
    var changed = false
    /** Closes the sheet, asking first if needed. For Cancel buttons. */
    var close: () -> Unit = {}
}

val LocalSheetGuard = staticCompositionLocalOf { SheetGuard() }

@Composable
fun Sheet(
    open: Boolean,
    onClose: () -> Unit,
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var isRendered by remember { mutableStateOf(false) }
    // 0 = resting, 1 = pushed fully below the screen by its own height
    val progress = remember { Animatable(1f) }
    var sheetHeightPx by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(open) {
        if (open) {
            isRendered = true
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
            )
        } else if (isRendered) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
            )
            isRendered = false
        }
    }

    if (!isRendered) return

    val guard = remember { SheetGuard() }
    var confirmDiscard by remember { mutableStateOf(false) }
    val currentOnClose by rememberUpdatedState(onClose)
    val requestClose = remember { { if (guard.changed) confirmDiscard = true else currentOnClose() } }
    guard.close = requestClose

    // Scrim disappears fluidly as sheet moves down
    val scrimAlpha = (1f - progress.value.coerceIn(0f, 1f)) * 0.4f

    // A dialog has its own window, so the scrim covers the tab bar too. Unlike a popup it is told
    // where the keyboard is, so the sheet can sit on top of it.
    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
    val view = LocalView.current
    val dark = LocalDarkMode.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        window.setDimAmount(0f) // the scrim below does this
        window.setWindowAnimations(0) // and the sheet slides by itself
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(PlatefulTheme.scrim.copy(alpha = scrimAlpha))
            .pointerInput(Unit) {
                detectTapGestures(onTap = { requestClose() })
            }
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // With the keyboard up there is little room, so the sheet may use nearly all of it
        val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (keyboardUp) maxHeight - 8.dp else maxHeight * 0.85f)
                .onSizeChanged { sheetHeightPx = it.height }
                // Until measured, push the sheet far offscreen so it never flashes
                .offset {
                    val travel = if (sheetHeightPx > 0) sheetHeightPx else 100_000
                    IntOffset(0, (progress.value * travel).roundToInt())
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            val dragged = progress.value > 0.25f
                            // LaunchedEffect(open) finishes the slide from the dragged position
                            if (dragged) requestClose()
                            if (!dragged || guard.changed) {
                                scope.launch {
                                    progress.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy))
                                }
                            }
                        },
                        onDrag = { change: PointerInputChange, dragAmount: Offset ->
                            change.consume()
                            if (sheetHeightPx > 0) {
                                val newVal = (progress.value + dragAmount.y / sheetHeightPx).coerceIn(0f, 1f)
                                scope.launch { progress.snapTo(newVal) }
                            }
                        }
                    )
                }
                .clip(RoundedCornerShape(topStart = PlatefulTheme.radius(24.dp), topEnd = PlatefulTheme.radius(24.dp)))
                .background(PlatefulTheme.surface)
                .border(PlatefulTheme.stroke(1.dp), PlatefulTheme.line, RoundedCornerShape(topStart = PlatefulTheme.radius(24.dp), topEnd = PlatefulTheme.radius(24.dp)))
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { /* Prevent clicks through sheet */ })
                }
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .size(36.dp, 4.dp)
                        .clip(PlatefulTheme.corner(999.dp))
                        .background(PlatefulTheme.dragHandle)
                        .align(Alignment.CenterHorizontally)
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (title != null) {
                    val framed = LocalSkin.current.style == SkinStyle.BOOK
                    Text(
                        text = title,
                        fontFamily = PlatefulTheme.serif,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = PlatefulTheme.ink,
                        textAlign = if (framed) TextAlign.Center else null,
                        modifier = Modifier
                            .padding(bottom = 14.dp)
                            .then(if (framed) Modifier.fillMaxWidth().border(1.dp, PlatefulTheme.line).padding(12.dp) else Modifier)
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    CompositionLocalProvider(LocalSheetGuard provides guard, content = content)
                }
            }
        }
    }
    }

    if (confirmDiscard) {
        ConfirmDialog(
            title = "Discard changes?",
            text = null,
            confirm = "Discard",
            dismiss = "Keep editing",
            onConfirm = {
                confirmDiscard = false
                onClose()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
}

/** A form in a [Sheet]: the fields scroll, and Cancel and Save stay in view above the keyboard. */
@Composable
fun SheetForm(onSave: () -> Unit, canSave: Boolean, fields: @Composable ColumnScope.() -> Unit) {
    val sheet = LocalSheetGuard.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = fields)
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ChunkyButton(onClick = { sheet.close() }, text = "Cancel", variant = "outline", modifier = Modifier.weight(1f))
            ChunkyButton(onClick = onSave, text = "Save", modifier = Modifier.weight(1f), enabled = canSave)
        }
    }
}

data class SwipeAction(
    val icon: Glyph,
    val color: Color,
    val onTrigger: () -> Unit
)

@Composable
fun SwipeableRow(
    leftAction: SwipeAction?,
    rightAction: SwipeAction?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var rowWidthPx by remember { mutableStateOf(0) }
    val threshold = rowWidthPx * 0.45f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { rowWidthPx = it.width }
    ) {
        // Reveal layer — matchParentSize() sizes to the content child so it's always flush
        val isLeft = offsetX.value < 0f
        val action = if (offsetX.value != 0f) (if (isLeft) leftAction else rightAction) else null
        if (action != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(action.color),
                contentAlignment = if (isLeft) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                    GlyphIcon(action.icon, readableOn(action.color), size = 24.dp)
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                    state = androidx.compose.foundation.gestures.rememberDraggableState { delta ->
                        val newOffset = offsetX.value + delta
                        val clamped = when {
                            newOffset < 0f && leftAction == null -> 0f
                            newOffset > 0f && rightAction == null -> 0f
                            else -> newOffset.coerceIn(-rowWidthPx * 0.6f, rowWidthPx * 0.6f)
                        }
                        scope.launch { offsetX.snapTo(clamped) }
                    },
                    onDragStopped = {
                        val triggered = when {
                            offsetX.value < -threshold && leftAction != null -> leftAction
                            offsetX.value > threshold && rightAction != null -> rightAction
                            else -> null
                        }
                        scope.launch {
                            offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
                        }
                        triggered?.onTrigger?.invoke()
                    }
                )
        ) {
            content()
        }
    }
}
