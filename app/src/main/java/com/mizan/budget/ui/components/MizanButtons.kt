package com.mizan.budget.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import com.mizan.budget.MizanTab
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.mizanColors
import com.mizan.budget.ui.theme.segmentedItemShape

/**
 * Google Photos–inspired Material 3 Expressive Floating Bottom Bar + Detached Action FAB.
 * Overlaid edge-to-edge above a soft bottom scrim so scrolling lists glide behind it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MizanGooglePhotosBottomBar(
    visible: Boolean,
    currentTab: MizanTab,
    onSelectTab: (MizanTab) -> Unit,
    onFabClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scheme = MaterialTheme.colorScheme
    val isDark = MaterialTheme.mizanColors.isDark

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Non-intercepting soft vertical scrim for seamless edge-to-edge legibility
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp + navBarBottom)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.52f to scheme.surface.copy(alpha = 0.72f),
                            1.0f to scheme.surface.copy(alpha = 0.96f)
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) { it } +
                fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()),
            exit = slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it } +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
        ) {
            Row(
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Part A: Floating Pill Navigation Capsule (256dp x 64dp)
                val capsuleColor = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
                val capsuleBorder = BorderStroke(
                    width = 1.dp,
                    color = scheme.outlineVariant.copy(alpha = if (isDark) 0.70f else 0.45f)
                )

                Surface(
                    shape = CircleShape,
                    color = capsuleColor,
                    shadowElevation = if (isDark) 12.dp else 10.dp,
                    border = capsuleBorder,
                    modifier = Modifier
                        .width(256.dp)
                        .height(64.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MizanTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            val activeContainer = if (tab == MizanTab.KITCHEN) {
                                scheme.tertiaryContainer
                            } else {
                                scheme.primaryContainer
                            }
                            val activeContent = if (tab == MizanTab.KITCHEN) {
                                scheme.onTertiaryContainer
                            } else {
                                scheme.onPrimaryContainer
                            }
                            val bg by animateColorAsState(
                                targetValue = if (selected) activeContainer else Color.Transparent,
                                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                label = "navBg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (selected) activeContent else scheme.onSurfaceVariant,
                                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                                label = "navFg"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.0f else 0.92f,
                                animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                                label = "navIconScale"
                            )

                            val iconVector = when (tab) {
                                MizanTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                                MizanTab.BUDGETS -> if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
                                MizanTab.KITCHEN -> if (selected) Icons.Rounded.Restaurant else Icons.Outlined.Restaurant
                            }

                            Surface(
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    }
                                },
                                shape = CircleShape,
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .semantics { role = Role.Tab }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = iconVector,
                                        contentDescription = tab.label,
                                        tint = fg,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .scale(iconScale)
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = fg,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // Part B: Detached Contextual Morphing Action FAB (64dp x 64dp)
                val isKitchen = currentTab == MizanTab.KITCHEN
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()

                val targetCorner by animateDpAsState(
                    targetValue = when {
                        isPressed && isKitchen -> 14.dp
                        isPressed -> 20.dp
                        isKitchen -> 22.dp
                        else -> 32.dp
                    },
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "fabCorner"
                )
                val fabScale by animateFloatAsState(
                    targetValue = if (isPressed) 0.94f else 1f,
                    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
                    label = "fabScale"
                )
                val fabContainer by animateColorAsState(
                    targetValue = if (isKitchen) scheme.tertiary else scheme.primary,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "fabContainer"
                )
                val fabContent by animateColorAsState(
                    targetValue = if (isKitchen) scheme.onTertiary else scheme.onPrimary,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "fabContent"
                )

                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onFabClick()
                    },
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(targetCorner),
                    color = fabContainer,
                    contentColor = fabContent,
                    shadowElevation = if (isDark) 10.dp else 8.dp,
                    modifier = Modifier
                        .size(64.dp)
                        .scale(fabScale)
                        .semantics { role = Role.Button }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val fastSpatialFloat = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                        val fastEffectsFloat = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                        AnimatedContent(
                            targetState = isKitchen,
                            transitionSpec = {
                                (scaleIn(fastSpatialFloat, initialScale = 0.72f) +
                                    fadeIn(fastEffectsFloat)) togetherWith
                                    (scaleOut(fastSpatialFloat, targetScale = 0.72f) +
                                        fadeOut(fastEffectsFloat))
                            },
                            label = "fabIcon"
                        ) { kitchen ->
                            if (kitchen) {
                                Icon(
                                    imageVector = Icons.Rounded.AddShoppingCart,
                                    contentDescription = "Add grocery item",
                                    modifier = Modifier.size(25.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add transaction",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Editorial Material 3 Expressive screen header with circular 48dp touch-target menu icon,
 * bold Bricolage Grotesque title, and trailing contextual pills.
 */
