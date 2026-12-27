package com.lukeneedham.poetrybook.ui.shelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lukeneedham.poetrybook.R
import com.lukeneedham.poetrybook.ui.theme.AppTheme
import kotlin.math.atan2
import kotlin.math.hypot

/**
 * The "New poem" button on the shelf: a simple flat pencil, in the app colours only, lying at an angle among the books.
 * It fills the cell it is given and has no outline, so it reads as an object on the shelf.
 *
 * @param onClick opens the page to write a new poem.
 */
@Composable
internal fun NewPoemPencil(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.new_poem)
    val body = AppTheme.current.colors.paper.accent
    val tip = AppTheme.current.colors.paper.text
    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        PencilDrawing.draw(this, body, tip)
    }
}

/** Draws the pencil, in a coordinate system where it lies along the x axis, eraser end first. */
private object PencilDrawing {
    fun draw(scope: DrawScope, body: Color, tip: Color) = with(scope) {
        val w = size.width
        val h = size.height
        // Lie along the cell's diagonal, so the pencil is as long as the cell allows.
        val angle = Math.toDegrees(atan2(h.toDouble(), w.toDouble())).toFloat()
        val thickness = w * 0.15f
        val length = hypot(w, h) - thickness * 2.2f
        translate(w / 2f, h / 2f) {
            rotate(-angle, pivot = Offset.Zero) {
                translate(-length / 2f, -thickness / 2f) {
                    drawPencil(length, thickness, body, tip)
                }
            }
        }
    }

    /** A flat pencil with its top-left at the origin: a rounded body, a band at the eraser end and a point. */
    private fun DrawScope.drawPencil(length: Float, t: Float, body: Color, tip: Color) {
        val bodyEnd = length * 0.82f
        val corner = CornerRadius(t * 0.18f, t * 0.18f)
        drawRoundRect(body, Offset.Zero, Size(bodyEnd, t), corner)
        drawRect(tip, Offset(length * 0.12f, 0f), Size(t * 0.08f, t))
        val point = Path().apply {
            moveTo(bodyEnd - 1f, 0f)
            lineTo(length, t / 2f)
            lineTo(bodyEnd - 1f, t)
            close()
        }
        drawPath(point, tip)
    }
}

@Composable
private fun PreviewHolder(width: Dp) {
    AppTheme {
        Box(Modifier.background(AppTheme.current.colors.paper.background)) {
            NewPoemPencil(onClick = {}, modifier = Modifier.width(width).aspectRatio(1f / 1.4f))
        }
    }
}

@Preview(widthDp = 140, heightDp = 200)
@Composable
private fun Preview() {
    PreviewHolder(140.dp)
}

@Preview(widthDp = 90, heightDp = 130)
@Composable
private fun PreviewNarrow() {
    PreviewHolder(90.dp)
}

@Preview(widthDp = 220, heightDp = 310)
@Composable
private fun PreviewWide() {
    PreviewHolder(220.dp)
}
