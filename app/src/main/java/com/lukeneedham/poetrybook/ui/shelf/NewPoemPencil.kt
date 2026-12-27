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
import androidx.compose.ui.graphics.Brush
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
 * The "New poem" button on the shelf: a semi-realistic pencil lying at an angle among the books.
 * It fills the cell it is given and has no outline, so it reads as an object on the shelf.
 *
 * @param onClick opens the page to write a new poem.
 */
@Composable
internal fun NewPoemPencil(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.new_poem)
    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        PencilDrawing.draw(this)
    }
}

/** Draws the pencil, in a coordinate system where it lies along the x axis, eraser end first. */
private object PencilDrawing {
    private val eraser = Brush.verticalGradient(listOf(Color(0xFFF2A3A8), Color(0xFFD9707A), Color(0xFFB9545F)))
    private val ferrule = Brush.verticalGradient(
        listOf(Color(0xFFE9ECEE), Color(0xFFB4BAC0), Color(0xFF8B9299), Color(0xFFC9CED2)),
    )
    private val ferruleGroove = Color(0xFF6E757C)
    private val woodLight = Color(0xFFFFD84D)
    private val woodMid = Color(0xFFF2B705)
    private val woodDark = Color(0xFFC98A00)
    private val edge = Color(0xFF9A6A00)
    private val cone = Brush.verticalGradient(listOf(Color(0xFFF1D3A4), Color(0xFFD9AE75), Color(0xFFB98A55)))
    private val graphite = Brush.verticalGradient(listOf(Color(0xFF6B6F75), Color(0xFF2E3136), Color(0xFF1B1D20)))
    private val shadow = Color(0x33000000)

    fun draw(scope: DrawScope) = with(scope) {
        val w = size.width
        val h = size.height
        // Lie along the cell's diagonal, so the pencil is as long as the cell allows.
        val angle = Math.toDegrees(atan2(h.toDouble(), w.toDouble())).toFloat()
        val thickness = w * 0.15f
        val length = hypot(w, h) - thickness * 2.2f
        translate(w / 2f, h / 2f) {
            rotate(-angle, pivot = Offset.Zero) {
                translate(-length / 2f, -thickness / 2f) {
                    drawPencil(length, thickness)
                }
            }
        }
    }

    /** Draws the pencil with its top-left at the origin. */
    private fun DrawScope.drawPencil(length: Float, t: Float) {
        val eraserEnd = length * 0.07f
        val ferruleEnd = length * 0.17f
        val bodyEnd = length * 0.78f
        val coneEnd = length * 0.92f
        val corner = CornerRadius(t * 0.18f, t * 0.18f)

        // Shadow on the shelf, offset down and a little behind.
        drawRoundRect(
            color = shadow,
            topLeft = Offset(t * 0.1f, t * 0.32f),
            size = Size(coneEnd, t),
            cornerRadius = CornerRadius(t * 0.5f, t * 0.5f),
        )

        // Eraser.
        drawRoundRect(
            brush = eraser,
            topLeft = Offset.Zero,
            size = Size(eraserEnd + corner.x, t),
            cornerRadius = corner,
        )

        // Ferrule with two grooves.
        drawRect(
            brush = ferrule,
            topLeft = Offset(eraserEnd, 0f),
            size = Size(ferruleEnd - eraserEnd, t),
        )
        for (fraction in listOf(0.3f, 0.7f)) {
            val x = eraserEnd + (ferruleEnd - eraserEnd) * fraction
            drawRect(ferruleGroove, Offset(x, 0f), Size(t * 0.04f, t))
        }

        // Hexagonal body: a light, a mid and a dark facet.
        val facet = t / 3f
        drawRect(woodLight, Offset(ferruleEnd, 0f), Size(bodyEnd - ferruleEnd, facet))
        drawRect(woodMid, Offset(ferruleEnd, facet), Size(bodyEnd - ferruleEnd, facet))
        drawRect(woodDark, Offset(ferruleEnd, facet * 2f), Size(bodyEnd - ferruleEnd, facet))
        drawLine(edge, Offset(ferruleEnd, 0f), Offset(bodyEnd, 0f), strokeWidth = t * 0.03f)
        drawLine(edge, Offset(ferruleEnd, t), Offset(bodyEnd, t), strokeWidth = t * 0.03f)

        // Sharpened wood, narrowing to the lead.
        val tipHalf = t * 0.09f
        val woodPath = Path().apply {
            moveTo(bodyEnd, 0f)
            lineTo(coneEnd, t / 2f - tipHalf)
            lineTo(coneEnd, t / 2f + tipHalf)
            lineTo(bodyEnd, t)
            close()
        }
        drawPath(woodPath, cone)

        // Graphite point.
        val leadPath = Path().apply {
            moveTo(coneEnd - 1f, t / 2f - tipHalf)
            lineTo(length, t / 2f)
            lineTo(coneEnd - 1f, t / 2f + tipHalf)
            close()
        }
        drawPath(leadPath, graphite)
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
