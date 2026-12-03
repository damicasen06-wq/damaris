package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.FinanceIncomeGreen
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters
import com.example.viewmodel.CategoryBreakdown
import com.example.viewmodel.MonthlyCashflowPoint
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun CategoryDonutChart(
    breakdowns: List<CategoryBreakdown>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val activeSlices = remember(breakdowns) { breakdowns.filter { it.spent > 0.0 } }
    var selectedIndex by remember(activeSlices) { mutableIntStateOf(if (activeSlices.isNotEmpty()) 0 else -1) }

    if (activeSlices.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(180.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Registra un gasto este mes para ver la distribución por categoría.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val total = activeSlices.sumOf { it.spent }
    val selected = activeSlices.getOrNull(selectedIndex) ?: activeSlices.first()
    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 550),
        label = "donut_sweep"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            Canvas(
                modifier = Modifier
                    .size(190.dp)
                    .pointerInput(activeSlices) {
                        detectTapGestures { offset ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val dx = offset.x - center.x
                            val dy = offset.y - center.y
                            val dist = hypot(dx, dy)
                            val radius = minOf(size.width, size.height) / 2f
                            if (dist in (radius * 0.35f)..radius) {
                                var angle = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                                if (angle < 0f) angle += 360f
                                var acc = 0f
                                activeSlices.forEachIndexed { idx, item ->
                                    val sweep = ((item.spent / total) * 360.0).toFloat()
                                    if (angle in acc..(acc + sweep)) {
                                        selectedIndex = idx
                                        return@detectTapGestures
                                    }
                                    acc += sweep
                                }
                            }
                        }
                    }
            ) {
                val baseStroke = 26.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = baseStroke)
                )
                var startAngle = -90f
                activeSlices.forEachIndexed { idx, item ->
                    val sliceSweep = ((item.spent / total) * 360.0).toFloat() * sweepProgress
                    val color = Formatters.parseColor(item.category.colorHex)
                    val isSelected = idx == selectedIndex
                    val strokeW = if (isSelected) baseStroke + 6.dp.toPx() else baseStroke
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = (sliceSweep - 2f).coerceAtLeast(1f),
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                    )
                    startAngle += sliceSweep
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = selected.category.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.currency(selected.spent, currencyCode),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = String.format(Locale.US, "%.1f%%", selected.percentageOfTotal * 100f),
                    style = MaterialTheme.typography.labelSmall,
                    color = Formatters.parseColor(selected.category.colorHex)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            activeSlices.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                val dotColor = Formatters.parseColor(item.category.colorHex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                            else Color.Transparent
                        )
                        .clickable { selectedIndex = idx }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item.category.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = String.format(Locale.US, "%.0f%%", item.percentageOfTotal * 100f),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = Formatters.currency(item.spent, currencyCode),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun CashflowComparisonChart(
    points: List<MonthlyCashflowPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    var selectedIdx by remember(points) { mutableIntStateOf(points.lastIndex) }
    val selected = points.getOrNull(selectedIdx) ?: points.last()
    val maxVal = remember(points) {
        points.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Selected month inspector pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = Formatters.monthDisplayName(selected.monthKey),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Balance: ${Formatters.currency(selected.net, currencyCode)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected.net >= 0) FinanceIncomeGreen else FinanceExpenseCoral
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Ingresos", style = MaterialTheme.typography.labelMedium, color = FinanceIncomeGreen)
                        Text(
                            Formatters.currency(selected.income, currencyCode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Egresos", style = MaterialTheme.typography.labelMedium, color = FinanceExpenseCoral)
                        Text(
                            Formatters.currency(selected.expense, currencyCode),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width / points.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                        selectedIdx = idx
                    }
                }
        ) {
            val slotW = size.width / points.size.toFloat()
            val chartH = size.height - 12.dp.toPx()

            // Subtle baseline grid lines
            listOf(0.25f, 0.5f, 0.75f, 1f).forEach { ratio ->
                val y = chartH * (1f - ratio) + 6.dp.toPx()
                drawLine(
                    color = gridColor.copy(alpha = 0.45f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            points.forEachIndexed { idx, pt ->
                val centerX = slotW * idx + slotW / 2f
                val barW = (slotW * 0.26f).coerceAtMost(18.dp.toPx())
                val gap = 4.dp.toPx()
                val isSelected = idx == selectedIdx

                if (isSelected) {
                    drawRoundRect(
                        color = gridColor.copy(alpha = 0.22f),
                        topLeft = Offset(slotW * idx + 4.dp.toPx(), 0f),
                        size = Size(slotW - 8.dp.toPx(), size.height),
                        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                    )
                }

                val incH = ((pt.income / maxVal).toFloat() * chartH).coerceAtLeast(if (pt.income > 0) 4.dp.toPx() else 0f)
                val expH = ((pt.expense / maxVal).toFloat() * chartH).coerceAtLeast(if (pt.expense > 0) 4.dp.toPx() else 0f)

                drawRoundRect(
                    color = if (isSelected) FinanceIncomeGreen else FinanceIncomeGreen.copy(alpha = 0.65f),
                    topLeft = Offset(centerX - barW - gap / 2f, size.height - incH),
                    size = Size(barW, incH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
                drawRoundRect(
                    color = if (isSelected) FinanceExpenseCoral else FinanceExpenseCoral.copy(alpha = 0.65f),
                    topLeft = Offset(centerX + gap / 2f, size.height - expH),
                    size = Size(barW, expH),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIdx = idx },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DailySpendingTrendChart(
    dailyExpenses: List<Pair<Int, Double>>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    if (dailyExpenses.isEmpty()) return
    var selectedDayIdx by remember(dailyExpenses) {
        val peakIdx = dailyExpenses.indices.maxByOrNull { dailyExpenses[it].second } ?: 0
        mutableIntStateOf(peakIdx)
    }
    val selected = dailyExpenses.getOrNull(selectedDayIdx) ?: (1 to 0.0)
    val maxExpense = remember(dailyExpenses) {
        dailyExpenses.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
    }
    val lineColor = MaterialTheme.colorScheme.secondary
    val fillTop = lineColor.copy(alpha = 0.35f)
    val fillBottom = lineColor.copy(alpha = 0.02f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Día ${selected.first} del mes",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = Formatters.currency(selected.second, currencyCode),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                color = lineColor
            )
        }

        Spacer(Modifier.height(10.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .pointerInput(dailyExpenses) {
                    detectTapGestures { offset ->
                        val idx = ((offset.x / size.width) * (dailyExpenses.size - 1))
                            .toInt()
                            .coerceIn(0, dailyExpenses.lastIndex)
                        selectedDayIdx = idx
                    }
                }
        ) {
            val stepX = if (dailyExpenses.size > 1) size.width / (dailyExpenses.size - 1) else size.width
            val padY = 10.dp.toPx()
            val usableH = size.height - padY * 2

            val coords = dailyExpenses.mapIndexed { idx, (_, value) ->
                val x = idx * stepX
                val y = padY + usableH * (1f - (value / maxExpense).toFloat())
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val strokePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val cx = (prev.x + curr.x) / 2f
                        cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                    }
                }
                val areaPath = Path().apply {
                    addPath(strokePath)
                    lineTo(coords.last().x, size.height)
                    lineTo(coords.first().x, size.height)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(listOf(fillTop, fillBottom))
                )
                drawPath(
                    path = strokePath,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            val selPoint = coords.getOrNull(selectedDayIdx)
            if (selPoint != null) {
                drawLine(
                    color = lineColor.copy(alpha = 0.4f),
                    start = Offset(selPoint.x, 0f),
                    end = Offset(selPoint.x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(
                    color = lineColor,
                    radius = 5.dp.toPx(),
                    center = selPoint
                )
            }
        }
    }
}
