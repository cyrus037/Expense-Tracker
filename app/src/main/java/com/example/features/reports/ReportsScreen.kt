package com.example.features.reports

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ForwardToInbox
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.CategorySlice
import com.example.DashboardState
import com.example.MonthlyBarPoint
import com.example.R
import com.example.core.ui.MonthSelectorBar
import com.example.core.util.CurrencyFormatter
import com.example.core.util.YearMonthKey
import com.example.features.categories.CategoryIconRegistry
import com.example.features.expenses.PaymentMethod

@Composable
fun ReportsScreen(
    dashboard: DashboardState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSelectMonth: (YearMonthKey) -> Unit,
    onOpenStatementCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    var highlightedCategoryId by remember(dashboard.selectedMonth) { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "reports_month_selector") {
            MonthSelectorBar(
                selectedMonth = dashboard.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrent = onJumpToCurrentMonth,
                hasPendingWrites = dashboard.hasPendingWrites,
                fromCache = dashboard.fromCache
            )
        }

        // Email Statement & Mid-Month Request Card
        item(key = "statement_action_card") {
            val settings = dashboard.statementSettings.settings
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenStatementCenter)
                    .testTag("reports_statement_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ForwardToInbox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Email Statement",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (settings.autoMonthlyEnabled) {
                                "Monthly auto-ready (day ${settings.deliveryDayOfMonth}) · Request mid-month anytime"
                            } else {
                                "Send mid-month or monthly PDF summary to email"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onOpenStatementCenter,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("reports_request_statement_button")
                    ) {
                        Text("Send")
                    }
                }
            }
        }

        // 1. Category Pie / Donut Chart Card
        item(key = "pie_chart_card") {
            CategoryPieChartCard(
                slices = dashboard.categorySlices,
                totalPaise = dashboard.monthTotalPaise,
                selectedMonthLabel = dashboard.selectedMonth.formatFull(),
                highlightedCategoryId = highlightedCategoryId,
                onToggleCategory = { catId ->
                    highlightedCategoryId = if (highlightedCategoryId == catId) null else catId
                }
            )
        }

        // 2. Last 6 Months Bar Chart Card (computed on device)
        item(key = "six_month_bar_card") {
            SixMonthBarChartCard(
                bars = dashboard.sixMonthBars,
                onSelectMonth = onSelectMonth
            )
        }

        // 3. Payment Method Breakdown Card
        if (dashboard.monthTotalPaise > 0L) {
            item(key = "payment_method_card") {
                PaymentMethodBreakdownCard(
                    totals = dashboard.paymentMethodTotals,
                    monthTotalPaise = dashboard.monthTotalPaise
                )
            }
        }
    }
}

