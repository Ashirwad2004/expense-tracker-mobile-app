package com.personal.expensetracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.expensetracker.domain.model.Category
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PieChart(
    data: Map<String, Double>,
    modifier: Modifier = Modifier,
    currencySymbol: String = "₹"
) {
    val total = data.values.sum()
    if (total == 0.0) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No data available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    // Map categories to colors
    val categoryColors = remember(data) {
        data.keys.associateWith { categoryName ->
            val matchingCategory = Category.defaultCategories.find { it.name == categoryName }
            if (matchingCategory != null) {
                Color(android.graphics.Color.parseColor(matchingCategory.colorHex))
            } else {
                // Generate a stable color based on name hash
                val hash = categoryName.hashCode()
                val r = (hash and 0xFF0000 shr 16) % 200 + 55
                val g = (hash and 0x00FF00 shr 8) % 200 + 55
                val b = (hash and 0x0000FF) % 200 + 55
                Color(r, g, b)
            }
        }
    }

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        animatedProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1000)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(200.dp)) {
                var startAngle = -90f
                val chartSize = size.minDimension

                data.forEach { (category, amount) ->
                    val sweepAngle = ((amount / total) * 360f * animatedProgress.value).toFloat()
                    val color = categoryColors[category] ?: Color.Gray

                    // Draw inner circle for a donut chart look (modern aesthetic)
                    drawArc(
                        color = color,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = Offset((size.width - chartSize) / 2, (size.height - chartSize) / 2),
                        size = Size(chartSize, chartSize),
                        style = Stroke(width = 30.dp.toPx())
                    )
                    startAngle += sweepAngle
                }
            }

            // Draw center text (total expenses)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total Spent",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "$currencySymbol${String.format(Locale.US, "%.2f", total)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Grid Legend
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            data.forEach { (category, amount) ->
                val percentage = (amount / total) * 100
                val color = categoryColors[category] ?: Color.Gray

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(color, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$category (${String.format(Locale.US, "%.0f", percentage)}%)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun BarChart(
    data: List<Pair<String, Double>>,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty()) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No data available",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val maxVal = data.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0

    val animatedProgress = remember { Animatable(0f) }
    LaunchedEffect(data) {
        animatedProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 800)
        )
    }

    val barColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val textLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        
        // Define margins
        val bottomMargin = 25.dp.toPx()
        val topMargin = 10.dp.toPx()
        val leftMargin = 40.dp.toPx()
        val rightMargin = 10.dp.toPx()

        val chartWidth = width - leftMargin - rightMargin
        val chartHeight = height - bottomMargin - topMargin

        // Draw Y axis helper grid lines
        val lineCount = 4
        for (i in 0..lineCount) {
            val y = topMargin + chartHeight * (1f - i.toFloat() / lineCount)
            // Grid line
            drawLine(
                color = gridColor,
                start = Offset(leftMargin, y),
                end = Offset(width - rightMargin, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // Draw columns
        val barWidthRatio = 0.5f
        val colWidth = chartWidth / data.size
        val barWidth = colWidth * barWidthRatio

        data.forEachIndexed { index, (label, value) ->
            val colX = leftMargin + (index * colWidth) + (colWidth * (1f - barWidthRatio) / 2)
            val barHeight = (value / maxVal * chartHeight * animatedProgress.value).toFloat()
            val colY = topMargin + chartHeight - barHeight

            // Draw Bar with vertical gradient
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        barColor,
                        barColor.copy(alpha = 0.4f)
                    )
                ),
                topLeft = Offset(colX, colY),
                size = Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )

            // Draw bottom labels
            // (We'll let Android draw the labels centered below the bars)
        }
    }

    // We can draw labels and values separately in Compose for accurate alignment
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 40.dp, end = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        data.forEach { (label, _) ->
            Box(
                modifier = Modifier.width(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = textLabelColor
                )
            }
        }
    }
}
