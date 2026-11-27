package com.mizan.budget.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.budget.ui.CategorySpending
import com.mizan.budget.ui.DailyPoint
import com.mizan.budget.ui.theme.TabularFeatureSettings
import com.mizan.budget.ui.theme.activeCurrencyCode
import com.mizan.budget.ui.theme.formatCurrency
import com.mizan.budget.ui.theme.formatEgpNumber
import com.mizan.budget.ui.theme.mizanColors
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/**
 * Interactive Material 3 Expressive Category Breakdown Donut Chart.
 * Supports polar slice hit-testing, 26dp -> 32dp selected stroke expansion,
 * unselected 38% fade, center cutout readout, and FlowRow pill legend chips.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ExpressiveCategoryDonutCard(
    items: List<CategorySpending>,
    totalSpent: Double,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val palette = MaterialTheme.mizanColors.donutPalette
    val activeItems = remember(items) {
        items.filter { it.spent.isFinite() && it.spent > 0.01 }
            .sortedByDescending { it.spent }
    }
    val safeTotal = remember(activeItems, totalSpent) {
        val sum = activeItems.sumOf { it.spent }
        if (sum > 0.0) sum else max(0.0, totalSpent)
    }

    var selectedCategoryId by remember(items) { mutableStateOf<Long?>(null) }
    val selectedItem = activeItems.firstOrNull { it.category.id == selectedCategoryId }

    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(activeItems) { animateTrigger = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "donutSweep"
    )

    val slices = remember(activeItems, safeTotal, palette) {
        if (activeItems.isEmpty() || safeTotal <= 0.0) {
            emptyList()
        } else {
            val gapDeg = if (activeItems.size > 1) 5f else 0f
            val usableDeg = (360f - gapDeg * activeItems.size).coerceAtLeast(180f)
            var cursor = -90f
            activeItems.mapIndexed { idx, item ->
                val rawSweep = ((item.spent / safeTotal).toFloat() * usableDeg).coerceAtLeast(3f)
                val start = cursor
                cursor += rawSweep + gapDeg
                Triple(item, start to rawSweep, palette[idx % palette.size])
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spending Breakdown",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (selectedItem != null) {
                    Text(
                        text = "Tap to reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { selectedCategoryId = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (activeItems.isEmpty()) {
                Text(
                    text = "No expenses logged in this cycle yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                val baseStrokePx = with(LocalDensity.current) { 26.dp.toPx() }
                val expandedStrokePx = with(LocalDensity.current) { 32.dp.toPx() }

                Box(
                    modifier = Modifier.size(204.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(slices) {
                                detectTapGestures { offset ->
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val dx = offset.x - cx
                                    val dy = offset.y - cy
                                    val dist = hypot(dx, dy)
                                    val outerR = minOf(cx, cy)
                                    val innerR = outerR - expandedStrokePx * 1.4f
                                    if (dist in innerR..outerR) {
                                        var deg = (atan2(dy, dx) * 180.0 / PI).toFloat()
                                        if (deg < -90f) deg += 360f
                                        val hit = slices.firstOrNull { (_, range, _) ->
                                            val s = range.first
                                            val e = range.first + range.second
                                            deg in s..e || (deg - 360f) in s..e
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        selectedCategoryId = if (hit != null && hit.first.category.id != selectedCategoryId) {
                                            hit.first.category.id
                                        } else {
                                            null
                                        }
                                    } else {
                                        selectedCategoryId = null
                                    }
                                }
                            }
                    ) {
                        val pad = expandedStrokePx / 2f + 4f
                        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                        val topLeft = Offset(pad, pad)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = baseStrokePx, cap = StrokeCap.Round)
                        )

                        slices.forEach { (item, angleRange, sliceColor) ->
                            val isSelected = item.category.id == selectedCategoryId
                            val dimOthers = selectedCategoryId != null && !isSelected
                            val drawColor = if (dimOthers) sliceColor.copy(alpha = 0.34f) else sliceColor
                            val strokeWidth = if (isSelected) expandedStrokePx else baseStrokePx
                            val sweep = (angleRange.second * sweepProgress).coerceAtLeast(0.5f)

                            drawArc(
                                color = drawColor,
                                startAngle = angleRange.first,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Center cutout readout
                    val donutCenterEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    AnimatedContent(
                        targetState = selectedItem,
                        transitionSpec = {
                            fadeIn(donutCenterEffects) togetherWith fadeOut(donutCenterEffects)
                        },
                        label = "donutCenter"
                    ) { sel ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(126.dp)
                        ) {
                            Text(
                                text = sel?.category?.name ?: "Total Spent",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = formatEgpNumber(sel?.spent ?: safeTotal),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                            val curCode = activeCurrencyCode()
                            val sub = if (sel != null && safeTotal > 0.0) {
                                "${((sel.spent / safeTotal) * 100).toInt()}% · $curCode"
                            } else {
                                "$curCode · ${activeItems.size} ${if (activeItems.size == 1) "category" else "categories"}"
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Interactive FlowRow Pill Legend Chips
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slices.forEach { (item, _, sliceColor) ->
                        val isSelected = item.category.id == selectedCategoryId
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategoryId = if (isSelected) null else item.category.id
                            },
                            shape = CircleShape,
                            color = if (isSelected) sliceColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(sliceColor)
                                )
                                Text(
                                    text = item.category.name,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatEgpNumber(item.spent),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = TabularFeatureSettings
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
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
 * Interactive Tap & Horizontal-Drag Scrubbing Daily Spending Bar Chart.
 * Highlights active day with vertical translucent column, top dot, live header callout pill,
 * dashed benchmark guideline, and TextHandleMove haptic on each scrubbed day transition.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveDailySpendingCard(
    dailyPoints: List<DailyPoint>,
    dailyBenchmark: Double,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("MMM dd", Locale.US) }

    val safePoints = remember(dailyPoints) {
        dailyPoints.map { pt ->
            pt.copy(amount = if (pt.amount.isFinite() && pt.amount >= 0.0) pt.amount else 0.0)
        }
    }
    val avgDaily = remember(safePoints) {
        if (safePoints.isEmpty()) 0.0 else {
            val today = java.time.LocalDate.now()
            val elapsedCount = safePoints.count { !it.date.isAfter(today) }.coerceIn(1, safePoints.size)
            safePoints.sumOf { it.amount } / elapsedCount
        }
    }
    val maxVal = remember(safePoints, dailyBenchmark) {
        val peak = safePoints.maxOfOrNull { it.amount } ?: 0.0
        max(max(peak, dailyBenchmark.takeIf { it.isFinite() } ?: 0.0), 100.0)
    }

    var scrubbedIndex by remember(dailyPoints) { mutableStateOf<Int?>(null) }

    val scheme = MaterialTheme.colorScheme
    val barInactive = scheme.secondary.copy(alpha = 0.34f)
    val barActive = scheme.primary
    val highlightCol = scheme.primary.copy(alpha = 0.13f)
    val dashedLineColor = scheme.outlineVariant

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = scheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daily Spending",
                    style = MaterialTheme.typography.headlineSmall,
                    color = scheme.onSurface
                )

                Surface(
                    shape = CircleShape,
                    color = scheme.surfaceContainerLowest
                ) {
                    val scrubEffects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
                    AnimatedContent(
                        targetState = scrubbedIndex?.let { safePoints.getOrNull(it) },
                        transitionSpec = {
                            fadeIn(scrubEffects) togetherWith fadeOut(scrubEffects)
                        },
                        label = "scrubCallout"
                    ) { pt ->
                        if (pt != null) {
                            Text(
                                text = "${pt.date.format(dateFmt)} · ${formatCurrency(pt.amount)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        } else {
                            Text(
                                text = "Avg ${formatCurrency(avgDaily)}/d",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = TabularFeatureSettings
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            if (safePoints.isEmpty()) {
                Text(
                    text = "No daily data available for this cycle.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant
                )
            } else {
                val cornerPx = with(LocalDensity.current) { 6.dp.toPx() }
                val dotRadiusPx = with(LocalDensity.current) { 4.dp.toPx() }
                val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f) }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(164.dp)
                        .pointerInput(safePoints) {
                            detectTapGestures { pos ->
                                if (safePoints.isEmpty() || size.width <= 0) return@detectTapGestures
                                val idx = ((pos.x / size.width) * safePoints.size)
                                    .toInt()
                                    .coerceIn(0, safePoints.lastIndex)
                                if (scrubbedIndex != idx) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scrubbedIndex = idx
                                } else {
                                    scrubbedIndex = null
                                }
                            }
                        }
                        .pointerInput(safePoints) {
                            detectHorizontalDragGestures(
                                onDragStart = { pos ->
                                    if (safePoints.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                                    val idx = ((pos.x / size.width) * safePoints.size)
                                        .toInt()
                                        .coerceIn(0, safePoints.lastIndex)
                                    if (scrubbedIndex != idx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scrubbedIndex = idx
                                    }
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    if (safePoints.isEmpty() || size.width <= 0) return@detectHorizontalDragGestures
                                    val idx = ((change.position.x / size.width) * safePoints.size)
                                        .toInt()
                                        .coerceIn(0, safePoints.lastIndex)
                                    if (scrubbedIndex != idx) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scrubbedIndex = idx
                                    }
                                }
                            )
                        }
                ) {
                    val topPad = 14f
                    val chartH = (size.height - topPad).coerceAtLeast(1f)
                    val slotW = size.width / safePoints.size
                    val barW = (slotW * 0.62f).coerceIn(4f, 22f)

                    // Dashed reference line (daily average or safe benchmark)
                    val refVal = if (avgDaily > 0.0) avgDaily else dailyBenchmark
                    if (refVal > 0.0 && refVal <= maxVal) {
                        val refY = topPad + chartH * (1f - (refVal / maxVal).toFloat().coerceIn(0f, 1f))
                        drawLine(
                            color = dashedLineColor,
                            start = Offset(0f, refY),
                            end = Offset(size.width, refY),
                            strokeWidth = 2f,
                            pathEffect = dashEffect
                        )
                    }

                    safePoints.forEachIndexed { i, pt ->
                        val slotLeft = i * slotW
                        val isActive = scrubbedIndex == i
                        val frac = (pt.amount / maxVal).toFloat().coerceIn(0f, 1f)
                        val barH = if (pt.amount > 0.0) max(chartH * frac, 6f) else 4f
                        val x = slotLeft + (slotW - barW) / 2f
                        val y = topPad + (chartH - barH)

                        if (isActive) {
                            drawRoundRect(
                                color = highlightCol,
                                topLeft = Offset(slotLeft, 0f),
                                size = Size(slotW, size.height),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        }

                        drawRoundRect(
                            color = when {
                                isActive -> barActive
                                pt.amount > 0.0 -> barInactive
                                else -> dashedLineColor.copy(alpha = 0.45f)
                            },
                            topLeft = Offset(x, y),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(cornerPx, cornerPx)
                        )

                        if (isActive) {
                            drawCircle(
                                color = barActive,
                                radius = dotRadiusPx,
                                center = Offset(x + barW / 2f, (y - dotRadiusPx * 2.2f).coerceAtLeast(dotRadiusPx))
                            )
                        }
                    }
                }

                // Sparse crisp tabular X-axis ticks (5 anchors across the cycle)
                val tickIndices = remember(safePoints.size) {
                    val last = safePoints.lastIndex
                    if (last <= 4) (0..last).toList()
                    else listOf(0, last / 4, last / 2, (last * 3) / 4, last).distinct()
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    tickIndices.forEach { idx ->
                        val pt = safePoints[idx]
                        Text(
                            text = "D${pt.dayOfMonth}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = TabularFeatureSettings
                            ),
                            color = if (scrubbedIndex == idx) scheme.primary else scheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Tap or drag across bars to inspect any day",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
    }
}