@Composable
private fun CategoryPieChartCard(
    slices: List<CategorySlice>,
    totalPaise: Long,
    selectedMonthLabel: String,
    highlightedCategoryId: String?,
    onToggleCategory: (String) -> Unit
) {
    val animationProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pie_sweep"
    )
    val selectedSlice = slices.firstOrNull { it.category.id == highlightedCategoryId }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_pie_chart_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PieChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Spending by Category",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = selectedMonthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (slices.isEmpty() || totalPaise <= 0L) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.empty_reports_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.empty_reports_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Donut Chart
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(196.dp)) {
                        val baseStroke = 32.dp.toPx()
                        val selectedStroke = 38.dp.toPx()
                        val diameter = size.minDimension - selectedStroke
                        val topLeft = Offset(
                            (size.width - diameter) / 2f,
                            (size.height - diameter) / 2f
                        )
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = baseStroke)
                        )

                        var startAngle = -90f
                        val gapAngle = if (slices.size > 1) 2.2f else 0f
                        slices.forEach { slice ->
                            val fullSweep = slice.percentage * 360f * animationProgress
                            val drawSweep = (fullSweep - gapAngle).coerceAtLeast(1.5f)
                            val isSelected = highlightedCategoryId == null || slice.category.id == highlightedCategoryId
                            val strokeWidth = if (slice.category.id == highlightedCategoryId) selectedStroke else baseStroke
                            val sliceColor = slice.category.composeColor().copy(alpha = if (isSelected) 1f else 0.30f)

                            drawArc(
                                color = sliceColor,
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += fullSweep
                        }
                    }

                    // Center Readout
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 42.dp)
                    ) {
                        Text(
                            text = selectedSlice?.category?.name ?: "Total Spent",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = CurrencyFormatter.formatPaise(
                                selectedSlice?.totalPaise ?: totalPaise,
                                omitZeroPaise = true
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        if (selectedSlice != null) {
                            Text(
                                text = "${(selectedSlice.percentage * 100).toInt()}% of month",
                                style = MaterialTheme.typography.labelSmall,
                                color = selectedSlice.category.composeColor(),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive Category Breakdown Rows
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    slices.forEach { slice ->
                        val catColor = slice.category.composeColor()
                        val isHighlighted = slice.category.id == highlightedCategoryId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isHighlighted) {
                                catColor.copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onToggleCategory(slice.category.id) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(catColor.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconRegistry.iconForKey(slice.category.iconKey),
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = slice.category.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${slice.count} ${if (slice.count == 1) "entry" else "entries"} · ${(slice.percentage * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyFormatter.formatPaise(slice.totalPaise, omitZeroPaise = true),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SixMonthBarChartCard(
    bars: List<MonthlyBarPoint>,
    onSelectMonth: (YearMonthKey) -> Unit
) {
    val maxPaise = (bars.maxOfOrNull { it.totalPaise } ?: 0L).coerceAtLeast(100_00L)
    val selectedBar = bars.firstOrNull { it.selected } ?: bars.lastOrNull()
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val barProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "bar_height"
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("six_month_bar_chart_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Last 6 Months Trend",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tap any month to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (selectedBar != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = CurrencyFormatter.formatCompact(selectedBar.totalPaise),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Y-axis max/mid labels + Canvas Bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
            ) {
                // Compact INR Y-Axis
                Column(
                    modifier = Modifier
                        .width(52.dp)
                        .height(175.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = CurrencyFormatter.formatCompact(maxPaise),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyFormatter.formatCompact(maxPaise / 2L),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "₹0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(175.dp)
                ) {
                    val chartHeight = size.height - 8.dp.toPx()
                    val topPad = 4.dp.toPx()

                    // Horizontal Gridlines (top, middle, bottom)
                    listOf(0f, 0.5f, 1f).forEach { fraction ->
                        val y = topPad + chartHeight * fraction
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (bars.isNotEmpty()) {
                        val slotWidth = size.width / bars.size
                        val barWidth = (slotWidth * 0.52f).coerceAtMost(32.dp.toPx())
                        val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())

                        bars.forEachIndexed { index, point ->
                            val ratio = if (maxPaise > 0L) {
                                (point.totalPaise.toFloat() / maxPaise.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val rawHeight = (chartHeight * ratio * barProgress)
                            val barHeight = if (point.totalPaise > 0L) rawHeight.coerceAtLeast(6.dp.toPx()) else 3.dp.toPx()
                            val x = slotWidth * index + (slotWidth - barWidth) / 2f
                            val y = topPad + chartHeight - barHeight

                            drawRoundRect(
                                color = if (point.selected) primaryColor else inactiveColor,
                                topLeft = Offset(x, y),
                                size = Size(barWidth, barHeight),
                                cornerRadius = corner
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Interactive Month Labels aligned under bars
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 52.dp)
            ) {
                bars.forEach { point ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (point.selected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable { onSelectMonth(point.month) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = point.month.formatShortMonth(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (point.selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (point.selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Selected Month Exact Value Summary
            if (selectedBar != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val sixMonthTotal = bars.sumOf { it.totalPaise }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${selectedBar.month.formatFull()}: ${CurrencyFormatter.formatPaise(selectedBar.totalPaise, omitZeroPaise = true)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "6M Total: ${CurrencyFormatter.formatCompact(sixMonthTotal)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentMethodBreakdownCard(
    totals: Map<PaymentMethod, Long>,
    monthTotalPaise: Long
) {
    val colors = mapOf(
        PaymentMethod.UPI to MaterialTheme.colorScheme.primary,
        PaymentMethod.CASH to MaterialTheme.colorScheme.secondary,
        PaymentMethod.CARD to MaterialTheme.colorScheme.tertiary
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Payment Methods",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Stacked horizontal bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val amount = totals[method] ?: 0L
                    val weight = if (monthTotalPaise > 0L) amount.toFloat() / monthTotalPaise.toFloat() else 0f
                    if (weight > 0.005f) {
                        Box(
                            modifier = Modifier
                                .weight(weight)
                                .height(12.dp)
                                .background(colors[method] ?: MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PaymentMethod.entries.forEach { method ->
                    val amount = totals[method] ?: 0L
                    val pct = if (monthTotalPaise > 0L) ((amount * 100L) / monthTotalPaise).toInt() else 0
                    Column(horizontalAlignment = Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(colors[method] ?: MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${method.label} ($pct%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = CurrencyFormatter.formatPaise(amount, omitZeroPaise = true),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
