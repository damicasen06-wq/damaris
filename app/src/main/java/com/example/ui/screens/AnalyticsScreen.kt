package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.CashflowComparisonChart
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.DailySpendingTrendChart
import com.example.ui.components.MonthSelectorBar
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.FinanceIncomeGreen
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.DashboardSummary
import java.util.Locale

@Composable
fun AnalyticsScreen(
    summary: DashboardSummary,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSharePdf: () -> Unit,
    onSavePdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = summary.profile?.currencyCode ?: "USD"
    val expenseDeltaPct = calculateDeltaPct(summary.monthExpense, summary.previousMonthExpense)
    val incomeDeltaPct = calculateDeltaPct(summary.monthIncome, summary.previousMonthIncome)

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("Reportes y Análisis", style = MaterialTheme.typography.headlineMedium)
            }

            item {
                MonthSelectorBar(
                    monthKey = summary.selectedMonthKey,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth
                )
            }

            // Export PDF buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onSavePdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("export_pdf_save_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Guardar PDF")
                        Spacer(Modifier.width(8.dp))
                        Text("Guardar PDF")
                    }
                    OutlinedButton(
                        onClick = onSharePdf,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("export_pdf_share_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Compartir PDF")
                        Spacer(Modifier.width(8.dp))
                        Text("Compartir PDF")
                    }
                }
            }

            // Comparative Month-over-Month KPI Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ComparativeKpiCard(
                        title = "Ingresos",
                        value = Formatters.currency(summary.monthIncome, currency),
                        deltaText = incomeDeltaPct?.let {
                            val sign = if (it >= 0) "+" else ""
                            "$sign${String.format(Locale.US, "%.0f%%", it)} vs mes ant."
                        } ?: "Sin base mes ant.",
                        isPositiveGood = true,
                        deltaValue = incomeDeltaPct,
                        modifier = Modifier.weight(1f)
                    )
                    ComparativeKpiCard(
                        title = "Egresos",
                        value = Formatters.currency(summary.monthExpense, currency),
                        deltaText = expenseDeltaPct?.let {
                            val sign = if (it >= 0) "+" else ""
                            "$sign${String.format(Locale.US, "%.0f%%", it)} vs mes ant."
                        } ?: "Sin base mes ant.",
                        isPositiveGood = false,
                        deltaValue = expenseDeltaPct,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Financial Health & Savings Rate
            item {
                val savingsPct = (summary.savingsRate * 100f).toInt()
                val healthLabel = when {
                    summary.monthIncome == 0.0 && summary.monthExpense == 0.0 -> "Sin datos este mes"
                    savingsPct >= 20 -> "Salud financiera sólida ($savingsPct% ahorro)"
                    savingsPct >= 0 -> "Flujo equilibrado ($savingsPct% ahorro)"
                    else -> "Déficit mensual ($savingsPct%)"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Salud Financiera del Mes", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = healthLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (savingsPct >= 0) FinanceIncomeGreen else FinanceExpenseCoral,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Balance neto: ${Formatters.currency(summary.monthNet, currency)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Interactive Category Donut Chart
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Gastos por Categoría", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Toca una sección del gráfico para ver detalles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        CategoryDonutChart(
                            breakdowns = summary.categoryBreakdowns,
                            currencyCode = currency
                        )
                    }
                }
            }

            // 6-Month Comparative Bar Chart
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Comparativa 6 Meses", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Toca cualquier mes para comparar ingresos vs egresos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        CashflowComparisonChart(
                            points = summary.sixMonthTrend,
                            currencyCode = currency
                        )
                    }
                }
            }

            // Daily Trend Sparkline
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Ritmo de Gasto Diario", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Toca la curva para inspeccionar un día específico",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        DailySpendingTrendChart(
                            dailyExpenses = summary.dailyExpensesInMonth,
                            currencyCode = currency
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun ComparativeKpiCard(
    title: String,
    value: String,
    deltaText: String,
    isPositiveGood: Boolean,
    deltaValue: Float?,
    modifier: Modifier = Modifier
) {
    val deltaColor = when {
        deltaValue == null -> MaterialTheme.colorScheme.onSurfaceVariant
        isPositiveGood && deltaValue >= 0f -> FinanceIncomeGreen
        !isPositiveGood && deltaValue <= 0f -> FinanceIncomeGreen
        else -> FinanceExpenseCoral
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = deltaText,
                style = MaterialTheme.typography.labelMedium,
                color = deltaColor
            )
        }
    }
}

private fun calculateDeltaPct(current: Double, previous: Double): Float? {
    if (previous <= 0.0) return null
    return (((current - previous) / previous) * 100.0).toFloat()
}
