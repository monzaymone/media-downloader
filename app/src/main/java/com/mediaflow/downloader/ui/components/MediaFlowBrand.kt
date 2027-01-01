package com.mediaflow.downloader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * High-DPI Jetpack Compose rendering of the MediaFlow "Flow Prism" emblem.
 * Uses the same 108x108 coordinate space as the Android adaptive icon.
 */
@Composable
fun MediaFlowLogoBadge(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val cornerRadius = size * (24f / 108f)
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF050912),
                        Color(0xFF0C1428),
                        Color(0xFF141E3E)
                    )
                )
            )
            .border(
                width = 0.75.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0x4DFFFFFF),
                        Color(0x332DD4BF),
                        Color(0x40A78BFA)
                    )
                ),
                shape = shape
            )
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val scaleX = this.size.width / 108f
            val scaleY = this.size.height / 108f

            // Ambient cyan & violet aurora glows
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x552DD4BF), Color.Transparent),
                    center = Offset(26f * scaleX, 22f * scaleY),
                    radius = 58f * scaleX
                ),
                radius = 58f * scaleX,
                center = Offset(26f * scaleX, 22f * scaleY)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5C8B5CF6), Color.Transparent),
                    center = Offset(84f * scaleX, 84f * scaleY),
                    radius = 60f * scaleX
                ),
                radius = 60f * scaleX,
                center = Offset(84f * scaleX, 84f * scaleY)
            )

            withTransform({
                scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
            }) {
                // Outer-left audio pulse pill
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFDDD6FE), Color(0xFF7C3AED)),
                        start = Offset(29.0f, 44.0f),
                        end = Offset(34.4f, 59.2f)
                    ),
                    topLeft = Offset(29.0f, 44.0f),
                    size = Size(5.4f, 15.2f),
                    cornerRadius = CornerRadius(2.7f, 2.7f)
                )

                // Inner-left primary audio stem pill
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF5F3FF), Color(0xFFA78BFA), Color(0xFF6D28D9)),
                        start = Offset(37.6f, 32.2f),
                        end = Offset(43.6f, 68.2f)
                    ),
                    topLeft = Offset(37.6f, 32.2f),
                    size = Size(6.0f, 36.0f),
                    cornerRadius = CornerRadius(3.0f, 3.0f)
                )

                // Notched play-prism wing
                val prismPath = Path().apply {
                    moveTo(48.0f, 36.2f)
                    quadraticTo(48.0f, 31.2f, 52.4f, 33.4f)
                    lineTo(74.2f, 44.0f)
                    quadraticTo(78.8f, 46.2f, 74.2f, 48.4f)
                    lineTo(69.2f, 50.8f)
                    lineTo(69.2f, 49.0f)
                    arcTo(
                        rect = Rect(57.2f, 43.0f, 69.2f, 55.0f),
                        startAngleDegrees = 0f,
                        sweepAngleDegrees = -180f,
                        forceMoveTo = false
                    )
                    lineTo(57.2f, 56.7f)
                    lineTo(52.4f, 59.0f)
                    quadraticTo(48.0f, 61.2f, 48.0f, 56.2f)
                    close()
                }
                drawPath(
                    path = prismPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFF5D0FE), Color(0xFFA855F7), Color(0xFF6366F1)),
                        start = Offset(48.0f, 31.2f),
                        end = Offset(76.0f, 58.5f)
                    )
                )

                // Hero download flow arrow
                val arrowPath = Path().apply {
                    moveTo(59.7f, 49.0f)
                    arcTo(
                        rect = Rect(59.7f, 45.5f, 66.7f, 52.5f),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )
                    lineTo(66.7f, 61.0f)
                    lineTo(72.5f, 61.0f)
                    quadraticTo(76.2f, 61.0f, 73.7f, 63.9f)
                    lineTo(65.6f, 73.3f)
                    quadraticTo(63.2f, 76.0f, 60.8f, 73.3f)
                    lineTo(52.7f, 63.9f)
                    quadraticTo(50.2f, 61.0f, 53.9f, 61.0f)
                    lineTo(59.7f, 61.0f)
                    close()
                }
                drawPath(
                    path = arrowPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFFCCFBF1), Color(0xFF2DD4BF), Color(0xFF0D9488)),
                        start = Offset(56.0f, 45.5f),
                        end = Offset(69.0f, 75.5f)
                    )
                )
            }
        }
    }
}

@Composable
fun MediaFlowWordmark(
    modifier: Modifier = Modifier,
    badgeSize: Dp = 30.dp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        MediaFlowLogoBadge(size = badgeSize)
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Media")
                }
                withStyle(
                    SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Flow")
                }
            },
            style = MaterialTheme.typography.titleLarge.copy(
                letterSpacing = (-0.5).sp
            )
        )
    }
}
