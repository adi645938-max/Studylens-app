package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DiagramNode
import com.example.data.EducationalDiagram
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHighlight
import com.example.ui.theme.IndigoConcept
import com.example.ui.theme.TealScience
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun EducationalDiagramCard(
    diagram: EducationalDiagram,
    onExplainDiagram: (EducationalDiagram) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedNode by remember(diagram.diagramId) { mutableStateOf<DiagramNode?>(null) }
    val primary = MaterialTheme.colorScheme.primary
    val secondary = TealScience
    val tertiary = IndigoConcept
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outline

    StudyCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PillBadge(
                    text = diagram.diagramType.replaceFirstChar { it.uppercase() } + " Diagram",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = diagram.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (diagram.conceptName.isNotBlank()) {
                    Text(
                        text = "Linked to: ${diagram.conceptName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Interactive vector diagram stage
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(surfaceBg)
        ) {
            val wPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val hPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val nodeMap = remember(diagram.nodes) { diagram.nodes.associateBy { it.id } }

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawDiagramBackdrop(diagram.diagramType, primary, secondary, tertiary, outline)

                // Connections & directional arrowheads
                diagram.connections.forEach { conn ->
                    val from = nodeMap[conn.fromId] ?: return@forEach
                    val to = nodeMap[conn.toId] ?: return@forEach
                    val start = Offset(from.xPercent * size.width, from.yPercent * size.height)
                    val end = Offset(to.xPercent * size.width, to.yPercent * size.height)
                    drawArrowLine(start, end, primary.copy(alpha = 0.78f))
                }
            }

            // Tappable node chips aligned accurately to node coordinates
            diagram.nodes.forEach { node ->
                val isSelected = selectedNode?.id == node.id
                val chipWidth = 104.dp
                val chipHeight = 40.dp
                val xPx = (node.xPercent * wPx) - (with(androidx.compose.ui.platform.LocalDensity.current) { chipWidth.toPx() } / 2f)
                val yPx = (node.yPercent * hPx) - (with(androidx.compose.ui.platform.LocalDensity.current) { chipHeight.toPx() } / 2f)
                val nodeColor = when (node.shape) {
                    "circle" -> secondary.copy(alpha = 0.14f)
                    "pill" -> tertiary.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.surface
                }
                val borderColor = if (isSelected) primary else outline
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                xPx.roundToInt().coerceIn(8, (wPx - 8).roundToInt()),
                                yPx.roundToInt().coerceIn(8, (hPx - 8).roundToInt())
                            )
                        }
                        .minimumInteractiveComponentSize()
                        .size(width = chipWidth, height = chipHeight)
                        .clip(
                            if (node.shape == "circle" || node.shape == "pill") RoundedCornerShape(50)
                            else RoundedCornerShape(10.dp)
                        )
                        .background(if (isSelected) primary else nodeColor)
                        .clickable {
                            selectedNode = if (isSelected) null else node
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = Color.Transparent,
                        border = if (isSelected) null else BorderStroke(1.2.dp, borderColor),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = node.label,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Connection legend
        val labelledConnections = diagram.connections.filter { it.label.isNotBlank() }
        if (labelledConnections.isNotEmpty()) {
            val nodeMap = diagram.nodes.associateBy { it.id }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                labelledConnections.take(4).forEach { c ->
                    val f = nodeMap[c.fromId]?.label ?: c.fromId
                    val t = nodeMap[c.toId]?.label ?: c.toId
                    Text(
                        text = "• $f → $t: ${c.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Selected label detail
        AnimatedVisibility(visible = selectedNode != null) {
            selectedNode?.let { node ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = primary, modifier = Modifier.size(18.dp))
                        Column {
                            Text(node.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                            if (node.detail.isNotBlank()) {
                                Text(node.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        if (selectedNode == null) {
            Text(
                text = "Tap any label above to inspect its role.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = diagram.caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        if (diagram.examTip.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = AmberContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = AmberHighlight, modifier = Modifier.size(18.dp))
                    Text(
                        text = diagram.examTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF78350F)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = { onExplainDiagram(diagram) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("explain_diagram_button_${diagram.diagramId}")
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.explain_this_diagram))
        }
    }
}

private fun DrawScope.drawDiagramBackdrop(
    type: String,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    outline: Color
) {
    // Subtle scientific grid
    val step = 28.dp.toPx()
    var x = step
    while (x < size.width) {
        drawLine(outline.copy(alpha = 0.22f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(outline.copy(alpha = 0.22f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }

    val cx = size.width / 2f
    val cy = size.height / 2f

    when (type.lowercase()) {
        "wave" -> {
            drawLine(outline.copy(alpha = 0.6f), Offset(20f, cy), Offset(size.width - 20f, cy), 2f)
            val path = Path()
            val amp = size.height * 0.28f
            val steps = 80
            for (i in 0..steps) {
                val px = 20f + (size.width - 40f) * (i.toFloat() / steps)
                val py = cy - sin((i.toFloat() / steps) * 4f * PI.toFloat()) * amp
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(path, primary.copy(alpha = 0.45f), style = Stroke(width = 5f, cap = StrokeCap.Round))
        }
        "atom" -> {
            drawCircle(primary.copy(alpha = 0.16f), radius = 34f, center = Offset(cx, cy))
            drawCircle(primary.copy(alpha = 0.3f), radius = 92f, center = Offset(cx, cy), style = Stroke(3f))
            drawCircle(secondary.copy(alpha = 0.3f), radius = 148f, center = Offset(cx, cy), style = Stroke(2.5f))
            drawCircle(tertiary.copy(alpha = 0.22f), radius = 200f, center = Offset(cx, cy), style = Stroke(2f))
        }
        "cell" -> {
            drawRoundRect(
                color = secondary.copy(alpha = 0.12f),
                topLeft = Offset(size.width * 0.12f, size.height * 0.1f),
                size = Size(size.width * 0.76f, size.height * 0.8f),
                cornerRadius = CornerRadius(48f, 48f)
            )
            drawRoundRect(
                color = secondary.copy(alpha = 0.4f),
                topLeft = Offset(size.width * 0.12f, size.height * 0.1f),
                size = Size(size.width * 0.76f, size.height * 0.8f),
                cornerRadius = CornerRadius(48f, 48f),
                style = Stroke(5f)
            )
            drawCircle(tertiary.copy(alpha = 0.18f), radius = 58f, center = Offset(cx, cy))
        }
        "earth" -> {
            drawCircle(Color(0xFF3B82F6).copy(alpha = 0.12f), radius = 195f, center = Offset(cx, cy))
            drawCircle(Color(0xFFF59E0B).copy(alpha = 0.16f), radius = 140f, center = Offset(cx, cy))
            drawCircle(Color(0xFFEA580C).copy(alpha = 0.20f), radius = 90f, center = Offset(cx, cy))
            drawCircle(Color(0xFFDC2626).copy(alpha = 0.26f), radius = 45f, center = Offset(cx, cy))
        }
        "cycle" -> {
            drawCircle(
                color = primary.copy(alpha = 0.28f),
                radius = minOf(size.width, size.height) * 0.34f,
                center = Offset(cx, cy),
                style = Stroke(
                    width = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                )
            )
        }
        "circuit" -> {
            drawRoundRect(
                color = primary.copy(alpha = 0.4f),
                topLeft = Offset(size.width * 0.16f, size.height * 0.2f),
                size = Size(size.width * 0.68f, size.height * 0.6f),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(4f)
            )
        }
        "timeline" -> {
            drawLine(primary.copy(alpha = 0.45f), Offset(28f, cy), Offset(size.width - 28f, cy), strokeWidth = 6f, cap = StrokeCap.Round)
        }
        "heart" -> {
            drawCircle(Color(0xFFEF4444).copy(alpha = 0.12f), radius = 120f, center = Offset(cx, cy))
            drawLine(Color(0xFFEF4444).copy(alpha = 0.25f), Offset(cx, cy - 110f), Offset(cx, cy + 110f), 3f)
            drawLine(Color(0xFF3B82F6).copy(alpha = 0.25f), Offset(cx - 110f, cy), Offset(cx + 110f, cy), 3f)
        }
        "geometry" -> {
            val path = Path().apply {
                moveTo(cx, size.height * 0.16f)
                lineTo(size.width * 0.2f, size.height * 0.82f)
                lineTo(size.width * 0.8f, size.height * 0.82f)
                close()
            }
            drawPath(path, primary.copy(alpha = 0.08f))
            drawPath(path, primary.copy(alpha = 0.4f), style = Stroke(3.5f))
        }
        else -> {
            // Subtle focal glow for flow diagrams
            drawCircle(primary.copy(alpha = 0.06f), radius = minOf(size.width, size.height) * 0.45f, center = Offset(cx, cy))
        }
    }
}

private fun DrawScope.drawArrowLine(start: Offset, end: Offset, color: Color) {
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val trim = 36f
    val adjEnd = Offset(
        end.x - (cos(angle) * trim).toFloat(),
        end.y - (sin(angle) * trim).toFloat()
    )
    drawLine(color, start, adjEnd, strokeWidth = 3.5f, cap = StrokeCap.Round)
    val arrowLen = 14f
    val p1 = Offset(
        adjEnd.x - arrowLen * cos(angle - 0.5).toFloat(),
        adjEnd.y - arrowLen * sin(angle - 0.5).toFloat()
    )
    val p2 = Offset(
        adjEnd.x - arrowLen * cos(angle + 0.5).toFloat(),
        adjEnd.y - arrowLen * sin(angle + 0.5).toFloat()
    )
    val head = Path().apply {
        moveTo(adjEnd.x, adjEnd.y)
        lineTo(p1.x, p1.y)
        lineTo(p2.x, p2.y)
        close()
    }
    drawPath(head, color)
}
