package com.noteflow.m2

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

/**
 * Apple HIG / GoodNotes 6 inspired native design system for 144Hz tablets.
 * Uses layered tonal surfaces, 0.5dp hairlines, top-lit specular glass rims,
 * G2-continuous squircle shapes, spring physics, and illustrated physical tool nibs.
 * Zero heavy live Modifier.blur over the ink canvas so 144Hz frame times stay under 6.94ms.
 */
object IosColors {
    // Dark mode layered surfaces (Apple HIG Dark Mode)
    val DarkBase = Color(0xFF000000)
    val DarkDesk = Color(0xFF0A0A0C)
    val DarkElevated = Color(0xFF1C1C1E)
    val DarkNested = Color(0xFF2C2C2E)
    val DarkPill = Color(0xFF3A3A3C)
    val DarkFrosted = Color(0xEB1C1C1E)
    val DarkHairline = Color.White.copy(alpha = 0.10f)
    val DarkLabelPrimary = Color(0xFFFFFFFF)
    val DarkLabelSecondary = Color(0xFF8E8E93)

    // Light mode layered surfaces (Apple HIG Light Mode)
    val LightBase = Color(0xFFF2F2F7)
    val LightDesk = Color(0xFFE5E5EA)
    val LightElevated = Color(0xFFFFFFFF)
    val LightNested = Color(0xFFF2F2F7)
    val LightPill = Color(0xFFE5E5EA)
    val LightFrosted = Color(0xF0FFFFFF)
    val LightHairline = Color.Black.copy(alpha = 0.08f)
    val LightLabelPrimary = Color(0xFF1C1C1E)
    val LightLabelSecondary = Color(0xFF636366)

    // Refined iOS accent tints
    val AccentBlueDark = Color(0xFF0A84FF)
    val AccentBlueLight = Color(0xFF007AFF)
    val AccentGreenDark = Color(0xFF30D158)
    val AccentGreenLight = Color(0xFF34C759)
    val AccentAmber = Color(0xFFFFD60A)
    val AccentRed = Color(0xFFFF453A)

    fun desk(dark: Boolean): Color = if (dark) DarkDesk else LightDesk
    fun elevated(dark: Boolean): Color = if (dark) DarkElevated else LightElevated
    fun nested(dark: Boolean): Color = if (dark) DarkNested else LightNested
    fun frosted(dark: Boolean): Color = if (dark) DarkFrosted else LightFrosted
    fun hairline(dark: Boolean): Color = if (dark) DarkHairline else LightHairline
    fun labelPrimary(dark: Boolean): Color = if (dark) DarkLabelPrimary else LightLabelPrimary
    fun labelSecondary(dark: Boolean): Color = if (dark) DarkLabelSecondary else LightLabelSecondary
    fun accent(dark: Boolean): Color = if (dark) AccentBlueDark else AccentBlueLight
    fun success(dark: Boolean): Color = if (dark) AccentGreenDark else AccentGreenLight
}

object IosSprings {
    val SnappyFloat = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )
    val NibRiseDp = spring<Dp>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMedium,
    )
    val PressScale = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow,
    )
}

/**
 * Pure-Kotlin G2-continuous squircle shape (60% corner smoothing) matching iPadOS/iOS corners.
 */
class SquircleShape(private val cornerRadius: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = min(with(density) { cornerRadius.toPx() }, min(size.width, size.height) * 0.5f)
        if (r <= 0.5f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        }
        val w = size.width
        val h = size.height
        // Smoothness factor pulls cubic control points toward the corner for iOS continuous curvature
        val smooth = min(r * 1.28f, min(w, h) * 0.5f)
        val c = r * 0.36f

        val path = Path().apply {
            moveTo(smooth, 0f)
            lineTo(w - smooth, 0f)
            cubicTo(w - c, 0f, w, c, w, smooth)
            lineTo(w, h - smooth)
            cubicTo(w, h - c, w - c, h, w - smooth, h)
            lineTo(smooth, h)
            cubicTo(c, h, 0f, h - c, 0f, h - smooth)
            lineTo(0f, smooth)
            cubicTo(0f, c, c, 0f, smooth, 0f)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Floating frosted pill surface with a 0.5dp top-lit specular inner rim and diffused shadow.
 */
fun Modifier.iosFrostedPill(
    darkMode: Boolean,
    cornerRadius: Dp = 22.dp,
    shadowElevation: Dp = 10.dp,
): Modifier {
    val shape = SquircleShape(cornerRadius)
    val rimBrush = if (darkMode) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.06f),
            ),
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.92f),
                Color.Black.copy(alpha = 0.08f),
            ),
        )
    }
    return this
        .shadow(
            elevation = shadowElevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (darkMode) 0.55f else 0.14f),
            spotColor = Color.Black.copy(alpha = if (darkMode) 0.65f else 0.18f),
        )
        .clip(shape)
        .background(IosColors.frosted(darkMode), shape)
        .border(width = 0.5.dp, brush = rimBrush, shape = shape)
}

