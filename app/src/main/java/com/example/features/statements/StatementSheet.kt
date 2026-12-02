package com.example.features.statements

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ScheduleSend
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.core.util.YearMonthKey

private enum class StatementPeriodChoice(val label: String) {
    CURRENT_MID_MONTH("This Month (MTD)"),
    LAST_MONTH("Last Month"),
    LAST_3_MONTHS("Last 3 Months"),
    CUSTOM_RANGE("Custom Range"),
    SELECTED_MONTH("Selected Month")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StatementCenterSheet(
    selectedMonth: YearMonthKey,
    settingsSnapshot: StatementSettingsSnapshot,
    isResendConfigured: Boolean,
    buildReportForMonth: (YearMonthKey) -> MonthlyStatementReport,
    buildReportForRange: (
        startMillis: Long,
        endMillis: Long,
        periodLabel: String,
        fileSlug: String,
        isMultiMonth: Boolean
    ) -> MonthlyStatementReport,
    onSendViaResend: (
        report: MonthlyStatementReport,
        recipientEmail: String,
        attachPdf: Boolean,
        includeBudgets: Boolean,
        includeTransactions: Boolean,
        onComplete: (ResendDeliveryResult) -> Unit
    ) -> Unit,
    onDispatchEmailApp: (
        report: MonthlyStatementReport,
        recipientEmail: String,
        attachPdf: Boolean,
        includeBudgets: Boolean,
        includeTransactions: Boolean
    ) -> Unit,
    onSaveSchedule: (
        recipientEmail: String,
        autoMonthlyEnabled: Boolean,
        deliveryDayOfMonth: Int,
        includeTransactions: Boolean,
        includeBudgets: Boolean,
        onDone: (Result<Unit>) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentMonth = remember { YearMonthKey.current() }
    val previousMonth = remember { currentMonth.plusMonths(-1) }
    val todayMillis = remember { DateUtils.endOfDayMillis(System.currentTimeMillis()) }

    val initialChoice = remember(selectedMonth) {
        when (selectedMonth) {
            currentMonth -> StatementPeriodChoice.CURRENT_MID_MONTH
            previousMonth -> StatementPeriodChoice.LAST_MONTH
            else -> StatementPeriodChoice.SELECTED_MONTH
        }
    }
    var periodChoice by remember { mutableStateOf(initialChoice) }

    // Custom date range defaults to start of current month -> today
    var customStartMillis by remember {
        mutableLongStateOf(DateUtils.monthStartMillis(currentMonth))
    }
    var customEndMillis by remember {
        mutableLongStateOf(todayMillis)
    }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val report = remember(
        periodChoice,
        selectedMonth,
        customStartMillis,
        customEndMillis,
        buildReportForMonth,
        buildReportForRange
    ) {
        when (periodChoice) {
            StatementPeriodChoice.CURRENT_MID_MONTH -> buildReportForMonth(currentMonth)
            StatementPeriodChoice.LAST_MONTH -> buildReportForMonth(previousMonth)
            StatementPeriodChoice.SELECTED_MONTH -> buildReportForMonth(selectedMonth)
            StatementPeriodChoice.LAST_3_MONTHS -> {
                val start3m = DateUtils.monthsAgoStartMillis(3)
                val end3m = todayMillis
                buildReportForRange(
                    start3m,
                    end3m,
                    "Last 3 Months",
                    "Last3Months_${DateUtils.formatFileDate(start3m)}_${DateUtils.formatFileDate(end3m)}",
                    true
                )
            }
            StatementPeriodChoice.CUSTOM_RANGE -> {
                val startC = minOf(customStartMillis, customEndMillis)
                val endC = maxOf(customStartMillis, customEndMillis)
                val startYm = YearMonthKey.fromMillis(startC)
                val endYm = YearMonthKey.fromMillis(endC)
                buildReportForRange(
                    startC,
                    endC,
                    "Custom Range",
                    "Custom_${DateUtils.formatFileDate(startC)}_${DateUtils.formatFileDate(endC)}",
                    startYm != endYm
                )
            }
        }
    }

    val initialSettings = settingsSnapshot.settings
    var recipientEmail by remember(initialSettings) { mutableStateOf(initialSettings.recipientEmail) }
    var autoMonthlyEnabled by remember(initialSettings) { mutableStateOf(initialSettings.autoMonthlyEnabled) }
    var deliveryDay by remember(initialSettings) { mutableIntStateOf(initialSettings.deliveryDayOfMonth) }
    var includeTransactions by remember(initialSettings) { mutableStateOf(initialSettings.includeTransactions) }
    var includeBudgets by remember(initialSettings) { mutableStateOf(initialSettings.includeBudgets) }
    var attachPdf by remember { mutableStateOf(true) }

    var isSendingResend by remember { mutableStateOf(false) }
    var sendFeedback by remember { mutableStateOf<String?>(null) }
    var sendFeedbackIsError by remember { mutableStateOf(false) }

    var isSavingSchedule by remember { mutableStateOf(false) }
    var scheduleFeedback by remember { mutableStateOf<String?>(null) }
    var scheduleIsError by remember { mutableStateOf(false) }

    val dayOptions = listOf(1, 5, 10, 15, 28)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.statement_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Send a rich HTML statement with optional A4 PDF directly to your inbox via Resend, for any period or custom date range.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Recipient Email (used for both instant request & monthly schedule)
            OutlinedTextField(
                value = recipientEmail,
                onValueChange = {
                    if (it.length <= 120) {
                        recipientEmail = it
                        sendFeedback = null
                        scheduleFeedback = null
                    }
                },
                label = { Text("Recipient Email") },
                placeholder = { Text("you@gmail.com") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("statement_recipient_email_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            // SECTION 1: Statement Period Selector
            Text(
                text = "Statement Period",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            val choices = buildList {
                add(StatementPeriodChoice.CURRENT_MID_MONTH)
                add(StatementPeriodChoice.LAST_MONTH)
                add(StatementPeriodChoice.LAST_3_MONTHS)
                add(StatementPeriodChoice.CUSTOM_RANGE)
                if (selectedMonth != currentMonth && selectedMonth != previousMonth) {
                    add(StatementPeriodChoice.SELECTED_MONTH)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                choices.forEach { choice ->
                    val label = if (choice == StatementPeriodChoice.SELECTED_MONTH) {
                        selectedMonth.formatFull()
                    } else {
                        choice.label
                    }
                    FilterChip(
                        selected = periodChoice == choice,
                        onClick = {
                            periodChoice = choice
                            sendFeedback = null
                            if (choice == StatementPeriodChoice.CUSTOM_RANGE) {
                                showDateRangeDialog = true
                            }
                        },
                        label = { Text(label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (choice == StatementPeriodChoice.CUSTOM_RANGE) {
                                    Icons.Rounded.DateRange
                                } else {
                                    Icons.Rounded.CalendarMonth
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("statement_period_${choice.name.lowercase()}")
                    )
                }
            }

            // Custom Date Range Picker Summary Row
            AnimatedVisibility(visible = periodChoice == StatementPeriodChoice.CUSTOM_RANGE) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showDateRangeDialog = true }
                        .testTag("statement_custom_range_picker_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DateRange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Selected Date Range",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = DateUtils.formatDateRange(customStartMillis, customEndMillis),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Text(
                            text = "Change",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Live Statement Preview Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.periodTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = report.dateRangeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = CurrencyFormatter.formatPaise(report.totalPaise),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${report.expenses.size} entries",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (report.categorySlices.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val top3 = report.categorySlices.take(3).joinToString(" · ") {
                            "${it.category.name} (${(it.percentage * 100).toInt()}%)"
                        }
                        Text(
                            text = "Top categories: $top3",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Attach PDF toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Attach print-ready A4 PDF copy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = attachPdf,
                    onCheckedChange = { attachPdf = it },
                    modifier = Modifier.testTag("statement_attach_pdf_switch")
                )
            }

            if (sendFeedback != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (sendFeedbackIsError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (sendFeedbackIsError) {
                                Icons.Rounded.ErrorOutline
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = null,
                            tint = if (sendFeedbackIsError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = sendFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (sendFeedbackIsError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary Action: Direct Resend HTML Email Delivery
            Button(
                onClick = {
                    isSendingResend = true
                    sendFeedback = null
                    onSendViaResend(
                        report,
                        recipientEmail.trim(),
                        attachPdf,
                        includeBudgets,
                        includeTransactions
                    ) { result ->
                        isSendingResend = false
                        when (result) {
                            is ResendDeliveryResult.Sent -> {
                                sendFeedbackIsError = false
                                sendFeedback = if (result.withPdf) {
                                    "Statement & PDF emailed to ${result.recipient} via Resend."
                                } else {
                                    "HTML statement emailed to ${result.recipient} via Resend."
                                }
                            }
                            is ResendDeliveryResult.NotConfigured -> {
                                sendFeedbackIsError = true
                                sendFeedback = result.message
                            }
                            is ResendDeliveryResult.Failed -> {
                                sendFeedbackIsError = true
                                sendFeedback = result.message
                            }
                        }
                    }
                },
                enabled = !isSendingResend,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_resend_statement_button")
            ) {
                if (isSendingResend) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.action_sending_email))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_send_resend_email))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Secondary Action: Share via Device Email App
            OutlinedButton(
                onClick = {
                    onDispatchEmailApp(
                        report,
                        recipientEmail.trim(),
                        attachPdf,
                        includeBudgets,
                        includeTransactions
                    )
                },
                enabled = !isSendingResend,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("share_email_app_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_share_email_app))
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            // SECTION 2: Automatic Monthly Statement Schedule
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScheduleSend,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Monthly Auto-Statement",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Prepare previous month's full statement automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = autoMonthlyEnabled,
                    onCheckedChange = {
                        autoMonthlyEnabled = it
                        scheduleFeedback = null
                    },
                    modifier = Modifier.testTag("auto_monthly_statement_switch")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (autoMonthlyEnabled) {
                Text(
                    text = "Send/prepare statement on day of month",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayOptions.forEach { day ->
                        FilterChip(
                            selected = deliveryDay == day,
                            onClick = { deliveryDay = day },
                            label = { Text(ordinalDay(day)) },
                            modifier = Modifier.testTag("statement_day_$day")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Content Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Include itemized transactions",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = includeTransactions,
                    onCheckedChange = { includeTransactions = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Include budget health breakdown",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Switch(
                    checked = includeBudgets,
                    onCheckedChange = { includeBudgets = it }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Resend Configuration Status Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isResendConfigured) {
                            "Resend direct email is active. Tap Send Statement to deliver a styled HTML statement directly to your inbox (and optionally attach the A4 PDF)."
                        } else {
                            "Add RESEND_API_KEY in the AI Studio Secrets panel to enable 1-tap direct HTML email delivery via Resend. You can also share statements via your email app anytime."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (scheduleFeedback != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = scheduleFeedback.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (scheduleIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = {
                    isSavingSchedule = true
                    scheduleFeedback = null
                    onSaveSchedule(
                        recipientEmail,
                        autoMonthlyEnabled,
                        deliveryDay,
                        includeTransactions,
                        includeBudgets
                    ) { res ->
                        isSavingSchedule = false
                        res.onSuccess {
                            scheduleIsError = false
                            scheduleFeedback = if (autoMonthlyEnabled) {
                                "Monthly schedule saved (${ordinalDay(deliveryDay)} of every month)."
                            } else {
                                "Statement preferences saved."
                            }
                        }.onFailure { err ->
                            scheduleIsError = true
                            scheduleFeedback = err.localizedMessage ?: "Could not save schedule."
                        }
                    }
                },
                enabled = !isSavingSchedule,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_statement_schedule_button")
            ) {
                if (isSavingSchedule) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save Monthly Schedule")
                }
            }
        }
    }

    if (showDateRangeDialog) {
        val dateRangePickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val startUtc = dateRangePickerState.selectedStartDateMillis
                        val endUtc = dateRangePickerState.selectedEndDateMillis ?: startUtc
                        if (startUtc != null && endUtc != null) {
                            customStartMillis = DateUtils.startOfDayMillis(
                                DateUtils.utcPickerMillisToLocalNoon(startUtc)
                            )
                            customEndMillis = DateUtils.endOfDayMillis(
                                DateUtils.utcPickerMillisToLocalNoon(endUtc)
                            )
                        }
                        showDateRangeDialog = false
                    },
                    enabled = dateRangePickerState.selectedStartDateMillis != null,
                    modifier = Modifier.testTag("confirm_custom_date_range_button")
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DateRangePicker(
                state = dateRangePickerState,
                title = {
                    Text(
                        text = stringResource(R.string.action_pick_date_range),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp)
                    )
                },
                showModeToggle = true,
                modifier = Modifier.height(460.dp)
            )
        }
    }
}

private fun ordinalDay(day: Int): String = when (day) {
    1 -> "1st"
    2 -> "2nd"
    3 -> "3rd"
    else -> "${day}th"
}
