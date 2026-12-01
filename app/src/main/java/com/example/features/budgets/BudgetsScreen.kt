package com.example.features.budgets

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.DashboardState
import com.example.R
import com.example.core.ui.MonthSelectorBar
import com.example.core.util.CurrencyFormatter
import com.example.features.categories.CategoryIconRegistry
import com.example.ui.theme.LocalExtendedColors

@Composable
fun BudgetsScreen(
    dashboard: DashboardState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSaveBudget: (categoryId: String, limitPaise: Long, existsAlready: Boolean, onDone: (Result<Unit>) -> Unit) -> Unit,
    onRemoveBudget: (categoryId: String, onDone: (Result<Unit>) -> Unit) -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingStatus by remember { mutableStateOf<CategoryBudgetStatus?>(null) }

    val activeBudgets = remember(dashboard.budgetStatuses) {
        dashboard.budgetStatuses.filter { it.budget != null }
    }
    val unbudgeted = remember(dashboard.budgetStatuses) {
        dashboard.budgetStatuses.filter { it.budget == null }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = 104.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "budgets_month_selector") {
            MonthSelectorBar(
                selectedMonth = dashboard.selectedMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrent = onJumpToCurrentMonth,
                hasPendingWrites = dashboard.hasPendingWrites,
                fromCache = dashboard.fromCache
            )
        }

        item(key = "budget_overview") {
            BudgetOverviewCard(
                totalBudgetedPaise = dashboard.totalBudgetedPaise,
                totalSpentOnBudgetedPaise = dashboard.totalSpentOnBudgetedPaise,
                activeCount = activeBudgets.size,
                monthLabel = dashboard.selectedMonth.formatFull()
            )
        }

        if (activeBudgets.isNotEmpty()) {
            item(key = "active_budgets_title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Monthly Limits (${activeBudgets.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Orange ≥ 80% · Red ≥ 100%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(items = activeBudgets, key = { "active_${it.category.id}" }) { status ->
                ActiveBudgetCard(
                    status = status,
                    onClick = { editingStatus = status }
                )
            }
        }

        if (unbudgeted.isNotEmpty()) {
            item(key = "unbudgeted_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeBudgets.isEmpty()) "Set Category Budgets" else "Other Categories",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onManageCategories) {
                        Text("Custom")
                    }
                }
            }

            items(items = unbudgeted, key = { "unset_${it.category.id}" }) { status ->
                UnbudgetedCategoryRow(
                    status = status,
                    onSetLimit = { editingStatus = status }
                )
            }
        }
    }

    editingStatus?.let { target ->
        BudgetLimitDialog(
            status = target,
            onSave = { limitPaise, onDone ->
                onSaveBudget(target.category.id, limitPaise, target.budget != null) { result ->
                    onDone(result)
                    if (result.isSuccess) editingStatus = null
                }
            },
            onRemove = { onDone ->
                onRemoveBudget(target.category.id) { result ->
                    onDone(result)
                    if (result.isSuccess) editingStatus = null
                }
            },
            onDismiss = { editingStatus = null }
        )
    }
}

@Composable
private fun BudgetOverviewCard(
    totalBudgetedPaise: Long,
    totalSpentOnBudgetedPaise: Long,
    activeCount: Int,
    monthLabel: String
) {
    val extColors = LocalExtendedColors.current
    val ratio = if (totalBudgetedPaise > 0L) {
        (totalSpentOnBudgetedPaise.toFloat() / totalBudgetedPaise.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "overview_budget_progress"
    )
    val barColor = when {
        totalBudgetedPaise <= 0L -> MaterialTheme.colorScheme.primary
        totalSpentOnBudgetedPaise >= totalBudgetedPaise -> extColors.budgetDanger
        totalSpentOnBudgetedPaise * 100L >= totalBudgetedPaise * 80L -> extColors.budgetWarning
        else -> extColors.budgetSafe
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("budget_overview_card")
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.TrackChanges,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Monthly Budget Health",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = monthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (totalBudgetedPaise <= 0L) {
                Text(
                    text = "Set monthly limits on any category below to watch your spending progress in real time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = CurrencyFormatter.formatPaise(totalSpentOnBudgetedPaise, omitZeroPaise = true),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "spent of ${CurrencyFormatter.formatPaise(totalBudgetedPaise, omitZeroPaise = true)} ($activeCount categories)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val pct = ((totalSpentOnBudgetedPaise * 100L) / totalBudgetedPaise).toInt()
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = barColor
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                BudgetProgressBar(
                    progress = animatedProgress,
                    barColor = barColor,
                    heightDp = 12
                )
            }
        }
    }
}

