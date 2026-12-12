package com.saif.sam.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Draw-your-pattern pad (3×3). Reports the pattern as dot numbers 1-9, e.g. "14789". */
@Composable
fun PatternPad(initial: String = "", modifier: Modifier = Modifier, onComplete: (String) -> Unit) {
    val p = LocalSam.current
    var seq by remember { mutableStateOf(initial.mapNotNull { (it - '1').takeIf { d -> d in 0..8 } }) }
    var finger by remember { mutableStateOf<Offset?>(null) }

    fun centers(size: Float) = (0..8).map { Offset(size * ((it % 3) * 2 + 1) / 6f, size * ((it / 3) * 2 + 1) / 6f) }
    fun hit(o: Offset, size: Float): Int? = centers(size).indexOfFirst { (it - o).getDistance() < size / 8f }.takeIf { it >= 0 }

    Canvas(
        modifier.size(232.dp).pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { o -> seq = listOfNotNull(hit(o, size.width.toFloat())); finger = o },
                onDrag = { change, _ ->
                    val o = change.position; finger = o
                    hit(o, size.width.toFloat())?.let { if (it !in seq) seq = seq + it }
                },
                onDragEnd = {
                    finger = null
                    if (seq.size >= 4) onComplete(seq.joinToString("") { (it + 1).toString() }) else seq = emptyList()
                },
                onDragCancel = { finger = null; seq = emptyList() }
            )
        }
    ) {
        val c = centers(size.width)
        for (i in 1 until seq.size) drawLine(p.accent, c[seq[i - 1]], c[seq[i]], strokeWidth = 10f, cap = StrokeCap.Round)
        val f = finger
        if (f != null && seq.isNotEmpty()) drawLine(p.accent.copy(alpha = 0.5f), c[seq.last()], f, strokeWidth = 8f, cap = StrokeCap.Round)
        c.forEachIndexed { i, o ->
            val on = i in seq
            drawCircle(if (on) p.accent.copy(alpha = 0.22f) else p.stroke, radius = size.width / 11f, center = o)
            drawCircle(if (on) p.accent else p.textDim, radius = if (on) 14f else 10f, center = o)
            if (on) drawCircle(p.accent2, radius = size.width / 11f, center = o, style = Stroke(3f))
        }
    }
}