/**
 * Tactile 0.95x GPU press-scale feedback using graphicsLayer (zero layout relayouts at 144Hz).
 */
fun Modifier.iosPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f,
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = IosSprings.PressScale,
        label = "iosPressScale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun IosVerticalHairline(
    darkMode: Boolean,
    height: Dp = 22.dp,
) {
    Box(
        modifier = Modifier
            .width(0.5.dp)
            .height(height)
            .background(IosColors.hairline(darkMode)),
    )
}

@Composable
fun IosHorizontalHairline(
    darkMode: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .height(0.5.dp)
            .background(IosColors.hairline(darkMode)),
    )
}

fun performIosTick(view: View) {
    runCatching { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}

fun performIosConfirm(view: View) {
    runCatching { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }
}

/**
 * GoodNotes / Apple PencilKit inspired physical tool dock button.
 * The illustrated nib rises upward with spring physics when selected.
 */
@Composable
fun IosToolDockItem(
    tool: ActiveTool,
    selected: Boolean,
    darkMode: Boolean,
    penKind: PenBrushKind,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val riseOffset by animateDpAsState(
        targetValue = if (selected) (-5).dp else 0.dp,
        animationSpec = IosSprings.NibRiseDp,
        label = "toolNibRise",
    )
    val bgColor = when {
        selected && darkMode -> Color.White.copy(alpha = 0.14f)
        selected && !darkMode -> Color.Black.copy(alpha = 0.08f)
        else -> Color.Transparent
    }
    val shape = SquircleShape(14.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = 40.dp, height = 38.dp)
            .iosPressScale(interactionSource, pressedScale = 0.92f)
            .clip(shape)
            .background(bgColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Canvas(
            modifier = Modifier
                .size(26.dp)
                .graphicsLayer {
                    translationY = riseOffset.toPx()
                },
        ) {
            val w = size.width
            val h = size.height
            val bodyStroke = if (darkMode) Color(0xFFE5E5EA) else Color(0xFF2C2C2E)
            val bodyFill = if (darkMode) Color(0xFF3A3A3C) else Color(0xFFD1D1D6)

            when (tool) {
                ActiveTool.PEN -> {
                    // Barrel body
                    val barrel = Path().apply {
                        moveTo(w * 0.28f, h * 0.96f)
                        lineTo(w * 0.28f, h * 0.44f)
                        lineTo(w * 0.72f, h * 0.44f)
                        lineTo(w * 0.72f, h * 0.96f)
                        close()
                    }
                    drawPath(barrel, color = bodyFill)
                    drawPath(barrel, color = bodyStroke.copy(alpha = 0.45f), style = Stroke(width = 1.4f))

                    // Color collar ring
                    drawRect(
                        color = accentColor,
                        topLeft = Offset(w * 0.28f, h * 0.50f),
                        size = Size(w * 0.44f, h * 0.16f),
                    )

                    // Nib cone shaped by pen kind (Ball / Fountain / Calligraphy)
                    val tip = Path().apply {
                        when (penKind) {
                            PenBrushKind.CALLIGRAPHY -> {
                                // Chiseled angled calligraphy nib
                                moveTo(w * 0.28f, h * 0.44f)
                                lineTo(w * 0.36f, h * 0.14f)
                                lineTo(w * 0.64f, h * 0.05f)
                                lineTo(w * 0.72f, h * 0.44f)
                                close()
                            }
                            PenBrushKind.FOUNTAIN -> {
                                // Classic pointed fountain nib
                                moveTo(w * 0.28f, h * 0.44f)
                                lineTo(w * 0.50f, h * 0.06f)
                                lineTo(w * 0.72f, h * 0.44f)
                                close()
                            }
                            PenBrushKind.BALL -> {
                                // Sleek technical ballpoint cone
                                moveTo(w * 0.30f, h * 0.44f)
                                lineTo(w * 0.46f, h * 0.12f)
                                lineTo(w * 0.54f, h * 0.12f)
                                lineTo(w * 0.70f, h * 0.44f)
                                close()
                            }
                        }
                    }
                    drawPath(tip, color = accentColor)
                    if (penKind == PenBrushKind.FOUNTAIN) {
                        // Fountain breather slit
                        drawLine(
                            color = if (darkMode) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.8f),
                            start = Offset(w * 0.50f, h * 0.10f),
                            end = Offset(w * 0.50f, h * 0.32f),
                            strokeWidth = 1.6f,
                        )
                    } else if (penKind == PenBrushKind.CALLIGRAPHY) {
                        // Crisp angled nib highlight
                        drawLine(
                            color = Color.White.copy(alpha = 0.75f),
                            start = Offset(w * 0.37f, h * 0.15f),
                            end = Offset(w * 0.63f, h * 0.07f),
                            strokeWidth = 2.0f,
                            cap = StrokeCap.Round,
                        )
                    }
                }

                ActiveTool.HIGHLIGHTER -> {
                    // Wide chisel marker body
                    val body = Path().apply {
                        moveTo(w * 0.20f, h * 0.96f)
                        lineTo(w * 0.20f, h * 0.40f)
                        lineTo(w * 0.80f, h * 0.40f)
                        lineTo(w * 0.80f, h * 0.96f)
                        close()
                    }
                    drawPath(body, color = bodyFill)
                    drawRect(
                        color = accentColor.copy(alpha = 0.88f),
                        topLeft = Offset(w * 0.20f, h * 0.50f),
                        size = Size(w * 0.60f, h * 0.22f),
                    )
                    // Angled chisel felt tip
                    val chisel = Path().apply {
                        moveTo(w * 0.30f, h * 0.40f)
                        lineTo(w * 0.30f, h * 0.18f)
                        lineTo(w * 0.70f, h * 0.08f)
                        lineTo(w * 0.70f, h * 0.40f)
                        close()
                    }
                    drawPath(chisel, color = accentColor)
                }

                ActiveTool.ERASER -> {
                    // Two-tone physical eraser sleeve + pink/coral rubber tip
                    drawRoundRect(
                        color = Color(0xFFFF8A80),
                        topLeft = Offset(w * 0.22f, h * 0.12f),
                        size = Size(w * 0.56f, h * 0.44f),
                        cornerRadius = CornerRadius(8f, 8f),
                    )
                    drawRoundRect(
                        color = if (darkMode) Color(0xFF48484A) else Color(0xFFD1D1D6),
                        topLeft = Offset(w * 0.18f, h * 0.46f),
                        size = Size(w * 0.64f, h * 0.48f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }

                ActiveTool.LASER -> {
                    // Glowing laser pointer tip
                    drawCircle(
                        color = accentColor.copy(alpha = 0.26f),
                        radius = w * 0.34f,
                        center = Offset(w * 0.50f, h * 0.24f),
                    )
                    drawCircle(
                        color = accentColor,
                        radius = w * 0.16f,
                        center = Offset(w * 0.50f, h * 0.24f),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.07f,
                        center = Offset(w * 0.50f, h * 0.24f),
                    )
                    drawRoundRect(
                        color = bodyFill,
                        topLeft = Offset(w * 0.34f, h * 0.42f),
                        size = Size(w * 0.32f, h * 0.52f),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                }

                ActiveTool.LASSO -> {
                    val lassoStroke = Stroke(
                        width = 2.4f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                    )
                    drawOval(
                        color = if (selected) IosColors.accent(darkMode) else bodyStroke,
                        topLeft = Offset(w * 0.14f, h * 0.18f),
                        size = Size(w * 0.72f, h * 0.60f),
                        style = lassoStroke,
                    )
                }

                ActiveTool.HAND_LINK -> {
                    // Minimalist pointer/link ring icon
                    val c = if (selected) IosColors.accent(darkMode) else bodyStroke
                    drawCircle(
                        color = c,
                        radius = w * 0.26f,
                        center = Offset(w * 0.50f, h * 0.46f),
                        style = Stroke(width = 2.4f),
                    )
                    drawCircle(
                        color = c,
                        radius = w * 0.09f,
                        center = Offset(w * 0.50f, h * 0.46f),
                    )
                }
            }
        }
    }
}

/**
 * Notewise-style quick thickness preset dot right inside the floating dock.
 */
@Composable
fun QuickThicknessDot(
    thicknessPx: Float,
    dotDiameterDp: Dp,
    selected: Boolean,
    darkMode: Boolean,
    inkColor: Color,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val ringColor = if (selected) IosColors.accent(darkMode) else Color.Transparent
    val bgColor = if (selected) IosColors.accent(darkMode).copy(alpha = 0.14f) else Color.Transparent

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(30.dp)
            .iosPressScale(interactionSource, pressedScale = 0.90f)
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .border(width = if (selected) 1.5.dp else 0.dp, color = ringColor, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(dotDiameterDp)
                .clip(CircleShape)
                .background(if (selected) inkColor else IosColors.labelPrimary(darkMode).copy(alpha = 0.75f)),
        )
    }
}

/**
 * Notewise / GoodNotes quick color swatch dot right inside the floating dock.
 */
@Composable
fun QuickColorDot(
    colorArgb: Int,
    selected: Boolean,
    darkMode: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val outerBorder = if (selected) IosColors.accent(darkMode) else IosColors.hairline(darkMode)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(28.dp)
            .iosPressScale(interactionSource, pressedScale = 0.88f)
            .clip(CircleShape)
            .border(width = if (selected) 2.dp else 0.5.dp, color = outerBorder, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 18.dp else 20.dp)
                .clip(CircleShape)
                .background(Color(colorArgb), CircleShape)
                .border(0.5.dp, Color.Black.copy(alpha = 0.22f), CircleShape),
        )
    }
}


