package com.wateralarms.waterreminder.ui.components

import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import com.wateralarms.waterreminder.data.formatVolume
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wateralarms.waterreminder.ui.theme.HydroColors
import com.wateralarms.waterreminder.ui.theme.MaxContentWidth
import com.wateralarms.waterreminder.ui.theme.Spacing
import com.wateralarms.waterreminder.ui.theme.fs
import com.wateralarms.waterreminder.ui.theme.hexAlpha

val EaseOutCubic = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

enum class CardShadow(val elevation: Dp, val tint: Color) {
    None(0.dp, Color.Black),
    Sm(2.dp, Color.Black),
    Md(4.dp, HydroColors.primary),
    Lg(8.dp, Color.Black),
}

@Composable
fun GradientBackground(
    colors: List<Color> = listOf(HydroColors.background, HydroColors.backgroundGradientEnd),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Brush.linearGradient(colors, Offset.Zero, Offset(size.width * 0.3f, size.height)))
            },
    ) {
        content()
        // Keeps scrolled content from running under the clock and battery icons.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(colors.first().copy(alpha = 0.94f)),
        )
    }
}

/** The tab screens use a slightly bluer end stop. */
val TabGradient = listOf(HydroColors.background, HydroColors.backgroundTabEnd)

@Composable
fun HydroCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    shadow: CardShadow = CardShadow.Sm,
    background: Color = HydroColors.surface,
    radius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    Column(
        modifier
            .then(
                if (shadow != CardShadow.None) {
                    Modifier.shadow(shadow.elevation, shape, ambientColor = shadow.tint, spotColor = shadow.tint)
                } else {
                    Modifier
                },
            )
            .clip(shape)
            .background(background)
            .padding(padding),
        content = content,
    )
}

/** Primary gradient pill button with a light haptic tap. */
@Composable
fun HydroButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val colors = if (enabled) {
        listOf(HydroColors.primary, HydroColors.primaryDark)
    } else {
        listOf(Color(0xFFB0C4DE), Color(0xFFA0B4CE))
    }
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(100.dp))
            .background(Brush.horizontalGradient(colors))
            .clickable(enabled = enabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 16.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = fs(16), fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BackLink(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "← Back") {
    Text(
        label,
        color = HydroColors.primary,
        fontSize = fs(16),
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

/** Circular progress ring that animates from 0 to [percentage] (0–100). */
@Composable
fun ProgressRing(
    percentage: Int,
    size: Dp,
    strokeWidth: Dp,
    modifier: Modifier = Modifier,
    trackColor: Color = HydroColors.ringTrack,
    progressColor: Color = HydroColors.primary,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(percentage) {
        progress.animateTo(percentage.coerceIn(0, 100) / 100f, tween(1200, easing = EaseOutCubic))
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            if (progress.value > 0f) {
                drawArc(
                    progressColor, -90f, 360f * progress.value, false, Offset(inset, inset), arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

/** Horizontal progress bar (0–1) that eases to its value. */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    trackColor: Color = HydroColors.ringTrack,
    fillColor: Color = HydroColors.primary,
    animated: Boolean = true,
) {
    val value = remember { Animatable(0f) }
    LaunchedEffect(progress) {
        val target = progress.coerceIn(0f, 1f)
        if (animated) value.animateTo(target, tween(600, easing = EaseOutCubic)) else value.snapTo(target)
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(trackColor),
    ) {
        if (value.value > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(value.value)
                    .height(height)
                    .clip(RoundedCornerShape(height / 2))
                    .background(fillColor),
            )
        }
    }
}

@Composable
fun HydroToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 0.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "thumb")
    val trackColor by animateColorAsState(if (checked) HydroColors.primary else Color(0xFFD1D5DB), label = "track")
    Box(
        Modifier
            .width(50.dp)
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                onCheckedChange(!checked)
            }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape),
        )
    }
}

@Composable
fun StepIndicator(currentStep: Int, totalSteps: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(totalSteps) { i ->
            val current = i == currentStep - 1
            val active = i < currentStep
            Box(
                Modifier
                    .width(if (current) 24.dp else 8.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when {
                            current -> HydroColors.primary
                            active -> HydroColors.primary.copy(alpha = 0.4f)
                            else -> Color(0xFFD1D5DB)
                        },
                    ),
            )
        }
    }
}

/** Grey pill track with one highlighted option (kg/lb, history tabs). */
@Composable
fun <T> SegmentedPills(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    fontSize: Int = 14,
) {
    Row(
        modifier
            .clip(RoundedCornerShape(100.dp))
            .background(HydroColors.border)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val active = value == selected
            Box(
                Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .clip(RoundedCornerShape(100.dp))
                    .background(if (active) HydroColors.primary else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp, horizontal = if (fillWidth) 0.dp else 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = fs(fontSize),
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) Color.White else HydroColors.textSecondary,
                )
            }
        }
    }
}

/** Rounded name input with a leading 👤, bordered blue once it has text. */
@Composable
fun NameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDone: () -> Unit = {},
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HydroColors.surface)
            .border(2.dp, if (value.isNotEmpty()) HydroColors.primary else HydroColors.border, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("👤", fontSize = fs(18))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text("Enter your name", fontSize = fs(16), color = HydroColors.textTertiary)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(fontSize = fs(16), color = HydroColors.textPrimary, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(HydroColors.primary),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Light-blue tinted info box used under forms. */
@Composable
fun InfoBox(modifier: Modifier = Modifier, alpha: Int = 0x12, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(HydroColors.primary.hexAlpha(alpha))
            .border(1.dp, HydroColors.primary.hexAlpha(0x22), shape)
            .padding(12.dp),
        content = content,
    )
}

/**
 * Scrollable, centred content column capped at [MaxContentWidth], with the
 * status bar (and optionally the navigation bar) inset applied as padding.
 */
@Composable
fun ScreenColumn(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = Spacing.md,
    topExtra: Dp = 8.dp,
    bottomExtra: Dp = Spacing.xl,
    includeNavBar: Boolean = false,
    spacing: Dp = 0.dp,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = if (includeNavBar) WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier
                .widthIn(max = MaxContentWidth)
                .fillMaxWidth()
                .padding(PaddingValues(start = horizontalPadding, end = horizontalPadding, top = top + topExtra, bottom = bottom + bottomExtra)),
            verticalArrangement = Arrangement.spacedBy(spacing),
            horizontalAlignment = horizontalAlignment,
            content = content,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        fontSize = fs(12),
        fontWeight = FontWeight.Bold,
        color = HydroColors.textSecondary,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
        modifier = modifier.padding(start = 4.dp),
    )
}

@Composable
fun CenteredText(text: String, size: Int, color: Color, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier, lineHeight: Int? = null) {
    Text(
        text,
        fontSize = fs(size),
        color = color,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        lineHeight = lineHeight?.let { fs(it) } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
        modifier = modifier,
    )
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

@Composable
fun Dim(alpha: Float, content: @Composable () -> Unit) = Box(Modifier.alpha(alpha)) { content() }

/** The user's volume unit ("l" | "ml"), provided once at the root. */
val LocalVolumeUnit = compositionLocalOf { "l" }

/** A volume formatted in the user's chosen unit. */
@Composable
@ReadOnlyComposable
fun vol(ml: Int): String = formatVolume(ml, LocalVolumeUnit.current)
