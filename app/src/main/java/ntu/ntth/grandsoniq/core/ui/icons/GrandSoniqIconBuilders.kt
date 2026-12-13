package ntu.ntth.grandsoniq.core.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal fun gsIcon(
    name: String,
    autoMirror: Boolean = false,
    block: ImageVector.Builder.() -> Unit
): ImageVector = ImageVector.Builder(
    name = "GrandSoniq.$name",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror
).apply(block).build()

internal fun ImageVector.Builder.gsStroke(
    strokeWidth: Float = 1.9f,
    cap: StrokeCap = StrokeCap.Round,
    join: StrokeJoin = StrokeJoin.Round,
    block: PathBuilder.() -> Unit
) {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = strokeWidth,
        strokeLineCap = cap,
        strokeLineJoin = join,
        pathBuilder = block
    )
}

internal fun ImageVector.Builder.gsFill(
    fillType: PathFillType = PathFillType.NonZero,
    block: PathBuilder.() -> Unit
) {
    path(
        fill = SolidColor(Color.Black),
        pathFillType = fillType,
        pathBuilder = block
    )
}

internal fun PathBuilder.gsCircle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx - r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx + r, cy)
    close()
}

internal fun PathBuilder.gsRoundedRect(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    r: Float
) {
    val cr = r.coerceAtMost(minOf(right - left, bottom - top) / 2f)
    moveTo(left + cr, top)
    lineTo(right - cr, top)
    arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, right, top + cr)
    lineTo(right, bottom - cr)
    arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, right - cr, bottom)
    lineTo(left + cr, bottom)
    arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, left, bottom - cr)
    lineTo(left, top + cr)
    arcTo(cr, cr, 0f, isMoreThanHalf = false, isPositiveArc = true, left + cr, top)
    close()
}
