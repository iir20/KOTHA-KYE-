package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Geometric vector-shape hero motif for KothaKey Setup screen.
 * Depicts concentric acoustic waves around a tactile microphone & keycap grid silhouette.
 */
@Composable
fun KothaKeyHeroVector(
    primaryColor: Color,
    accentColor: Color,
    highlightColor: Color,
    modifier: Modifier = Modifier.size(116.dp)
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.44f)

        // Concentric offline sound rings
        drawCircle(
            color = primaryColor.copy(alpha = 0.14f),
            radius = w * 0.46f,
            center = center
        )
        drawCircle(
            color = primaryColor.copy(alpha = 0.22f),
            radius = w * 0.34f,
            center = center,
            style = Stroke(width = w * 0.018f)
        )

        // Mini tactile keycap row silhouette behind base
        val keyW = w * 0.13f
        val keyH = h * 0.10f
        val rowY = h * 0.77f
        val startX = w * 0.15f
        for (i in 0..4) {
            val kColor = if (i == 2) accentColor.copy(alpha = 0.85f) else highlightColor.copy(alpha = 0.45f)
            drawRoundRect(
                color = kColor,
                topLeft = Offset(startX + i * (keyW + w * 0.025f), rowY),
                size = Size(keyW, keyH),
                cornerRadius = CornerRadius(w * 0.028f, w * 0.028f)
            )
        }

        // Microphone capsule body
        val capW = w * 0.22f
        val capH = h * 0.35f
        val capLeft = center.x - capW / 2f
        val capTop = center.y - capH / 2f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFEAF6F4))),
            topLeft = Offset(capLeft, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(capW / 2f, capW / 2f)
        )

        // Inner voice slit accent
        val slitW = capW * 0.28f
        val slitH = capH * 0.50f
        drawRoundRect(
            color = accentColor,
            topLeft = Offset(center.x - slitW / 2f, center.y - slitH / 2f),
            size = Size(slitW, slitH),
            cornerRadius = CornerRadius(slitW / 2f, slitW / 2f)
        )

        // Acoustic cradle arc
        val cradlePath = Path().apply {
            moveTo(center.x - w * 0.18f, center.y + h * 0.03f)
            cubicTo(
                center.x - w * 0.18f, center.y + h * 0.27f,
                center.x + w * 0.18f, center.y + h * 0.27f,
                center.x + w * 0.18f, center.y + h * 0.03f
            )
        }
        drawPath(
            path = cradlePath,
            color = Color.White,
            style = Stroke(width = w * 0.04f, cap = StrokeCap.Round)
        )

        // Stem
        drawLine(
            color = Color.White,
            start = Offset(center.x, center.y + h * 0.22f),
            end = Offset(center.x, h * 0.72f),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round
        )

        // Flanking sound ticks
        val leftX = center.x - w * 0.26f
        val rightX = center.x + w * 0.26f
        drawLine(
            color = highlightColor,
            start = Offset(leftX, center.y - h * 0.07f),
            end = Offset(leftX, center.y + h * 0.07f),
            strokeWidth = w * 0.028f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = highlightColor,
            start = Offset(rightX, center.y - h * 0.07f),
            end = Offset(rightX, center.y + h * 0.07f),
            strokeWidth = w * 0.028f,
            cap = StrokeCap.Round
        )
    }
}