@Composable
private fun ActiveBudgetCard(
    status: CategoryBudgetStatus,
    onClick: () -> Unit
) {
    val extColors = LocalExtendedColors.current
    val catColor = status.category.composeColor()
    val progressColor = when (status.alertLevel) {
        BudgetAlertLevel.SAFE -> extColors.budgetSafe
        BudgetAlertLevel.WARNING -> extColors.budgetWarning
        BudgetAlertLevel.EXCEEDED -> extColors.budgetDanger
    }

    val animatedProgress by animateFloatAsState(
        targetValue = status.clampedProgress,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "cat_budget_${status.category.id}"
    )

    val diffPaise = status.limitPaise - status.spentPaise
    val statusBadgeText = when (status.alertLevel) {
        BudgetAlertLevel.SAFE -> "${status.percentUsed}% · On track"
        BudgetAlertLevel.WARNING -> "${status.percentUsed}% · Near limit"
        BudgetAlertLevel.EXCEEDED -> "${status.percentUsed}% · Over limit"
    }
    val statusIcon = when (status.alertLevel) {
        BudgetAlertLevel.SAFE -> Icons.Rounded.CheckCircle
        BudgetAlertLevel.WARNING -> Icons.Rounded.Warning
        BudgetAlertLevel.EXCEEDED -> Icons.Rounded.Error
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("budget_card_${status.category.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(catColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconRegistry.iconForKey(status.category.iconKey),
                        contentDescription = status.category.name,
                        tint = catColor,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = status.category.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (diffPaise >= 0L) {
                            "${CurrencyFormatter.formatPaise(diffPaise, omitZeroPaise = true)} left"
                        } else {
                            "Exceeded by ${CurrencyFormatter.formatPaise(-diffPaise, omitZeroPaise = true)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (diffPaise < 0L) progressColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (diffPaise < 0L) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Surface(
                    color = progressColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = progressColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = progressColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            BudgetProgressBar(
                progress = animatedProgress,
                barColor = progressColor,
                heightDp = 10
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spent ${CurrencyFormatter.formatPaise(status.spentPaise, omitZeroPaise = true)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Limit ${CurrencyFormatter.formatPaise(status.limitPaise, omitZeroPaise = true)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit limit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BudgetProgressBar(
    progress: Float,
    barColor: Color,
    heightDp: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(heightDp.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                    .height(heightDp.dp)
                    .clip(RoundedCornerShape(heightDp.dp))
                    .background(barColor)
            )
        }
    }
}

@Composable
private fun UnbudgetedCategoryRow(
    status: CategoryBudgetStatus,
    onSetLimit: () -> Unit
) {
    val catColor = status.category.composeColor()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSetLimit)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(catColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconRegistry.iconForKey(status.category.iconKey),
                    contentDescription = status.category.name,
                    tint = catColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = status.category.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (status.spentPaise > 0L) {
                        "Spent ${CurrencyFormatter.formatPaise(status.spentPaise, omitZeroPaise = true)} this month"
                    } else {
                        "No limit set"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onSetLimit,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("set_budget_${status.category.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_set_budget))
            }
        }
    }
}

@Composable
private fun BudgetLimitDialog(
    status: CategoryBudgetStatus,
    onSave: (limitPaise: Long, onDone: (Result<Unit>) -> Unit) -> Unit,
    onRemove: (onDone: (Result<Unit>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(status) {
        mutableStateOf(
            status.budget?.let { CurrencyFormatter.paiseToEditableInput(it.limitPaise) } ?: ""
        )
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = "${status.category.name} Monthly Limit",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                Text(
                    text = "Progress bar turns orange at 80% and red at 100% of this monthly limit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        val parts = filtered.split(".")
                        if (parts.size <= 2 && (parts.size == 1 || parts[1].length <= 2) && parts[0].length <= 9) {
                            input = filtered
                            errorText = null
                        }
                    },
                    label = { Text("Monthly Limit (₹)") },
                    prefix = { Text("₹ ") },
                    placeholder = { Text("5000") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_limit_input")
                )

                if (status.budget != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = {
                            isSaving = true
                            onRemove { res ->
                                isSaving = false
                                res.onFailure { err ->
                                    errorText = err.localizedMessage ?: "Failed to remove budget."
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier.testTag("remove_budget_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_remove_budget),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paise = CurrencyFormatter.parseRupeesToPaise(input)
                    if (paise == null || paise <= 0L) {
                        errorText = "Enter a limit greater than ₹0."
                        return@Button
                    }
                    isSaving = true
                    onSave(paise) { res ->
                        isSaving = false
                        res.onFailure { err ->
                            errorText = err.localizedMessage ?: "Failed to save budget."
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("confirm_budget_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
