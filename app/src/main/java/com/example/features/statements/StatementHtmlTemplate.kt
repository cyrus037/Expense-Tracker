package com.example.features.statements

import com.example.core.util.CurrencyFormatter
import com.example.core.util.DateUtils
import com.example.features.budgets.BudgetAlertLevel
import com.example.features.categories.DefaultCategories
import com.example.features.expenses.PaymentMethod
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates an inline-styled, responsive HTML email template for PaisaFlow expense statements
 * compatible with Gmail, Apple Mail, Outlook, and mobile email clients via Resend.
 */
object StatementHtmlTemplate {

    private const val MAX_INLINE_TRANSACTIONS = 150

    fun buildHtml(
        report: MonthlyStatementReport,
        accountName: String?,
        recipientEmail: String,
        includeBudgets: Boolean,
        includeTransactions: Boolean,
        pdfAttached: Boolean
    ): String {
        val safeGreeting = accountName?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { "Hi ${escapeHtml(it)}," }
            ?: "Hi there,"
        val safePeriod = escapeHtml(report.periodTitle)
        val safeDateRange = escapeHtml(report.dateRangeLabel)
        val safeRecipient = escapeHtml(recipientEmail.trim())
        val generatedOn = escapeHtml(
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        )
        val totalFormatted = escapeHtml(CurrencyFormatter.formatPaise(report.totalPaise))
        val entryCount = report.expenses.size
        val entryLabel = if (entryCount == 1) "transaction" else "transactions"

        val activeDays = report.expenses.map { DateUtils.dayKey(it.dateMillis) }.distinct().size.coerceAtLeast(1)
        val dailyAvgFormatted = if (report.expenses.isNotEmpty()) {
            escapeHtml(CurrencyFormatter.formatPaise(report.totalPaise / activeDays, omitZeroPaise = true))
        } else {
            "₹0"
        }

        val paymentCellsHtml = PaymentMethod.entries.joinToString("") { method ->
            val amt = report.paymentMethodTotals[method] ?: 0L
            val pct = if (report.totalPaise > 0L) ((amt * 100) / report.totalPaise).toInt() else 0
            """
            <td width="33%" style="padding:10px 8px;background-color:#F4F7F5;border-radius:10px;text-align:center;border:1px solid #E3ECE7;">
              <div style="font-size:11px;font-weight:600;color:#52645B;text-transform:uppercase;letter-spacing:0.6px;">${escapeHtml(method.label)}</div>
              <div style="font-size:15px;font-weight:700;color:#12241C;margin-top:4px;">${escapeHtml(CurrencyFormatter.formatPaise(amt, omitZeroPaise = true))}</div>
              <div style="font-size:11px;color:#6A7D74;margin-top:2px;">$pct% share</div>
            </td>
            """.trimIndent()
        }

        val categoryRowsHtml = if (report.categorySlices.isEmpty()) {
            """
            <tr>
              <td colspan="3" style="padding:16px 0;color:#6A7D74;font-size:13px;text-align:center;">
                No expenses recorded during this period.
              </td>
            </tr>
            """.trimIndent()
        } else {
            report.categorySlices.joinToString("") { slice ->
                val pct = (slice.percentage * 100).toInt().coerceIn(0, 100)
                val barWidth = pct.coerceAtLeast(4)
                val hex = String.format(Locale.US, "#%06X", (slice.category.colorHex and 0xFFFFFFL).toInt())
                val countWord = if (slice.count == 1) "entry" else "entries"
                """
                <tr>
                  <td style="padding:10px 0;border-bottom:1px solid #EEF3F0;vertical-align:middle;">
                    <div style="font-size:14px;font-weight:600;color:#12241C;">
                      <span style="display:inline-block;width:10px;height:10px;border-radius:50%;background-color:$hex;margin-right:8px;"></span>${escapeHtml(slice.category.name)}
                    </div>
                    <div style="margin-top:6px;background-color:#E9F0EC;border-radius:99px;height:6px;width:100%;overflow:hidden;">
                      <div style="background-color:$hex;height:6px;width:${barWidth}%;border-radius:99px;"></div>
                    </div>
                  </td>
                  <td style="padding:10px 12px;border-bottom:1px solid #EEF3F0;text-align:right;white-space:nowrap;font-size:12px;color:#5B6D64;vertical-align:middle;">
                    ${slice.count} $countWord · $pct%
                  </td>
                  <td style="padding:10px 0;border-bottom:1px solid #EEF3F0;text-align:right;white-space:nowrap;font-size:14px;font-weight:700;color:#12241C;vertical-align:middle;">
                    ${escapeHtml(CurrencyFormatter.formatPaise(slice.totalPaise))}
                  </td>
                </tr>
                """.trimIndent()
            }
        }

        val activeBudgets = report.budgetStatuses.filter { it.budget != null }
        val budgetSectionHtml = if (includeBudgets && activeBudgets.isNotEmpty()) {
            val budgetTitle = if (report.isMultiMonth) {
                "Budget Reference (Period Spend vs Monthly Limit)"
            } else {
                "Monthly Budget Health"
            }
            val budgetRows = activeBudgets.joinToString("") { status ->
                val (badgeBg, badgeColor, badgeLabel) = when (status.alertLevel) {
                    BudgetAlertLevel.EXCEEDED -> Triple("#FDECEC", "#B91C1C", "Over Limit")
                    BudgetAlertLevel.WARNING -> Triple("#FEF3C7", "#B45309", "Near Limit")
                    BudgetAlertLevel.SAFE -> Triple("#E6F4EE", "#0B6E4F", "On Track")
                }
                val spentStr = escapeHtml(CurrencyFormatter.formatPaise(status.spentPaise, omitZeroPaise = true))
                val limitStr = escapeHtml(CurrencyFormatter.formatPaise(status.limitPaise, omitZeroPaise = true))
                """
                <tr>
                  <td style="padding:10px 0;border-bottom:1px solid #EEF3F0;font-size:14px;font-weight:600;color:#12241C;">
                    ${escapeHtml(status.category.name)}
                  </td>
                  <td style="padding:10px 8px;border-bottom:1px solid #EEF3F0;text-align:center;">
                    <span style="display:inline-block;padding:3px 10px;border-radius:99px;background-color:$badgeBg;color:$badgeColor;font-size:11px;font-weight:700;">
                      ${status.percentUsed}% · $badgeLabel
                    </span>
                  </td>
                  <td style="padding:10px 0;border-bottom:1px solid #EEF3F0;text-align:right;font-size:13px;color:#394B43;white-space:nowrap;">
                    <strong>$spentStr</strong> / $limitStr
                  </td>
                </tr>
                """.trimIndent()
            }
            """
            <tr>
              <td style="padding:8px 28px 20px 28px;">
                <h2 style="margin:0 0 12px 0;font-size:15px;font-weight:700;color:#0B6E4F;letter-spacing:0.2px;border-bottom:2px solid #E6F4EE;padding-bottom:8px;">
                  $budgetTitle
                </h2>
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="border-collapse:collapse;">
                  $budgetRows
                </table>
              </td>
            </tr>
            """.trimIndent()
        } else {
            ""
        }

        val transactionsSectionHtml = if (includeTransactions && report.expenses.isNotEmpty()) {
            val shown = report.expenses.take(MAX_INLINE_TRANSACTIONS)
            val txRows = shown.joinToString("") { expense ->
                val catName = report.categoryById[expense.categoryId]?.name ?: DefaultCategories.FALLBACK.name
                val dateText = escapeHtml(DateUtils.formatPickerDate(expense.dateMillis))
                val noteText = escapeHtml(expense.note.ifBlank { "—" })
                val modeText = escapeHtml(expense.parsedPaymentMethod().label)
                val amtText = escapeHtml(CurrencyFormatter.formatPaise(expense.amountPaise))
                """
                <tr>
                  <td style="padding:9px 6px 9px 0;border-bottom:1px solid #EEF3F0;font-size:12px;color:#52645B;white-space:nowrap;">$dateText</td>
                  <td style="padding:9px 6px;border-bottom:1px solid #EEF3F0;font-size:12px;font-weight:600;color:#12241C;">${escapeHtml(catName)}</td>
                  <td style="padding:9px 6px;border-bottom:1px solid #EEF3F0;font-size:12px;color:#394B43;">$noteText</td>
                  <td style="padding:9px 6px;border-bottom:1px solid #EEF3F0;font-size:11px;color:#52645B;white-space:nowrap;">$modeText</td>
                  <td style="padding:9px 0 9px 6px;border-bottom:1px solid #EEF3F0;font-size:13px;font-weight:700;color:#12241C;text-align:right;white-space:nowrap;">$amtText</td>
                </tr>
                """.trimIndent()
            }
            val overflowNote = if (report.expenses.size > MAX_INLINE_TRANSACTIONS) {
                val remaining = report.expenses.size - MAX_INLINE_TRANSACTIONS
                """
                <p style="margin:10px 0 0 0;font-size:12px;color:#52645B;">
                  Showing latest $MAX_INLINE_TRANSACTIONS of ${report.expenses.size} transactions (+$remaining more${if (pdfAttached) " in the attached PDF statement" else ""}).
                </p>
                """.trimIndent()
            } else {
                ""
            }
            """
            <tr>
              <td style="padding:8px 28px 24px 28px;">
                <h2 style="margin:0 0 12px 0;font-size:15px;font-weight:700;color:#0B6E4F;letter-spacing:0.2px;border-bottom:2px solid #E6F4EE;padding-bottom:8px;">
                  Itemized Transactions (${report.expenses.size})
                </h2>
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="border-collapse:collapse;">
                  <thead>
                    <tr>
                      <th align="left" style="padding:6px 6px 8px 0;font-size:11px;font-weight:600;color:#6A7D74;text-transform:uppercase;border-bottom:1px solid #D7E4DD;">Date</th>
                      <th align="left" style="padding:6px 6px 8px 6px;font-size:11px;font-weight:600;color:#6A7D74;text-transform:uppercase;border-bottom:1px solid #D7E4DD;">Category</th>
                      <th align="left" style="padding:6px 6px 8px 6px;font-size:11px;font-weight:600;color:#6A7D74;text-transform:uppercase;border-bottom:1px solid #D7E4DD;">Note</th>
                      <th align="left" style="padding:6px 6px 8px 6px;font-size:11px;font-weight:600;color:#6A7D74;text-transform:uppercase;border-bottom:1px solid #D7E4DD;">Mode</th>
                      <th align="right" style="padding:6px 0 8px 6px;font-size:11px;font-weight:600;color:#6A7D74;text-transform:uppercase;border-bottom:1px solid #D7E4DD;">Amount</th>
                    </tr>
                  </thead>
                  <tbody>
                    $txRows
                  </tbody>
                </table>
                $overflowNote
              </td>
            </tr>
            """.trimIndent()
        } else {
            ""
        }

        val pdfNoticeHtml = if (pdfAttached) {
            """
            <div style="margin-top:14px;padding:10px 14px;background-color:#E6F4EE;border-radius:10px;font-size:12px;color:#0B6E4F;">
              <strong>PDF Statement Attached:</strong> A print-ready A4 PDF copy of this statement is attached to this email.
            </div>
            """.trimIndent()
        } else {
            ""
        }

        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>PaisaFlow Statement — $safePeriod</title>
</head>
<body style="margin:0;padding:0;background-color:#EEF3F0;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;color:#12241C;">
  <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background-color:#EEF3F0;padding:24px 12px;">
    <tr>
      <td align="center">
        <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="max-width:620px;background-color:#FFFFFF;border-radius:18px;overflow:hidden;border:1px solid #DCE6E0;">
          <!-- Header Banner -->
          <tr>
            <td style="background-color:#0B6E4F;padding:26px 28px;color:#FFFFFF;">
              <table role="presentation" width="100%" cellpadding="0" cellspacing="0">
                <tr>
                  <td>
                    <div style="font-size:22px;font-weight:800;letter-spacing:-0.3px;">₹ PaisaFlow</div>
                    <div style="font-size:13px;color:#D6F2E5;margin-top:4px;">Personal INR Expense Statement</div>
                  </td>
                  <td align="right" style="vertical-align:top;">
                    <span style="display:inline-block;background-color:rgba(255,255,255,0.16);color:#FFFFFF;font-size:11px;font-weight:700;padding:5px 11px;border-radius:99px;">
                      $safePeriod
                    </span>
                  </td>
                </tr>
              </table>
              <div style="margin-top:14px;font-size:12px;color:#C8EBD9;">
                Statement Period: <strong>$safeDateRange</strong>
              </div>
            </td>
          </tr>

          <!-- Greeting & Total Hero -->
          <tr>
            <td style="padding:24px 28px 16px 28px;">
              <p style="margin:0 0 16px 0;font-size:14px;line-height:1.5;color:#394B43;">
                $safeGreeting<br />
                Here is your PaisaFlow expense statement covering <strong>$safeDateRange</strong>.
              </p>

              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="background-color:#F4F9F6;border:1px solid #D9EAE1;border-radius:14px;">
                <tr>
                  <td style="padding:18px 20px;">
                    <div style="font-size:11px;font-weight:700;color:#0B6E4F;text-transform:uppercase;letter-spacing:0.8px;">Total Spent</div>
                    <div style="font-size:30px;font-weight:800;color:#0B6E4F;margin-top:4px;letter-spacing:-0.5px;">$totalFormatted</div>
                    <div style="font-size:12px;color:#52645B;margin-top:6px;">
                      $entryCount $entryLabel &middot; Avg $dailyAvgFormatted / active day
                    </div>
                  </td>
                </tr>
              </table>

              <table role="presentation" width="100%" cellpadding="0" cellspacing="8" style="margin-top:10px;border-collapse:separate;">
                <tr>
                  $paymentCellsHtml
                </tr>
              </table>

              $pdfNoticeHtml
            </td>
          </tr>

          <!-- Category Breakdown -->
          <tr>
            <td style="padding:8px 28px 20px 28px;">
              <h2 style="margin:0 0 12px 0;font-size:15px;font-weight:700;color:#0B6E4F;letter-spacing:0.2px;border-bottom:2px solid #E6F4EE;padding-bottom:8px;">
                Category Breakdown
              </h2>
              <table role="presentation" width="100%" cellpadding="0" cellspacing="0" style="border-collapse:collapse;">
                $categoryRowsHtml
              </table>
            </td>
          </tr>

          $budgetSectionHtml
          $transactionsSectionHtml

          <!-- Footer -->
          <tr>
            <td style="background-color:#F7FAF8;padding:18px 28px;border-top:1px solid #E3ECE7;font-size:11px;color:#6A7D74;line-height:1.6;">
              <div>Sent to <strong>$safeRecipient</strong> &middot; Generated on $generatedOn</div>
              <div style="margin-top:4px;">PaisaFlow Personal INR Ledger &middot; Amounts stored with exact paise precision.</div>
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&#39;")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