@Composable
fun ExpressiveScreenHeader(
    title: String,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector = Icons.Rounded.Menu,
    leadingContentDescription: String = "Open navigation menu",
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveCircleIconButton(
            icon = leadingIcon,
            contentDescription = leadingContentDescription,
            onClick = onMenuClick
        )
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = trailingContent
        )
    }
}

@Composable
fun ExpressiveCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(21.dp))
            }
        }
    }
}

@Composable
fun ExpressiveHeaderPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            modifier = Modifier.height(40.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Interactive Cycle Navigator bar with directional AnimatedContent slide & Today jump pill.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCycleNavigator(
    cycleLabel: String,
    isCurrentCycle: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onJumpToToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var direction by remember { mutableIntStateOf(1) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.height(48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = {
                        direction = -1
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPrevious()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Rounded.ChevronLeft,
                        contentDescription = "Previous billing cycle",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                val cycleSpatial = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.IntOffset>()
                val cycleEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                AnimatedContent(
                    targetState = cycleLabel,
                    transitionSpec = {
                        val slideIn = slideInHorizontally(cycleSpatial) { w ->
                            if (direction >= 0) w / 3 else -w / 3
                        } + fadeIn(cycleEffects)
                        val slideOut = slideOutHorizontally(cycleSpatial) { w ->
                            if (direction >= 0) -w / 3 else w / 3
                        } + fadeOut(cycleEffects)
                        slideIn togetherWith slideOut
                    },
                    label = "cycleLabel"
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFeatureSettings = TabularFeatureSettings
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                IconButton(
                    onClick = {
                        direction = 1
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onNext()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = "Next billing cycle",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !isCurrentCycle,
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec())
        ) {
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onJumpToToday()
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Connected Material 3 Expressive ButtonGroup built with official ToggleButton morphing shapes.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    items: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    labelOf: (T) -> String,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    checkedContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    checkedContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    uncheckedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    uncheckedContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    val haptic = LocalHapticFeedback.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        items.forEachIndexed { index, item ->
            val isSelected = item == selected
            val shapes = when {
                items.size == 1 -> ToggleButtonDefaults.shapes(
                    shape = CircleShape,
                    pressedShape = RoundedCornerShape(14.dp),
                    checkedShape = CircleShape
                )
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == items.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }

            TonalToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    if (!isSelected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(item)
                    }
                },
                shapes = shapes,
                colors = ToggleButtonDefaults.tonalToggleButtonColors(
                    containerColor = uncheckedContainerColor,
                    contentColor = uncheckedContentColor,
                    checkedContainerColor = checkedContainerColor,
                    checkedContentColor = checkedContentColor
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(height)
            ) {
                Text(
                    text = labelOf(item),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Renders any MaterialShapes RoundedPolygon as an expressive visual anchor container.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveShapeBadge(
    polygon: RoundedPolygon,
    containerColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape: Shape = polygon.toShape()
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Smooth animated LinearWavyProgressIndicator wrapping M3 1.5.0 wavy API.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveWavyLinearMeter(
    progress: Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    wavelength: Dp = 26.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "wavyLinear"
    )
    val strokePx = with(LocalDensity.current) { (height * 0.44f).coerceAtLeast(3.5.dp).toPx() }
    val stroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }

    LinearWavyProgressIndicator(
        progress = { animated },
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        color = color,
        trackColor = trackColor,
        stroke = stroke,
        trackStroke = stroke,
        amplitude = { p -> if (p <= 0.02f || p >= 0.99f) 0f else 1f },
        wavelength = wavelength
    )
}

/**
 * Smooth animated CircularWavyProgressIndicator wrapping an expressive inner MaterialShapes badge.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveWavyRingBadge(
    progress: Float,
    ringColor: Color,
    trackColor: Color,
    innerPolygon: RoundedPolygon,
    innerContainerColor: Color,
    modifier: Modifier = Modifier,
    diameter: Dp = 60.dp,
    innerSize: Dp = 42.dp,
    strokeWidth: Dp = 4.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = WavyProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "wavyCircular"
    )
    val strokePx = with(LocalDensity.current) { strokeWidth.toPx() }
    val stroke = remember(strokePx) { Stroke(width = strokePx, cap = StrokeCap.Round) }

    Box(
        modifier = modifier.size(diameter),
        contentAlignment = Alignment.Center
    ) {
        CircularWavyProgressIndicator(
            progress = { animated },
            modifier = Modifier.fillMaxSize(),
            color = ringColor,
            trackColor = trackColor,
            stroke = stroke,
            trackStroke = stroke,
            amplitude = { p -> if (p <= 0.02f || p >= 0.99f) 0f else 0.85f },
            wavelength = 14.dp
        )
        ExpressiveShapeBadge(
            polygon = innerPolygon,
            containerColor = innerContainerColor,
            size = innerSize,
            content = content
        )
    }
}

/**
 * Sculptural baseline-aligned EGP hero money readout (`EGP` at 0.50x + bold tabular figure).
 */
@Composable
fun ExpressiveCurrencyText(
    amount: Double,
    numberStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    prefix: String = "EGP",
    prefixAlpha: Float = 0.72f
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = prefix,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = (numberStyle.fontSize.value * 0.44f).coerceIn(12f, 20f).sp
            ),
            color = color.copy(alpha = prefixAlpha),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(bottom = (numberStyle.fontSize.value * 0.14f).dp)
        )
        Text(
            text = com.mizan.budget.ui.theme.formatEgpNumber(amount),
            style = numberStyle.copy(fontFeatureSettings = TabularFeatureSettings),
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Android 16 expressive segmented list row with tactile press scale and zero border noise.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveSegmentedRow(
    index: Int,
    count: Int,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    val shape = segmentedItemShape(index, count)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "segRowScale"
    )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = containerColor,
            modifier = modifier
                .fillMaxWidth()
                .scale(scale)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            modifier = modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressivePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed && enabled) 16.dp else 28.dp,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "btnCorner"
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(corner),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier.heightIn(min = 54.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ExpressiveSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onActionClick: (() -> Unit)? = null,
    trailingHint: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onActionClick != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onActionClick),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.height(36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (actionIcon != null) {
                            Icon(actionIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        } else if (trailingHint != null) {
            Text(
                text = trailingHint,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveEmptyState(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExpressiveShapeBadge(
            polygon = MaterialShapes.Clover4Leaf,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            size = 88.dp
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(36.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            FilledTonalButton(
                onClick = onAction,
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Shared icon mapper for accounts, spaces, and categories. */
fun mizanIconForKey(key: String): ImageVector = when (key.lowercase()) {
    "bank" -> Icons.Rounded.AccountBalance
    "card", "telda" -> Icons.Rounded.CreditCard
    "cash" -> Icons.Rounded.Payments
    "rent", "home" -> Icons.Rounded.Home
    "savings", "vault" -> Icons.Rounded.Savings
    "travel", "flight" -> Icons.Rounded.Flight
    "tech", "laptop" -> Icons.Rounded.Devices
    "emergency", "shield" -> Icons.Rounded.Shield
    "gift" -> Icons.Rounded.CardGiftcard
    "groceries" -> Icons.Rounded.ShoppingBasket
    "dates", "heart" -> Icons.Rounded.Favorite
    "coffee", "food" -> Icons.Rounded.LocalCafe
    "transport" -> Icons.Rounded.DirectionsCar
    "bills" -> Icons.AutoMirrored.Rounded.ReceiptLong
    "pets" -> Icons.Rounded.Pets
    "household", "cleaning" -> Icons.Rounded.CleaningServices
    "cigarettes", "smoking" -> Icons.Rounded.SmokingRooms
    "personal" -> Icons.Rounded.Person
    "shopping" -> Icons.Rounded.ShoppingBag
    "entertainment" -> Icons.Rounded.Movie
    "medical" -> Icons.Rounded.MedicalServices
    else -> Icons.Rounded.Category
}
