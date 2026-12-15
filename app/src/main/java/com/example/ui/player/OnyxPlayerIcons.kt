package com.example.ui.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

private var cachedAudioBoostIcon: ImageVector? = null

/**
 * Shared monochrome 24.dp player icon for Audio Boost:
 * rounded Material-weight speaker cone on the left paired with a bold '+' on the right.
 */
internal val AudioBoostIcon: ImageVector
    get() {
        cachedAudioBoostIcon?.let { return it }
        return ImageVector.Builder(
            name = "OnyxAudioBoost",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            // Rounded speaker cone (left: x = 2.5..11.5, y = 5.4..18.6)
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 1f,
                stroke = null,
                strokeAlpha = 1f,
                strokeLineWidth = 1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineMiter = 1f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(3.5f, 9.0f)
                lineTo(6.5f, 9.0f)
                lineTo(9.79f, 5.71f)
                curveTo(10.42f, 5.08f, 11.5f, 5.52f, 11.5f, 6.41f)
                verticalLineTo(17.59f)
                curveTo(11.5f, 18.48f, 10.42f, 18.92f, 9.79f, 18.29f)
                lineTo(6.5f, 15.0f)
                lineTo(3.5f, 15.0f)
                quadTo(2.5f, 15.0f, 2.5f, 14.0f)
                verticalLineTo(10.0f)
                quadTo(2.5f, 9.0f, 3.5f, 9.0f)
                close()
            }

            // Bold rounded '+' symbol (right: x = 13.5..21.5, y = 8.0..16.0, single non-overlapping path)
            path(
                fill = SolidColor(Color.White),
                fillAlpha = 1f,
                stroke = null,
                strokeAlpha = 1f,
                strokeLineWidth = 1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                strokeLineMiter = 1f,
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(16.4f, 9.1f)
                arcTo(
                    horizontalEllipseRadius = 1.1f,
                    verticalEllipseRadius = 1.1f,
                    theta = 0f,
                    isMoreThanHalf = false,
                    isPositiveArc = true,
                    x1 = 18.6f,
                    y1 = 9.1f
                )
                lineTo(18.6f, 10.9f)
                lineTo(20.4f, 10.9f)
                arcTo(
                    horizontalEllipseRadius = 1.1f,
                    verticalEllipseRadius = 1.1f,
                    theta = 0f,
                    isMoreThanHalf = false,
                    isPositiveArc = true,
                    x1 = 20.4f,
                    y1 = 13.1f
                )
                lineTo(18.6f, 13.1f)
                lineTo(18.6f, 14.9f)
                arcTo(
                    horizontalEllipseRadius = 1.1f,
                    verticalEllipseRadius = 1.1f,
                    theta = 0f,
                    isMoreThanHalf = false,
                    isPositiveArc = true,
                    x1 = 16.4f,
                    y1 = 14.9f
                )
                lineTo(16.4f, 13.1f)
                lineTo(14.6f, 13.1f)
                arcTo(
                    horizontalEllipseRadius = 1.1f,
                    verticalEllipseRadius = 1.1f,
                    theta = 0f,
                    isMoreThanHalf = false,
                    isPositiveArc = true,
                    x1 = 14.6f,
                    y1 = 10.9f
                )
                lineTo(16.4f, 10.9f)
                close()
            }
        }.build().also { cachedAudioBoostIcon = it }
    }
