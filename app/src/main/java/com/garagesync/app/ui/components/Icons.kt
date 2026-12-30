package com.garagesync.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** The design's own line icons, as path data on a 24 x 24 grid. */
enum class Glyph(val path: String) {
    ChevronDown("M6 9l6 6 6-6"),
    ChevronRight("M9 6l6 6-6 6"),
    Bell("M6 9a6 6 0 0 1 12 0c0 6 2 7 2 8H4c0-1 2-2 2-8zM10 20.5h4"),
    Fuel("M5 20V5a1 1 0 0 1 1-1h7a1 1 0 0 1 1 1v15M3.5 20h12M5 11h9M14 13h2a1.5 1.5 0 0 1 1.5 1.5V17a1.5 1.5 0 0 0 3 0V9l-3-3"),
    Wrench("M20 7.5a5 5 0 0 1-6.7 4.7L7 18.5a2 2 0 0 1-3-3l6.3-6.3A5 5 0 0 1 16.5 4L13.8 6.7l.6 2.9 2.9.6z"),
    Info("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0-17 0M12 11v5M12 8v.1"),
    Home("M4 11l8-7 8 7v9h-5v-6H9v6H4z"),
    Plus("M12 5v14M5 12h14"),
    Lock("M7 10h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2zM8 10V7.5a4 4 0 0 1 8 0V10M12 14v2"),
    Close("M6 6l12 12M18 6L6 18"),
    Clip("M19 11l-7.5 7.5a4.5 4.5 0 0 1-6.4-6.4L13 4.3a3 3 0 0 1 4.2 4.2l-7.8 7.8a1.5 1.5 0 0 1-2.1-2.1L14 7.5"),
    Back("M19 12H5M11 6l-6 6 6 6"),
    File("M7 3.5h7l4.5 4.5V20a.5 .5 0 0 1-.5 .5H7a1 1 0 0 1-1-1v-15a1 1 0 0 1 1-1zM14 3.5V8h4.5M9 13h6M9 16.5h4"),
    Fingerprint("M6 11a6 6 0 0 1 12 0v2M9 19c-.7-1.8-1-4-1-6.5a4 4 0 0 1 8 0c0 2.5 .2 4.5 .8 6M12 12.5c0 3 .4 5.5 1.3 7.5M4.5 16c-.3-1.5-.5-3-.5-5a8 8 0 0 1 2.5-5.8"),
    Car("M5 12l1.6-4.6A2 2 0 0 1 8.5 6h7a2 2 0 0 1 1.9 1.4L19 12M4 12h16v5.5H4zM6 17.5V19M18 17.5V19M7.5 14.8h.1M16.5 14.8h.1"),
    Check("M5 12.5l4.5 4.5L19 7.5"),
    Download("M12 5v10M8 11.5l4 4 4-4M5 19h14"),
    SignOut("M10 5H6v14h4M14 8l4 4-4 4M18 12h-9"),
    Phone("M7.5 3h9A1.5 1.5 0 0 1 18 4.5v15a1.5 1.5 0 0 1-1.5 1.5h-9A1.5 1.5 0 0 1 6 19.5v-15A1.5 1.5 0 0 1 7.5 3zM11 17.8h2"),
    Pencil("M5 19l1-4L16 5l3 3L9 18z"),
}

@Composable
fun GlyphIcon(
    glyph: Glyph,
    modifier: Modifier = Modifier,
    size: Int = 24,
    stroke: Float = 1.7f,
    tint: Color = LocalContentColor.current,
) {
    val path = remember(glyph) { PathParser().parsePathString(glyph.path).toPath() }
    Canvas(modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, tint, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
