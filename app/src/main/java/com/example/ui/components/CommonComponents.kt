package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ExpenseCategory
import com.example.model.TransactionRecord
import com.example.model.TransactionSource
import com.example.model.TransactionType
import com.example.ui.theme.FinanceExpenseCoral
import com.example.ui.theme.FinanceIncomeGreen
import com.example.ui.theme.FinanceTransferSky
import com.example.ui.theme.MonoFontFamily
import com.example.util.Formatters

@Composable
fun MonthSelectorBar(
    monthKey: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Mes anterior"
                )
            }
            Text(
                text = Formatters.monthDisplayName(monthKey),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Mes siguiente"
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionRecord,
    category: ExpenseCategory?,
    currencyCode: String,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val accentColor = when (tx.parsedType) {
        TransactionType.INCOME -> FinanceIncomeGreen
        TransactionType.EXPENSE -> category?.let { Formatters.parseColor(it.colorHex) } ?: FinanceExpenseCoral
        TransactionType.TRANSFER -> FinanceTransferSky
    }
    val amountColor = when (tx.parsedType) {
        TransactionType.INCOME -> FinanceIncomeGreen
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> FinanceTransferSky
    }
    val prefix = when (tx.parsedType) {
        TransactionType.INCOME -> "+"
        TransactionType.EXPENSE -> "-"
        TransactionType.TRANSFER -> "⇄ "
    }
    val icon = if (tx.parsedType == TransactionType.TRANSFER) {
        Icons.Rounded.SwapHoriz
    } else {
        Formatters.categoryIcon(category?.iconKey ?: "other")
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = tx.categoryName,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tx.counterparty.isNotBlank()) {
                    val rolePrefix = when (tx.parsedType) {
                        TransactionType.INCOME -> "Depositó: "
                        TransactionType.EXPENSE -> "Destino: "
                        TransactionType.TRANSFER -> "Ref.: "
                    }
                    Text(
                        text = "$rolePrefix${tx.counterparty}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (tx.parsedType == TransactionType.INCOME) {
                            FinanceIncomeGreen
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val subtitle = buildString {
                    append(tx.categoryName)
                    append(" • ")
                    append(tx.accountName)
                    if (tx.parsedType == TransactionType.TRANSFER && !tx.destinationAccountName.isNullOrBlank()) {
                        append(" → ${tx.destinationAccountName}")
                    }
                    when (tx.parsedSource) {
                        TransactionSource.BANK_CSV_IMPORT -> append(" • Banco CSV")
                        TransactionSource.BANK_NOTIFICATION -> append(" • Banco en vivo")
                        TransactionSource.MANUAL -> Unit
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = Formatters.shortDate(tx.occurredAtMillis),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix${Formatters.currency(tx.amount, currencyCode)}",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = amountColor
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("delete_tx_${tx.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar movimiento",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