/**
 * Shared GoodNotes-style Open-Notebooks Quick-Tab Bar.
 * Displayed across the Writing Canvas, All Pages overview, and Documents Library
 * so the user can jump between up to 5 open notebooks in 1 tap from anywhere.
 */
@Composable
fun OpenNotebookTabBar(
    openTabs: List<LibraryNotebookEntry>,
    activeNotebookId: String?,
    darkMode: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onAddClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (openTabs.isEmpty()) return
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(end = 8.dp),
    ) {
        items(openTabs, key = { it.id }) { tab ->
            val isActive = tab.id == activeNotebookId
            val pillBg = when {
                isActive && darkMode -> Color(0xFF1F3B68)
                isActive -> Color(0xFFD6E8FF)
                darkMode -> Color(0xFF1F2229)
                else -> Color(0xFFF2F4F8)
            }
            val pillBorder = when {
                isActive && darkMode -> Color(0xFF4C8DF6)
                isActive -> Color(0xFF2B6CB0)
                darkMode -> Color(0xFF343A46)
                else -> Color(0xFFD5DCE6)
            }
            val textColor = when {
                isActive && darkMode -> Color.White
                isActive -> Color(0xFF0E2A4D)
                darkMode -> Color(0xFFD0D5DF)
                else -> Color(0xFF334155)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = pillBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, pillBorder),
                shadowElevation = if (isActive) 2.dp else 0.dp,
            ) {
                Row(
                    modifier = Modifier
                        .clickable { onSelectTab(tab.id) }
                        .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tab.title.ifBlank { "Untitled" },
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 156.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable { onCloseTab(tab.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close tab",
                            tint = textColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }
        }
        if (onAddClick != null) {
            item(key = "add_tab_btn") {
                Surface(
                    shape = CircleShape,
                    color = if (darkMode) Color(0xFF1F2229) else Color(0xFFF2F4F8),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (darkMode) Color(0xFF343A46) else Color(0xFFD5DCE6),
                    ),
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clickable { onAddClick() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Library / New tab",
                            tint = if (darkMode) Color(0xFFD0D5DF) else Color(0xFF334155),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
