package dev.saltartist.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 用 Canvas 画控制图标。宿主不保证加载 material-icons，自绘可以避免图标字体依赖，
 * 并让颜色、尺寸跟随当前页面的主题色。几何细节参照 Apple SF Symbols 保持圆润。
 */
@Composable
internal fun PlayGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        // 圆角播放三角（SF Symbols play.fill 比例）
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.16f)
            cubicTo(w * 0.22f, h * 0.08f, w * 0.30f, h * 0.04f, w * 0.38f, h * 0.085f)
            lineTo(w * 0.87f, h * 0.42f)
            cubicTo(w * 0.94f, h * 0.465f, w * 0.94f, h * 0.535f, w * 0.87f, h * 0.58f)
            lineTo(w * 0.38f, h * 0.915f)
            cubicTo(w * 0.30f, h * 0.96f, w * 0.22f, h * 0.92f, w * 0.22f, h * 0.84f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
internal fun PauseGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val radius = CornerRadius(w * 0.08f)
        drawRoundRect(color, topLeft = Offset(w * 0.18f, h * 0.12f), size = Size(w * 0.23f, h * 0.76f), cornerRadius = radius)
        drawRoundRect(color, topLeft = Offset(w * 0.59f, h * 0.12f), size = Size(w * 0.23f, h * 0.76f), cornerRadius = radius)
    }
}

/** 柔和 S 曲线交叉随机播放图标（参照 SF Symbols shuffle）。 */
@Composable
internal fun ShuffleGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = h * 0.115f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val lowerToUpper = Path().apply {
            moveTo(w * 0.08f, h * 0.72f)
            lineTo(w * 0.26f, h * 0.72f)
            cubicTo(w * 0.44f, h * 0.72f, w * 0.52f, h * 0.28f, w * 0.70f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.28f)
        }
        drawPath(lowerToUpper, color, style = stroke)
        val upperToLower = Path().apply {
            moveTo(w * 0.08f, h * 0.28f)
            lineTo(w * 0.26f, h * 0.28f)
            cubicTo(w * 0.44f, h * 0.28f, w * 0.52f, h * 0.72f, w * 0.70f, h * 0.72f)
            lineTo(w * 0.88f, h * 0.72f)
        }
        drawPath(upperToLower, color, style = stroke)
        val topArrow = Path().apply {
            moveTo(w * 0.75f, h * 0.14f)
            lineTo(w * 0.91f, h * 0.28f)
            lineTo(w * 0.75f, h * 0.42f)
        }
        drawPath(topArrow, color, style = stroke)
        val bottomArrow = Path().apply {
            moveTo(w * 0.75f, h * 0.58f)
            lineTo(w * 0.91f, h * 0.72f)
            lineTo(w * 0.75f, h * 0.86f)
        }
        drawPath(bottomArrow, color, style = stroke)
    }
}

@Composable
internal fun BackGlyph(color: Color, box: Dp = 16.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.63f, h * 0.18f)
            lineTo(w * 0.31f, h * 0.50f)
            lineTo(w * 0.63f, h * 0.82f)
        }
        drawPath(path, color, style = Stroke(width = h * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun ChevronRightGlyph(color: Color, box: Dp = 12.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.35f, h * 0.18f)
            lineTo(w * 0.67f, h * 0.50f)
            lineTo(w * 0.35f, h * 0.82f)
        }
        drawPath(path, color, style = Stroke(width = h * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** 收藏心形；[filled] 为真时实心。 */
@Composable
internal fun HeartGlyph(color: Color, box: Dp = 14.dp, filled: Boolean = false) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.90f)
            cubicTo(w * 0.06f, h * 0.60f, w * 0.06f, h * 0.20f, w * 0.30f, h * 0.16f)
            cubicTo(w * 0.42f, h * 0.14f, w * 0.48f, h * 0.24f, w * 0.50f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.24f, w * 0.58f, h * 0.14f, w * 0.70f, h * 0.16f)
            cubicTo(w * 0.94f, h * 0.20f, w * 0.94f, h * 0.60f, w * 0.50f, h * 0.90f)
            close()
        }
        drawPath(path, color, style = if (filled) Fill else Stroke(width = h * 0.10f, join = StrokeJoin.Round))
    }
}

/** 分享：方框 + 右上出箭。 */
@Composable
internal fun ShareGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = h * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.10f), stroke.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.28f, h * 0.28f)
            lineTo(w * 0.50f, h * 0.08f)
            lineTo(w * 0.72f, h * 0.28f)
        }
        drawPath(head, color, style = stroke)
        val tray = Path().apply {
            moveTo(w * 0.20f, h * 0.44f)
            lineTo(w * 0.20f, h * 0.90f)
            lineTo(w * 0.80f, h * 0.90f)
            lineTo(w * 0.80f, h * 0.44f)
        }
        drawPath(tray, color, style = stroke)
    }
}

/** 圆形对勾：对应宿主顶部那颗「已完成/已入库」按钮。 */
@Composable
internal fun CheckCircleGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = h * 0.10f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color, radius = w * 0.44f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
        val tick = Path().apply {
            moveTo(w * 0.30f, h * 0.52f)
            lineTo(w * 0.45f, h * 0.67f)
            lineTo(w * 0.71f, h * 0.36f)
        }
        drawPath(tick, color, style = stroke)
    }
}

/** 放大镜。 */
@Composable
internal fun SearchGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = h * 0.115f
        drawCircle(color, radius = w * 0.31f, center = Offset(w * 0.44f, h * 0.44f), style = Stroke(width = stroke))
        drawLine(color, Offset(w * 0.67f, h * 0.67f), Offset(w * 0.88f, h * 0.88f), stroke, StrokeCap.Round)
    }
}

@Composable
internal fun DownloadGlyph(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val stroke = Stroke(width = w * 0.105f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawLine(color, Offset(w * 0.50f, w * 0.14f), Offset(w * 0.50f, w * 0.65f), stroke.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.27f, w * 0.44f)
            lineTo(w * 0.50f, w * 0.67f)
            lineTo(w * 0.73f, w * 0.44f)
        }
        drawPath(head, color, style = stroke)
        drawLine(color, Offset(w * 0.16f, w * 0.86f), Offset(w * 0.84f, w * 0.86f), stroke.width, StrokeCap.Round)
    }
}

/** 三个点（Apple 的 more 菜单）。 */
@Composable
internal fun MoreGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        val r = h * 0.088f
        listOf(0.22f, 0.50f, 0.78f).forEach { x ->
            drawCircle(color, radius = r, center = Offset(w * x, h * 0.50f))
        }
    }
}

@Composable
internal fun CloseGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val stroke = size.width * 0.13f
        drawLine(color, Offset(size.width * 0.18f, size.height * 0.18f), Offset(size.width * 0.82f, size.height * 0.82f), stroke, StrokeCap.Round)
        drawLine(color, Offset(size.width * 0.82f, size.height * 0.18f), Offset(size.width * 0.18f, size.height * 0.82f), stroke, StrokeCap.Round)
    }
}

@Composable
internal fun InfoGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        drawCircle(color, radius = w * 0.43f, style = Stroke(w * 0.09f))
        drawCircle(color, radius = w * 0.06f, center = Offset(w * 0.5f, w * 0.29f))
        drawLine(color, Offset(w * 0.5f, w * 0.45f), Offset(w * 0.5f, w * 0.72f), w * 0.095f, StrokeCap.Round)
    }
}

@Composable
internal fun CopyGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val stroke = Stroke(w * 0.085f, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(w * 0.12f, w * 0.10f), Size(w * 0.54f, w * 0.65f), CornerRadius(w * 0.12f), style = stroke)
        drawRoundRect(color, Offset(w * 0.35f, w * 0.27f), Size(w * 0.54f, w * 0.65f), CornerRadius(w * 0.12f), style = stroke)
    }
}

@Composable
internal fun LetterGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val stroke = Stroke(w * 0.095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val a = Path().apply {
            moveTo(w * 0.16f, w * 0.86f)
            lineTo(w * 0.50f, w * 0.12f)
            lineTo(w * 0.84f, w * 0.86f)
        }
        drawPath(a, color, style = stroke)
        drawLine(color, Offset(w * 0.30f, w * 0.60f), Offset(w * 0.70f, w * 0.60f), stroke.width, StrokeCap.Round)
    }
}

@Composable
internal fun PhotoGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val stroke = Stroke(w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawRoundRect(color, Offset(w * 0.08f, w * 0.14f), Size(w * 0.84f, w * 0.72f), CornerRadius(w * 0.14f), style = stroke)
        drawCircle(color, w * 0.075f, Offset(w * 0.33f, w * 0.36f))
        val path = Path().apply {
            moveTo(w * 0.14f, w * 0.78f)
            lineTo(w * 0.43f, w * 0.52f)
            lineTo(w * 0.60f, w * 0.66f)
            lineTo(w * 0.76f, w * 0.48f)
            lineTo(w * 0.89f, w * 0.68f)
        }
        drawPath(path, color, style = Stroke(w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
internal fun RefreshGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val stroke = Stroke(w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawArc(color, 35f, 290f, false, Offset(w * 0.15f, w * 0.15f), Size(w * 0.70f, w * 0.70f), style = stroke)
        val path = Path().apply {
            moveTo(w * 0.75f, w * 0.11f)
            lineTo(w * 0.86f, w * 0.34f)
            lineTo(w * 0.62f, w * 0.34f)
        }
        drawPath(path, color, style = stroke)
    }
}

/** 上一首：左向圆角三角 + 左侧竖线。 */
@Composable
internal fun PrevGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(color, topLeft = Offset(w * 0.10f, h * 0.16f), size = Size(w * 0.13f, h * 0.68f), cornerRadius = CornerRadius(w * 0.06f))
        val path = Path().apply {
            moveTo(w * 0.86f, h * 0.20f)
            lineTo(w * 0.30f, h * 0.50f)
            lineTo(w * 0.86f, h * 0.80f)
            close()
        }
        drawPath(path, color)
    }
}

/** 下一首：右向圆角三角 + 右侧竖线。 */
@Composable
internal fun NextGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(color, topLeft = Offset(w * 0.77f, h * 0.16f), size = Size(w * 0.13f, h * 0.68f), cornerRadius = CornerRadius(w * 0.06f))
        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.20f)
            lineTo(w * 0.70f, h * 0.50f)
            lineTo(w * 0.14f, h * 0.80f)
            close()
        }
        drawPath(path, color)
    }
}

/** 铅笔：编辑。 */
@Composable
internal fun EditGlyph(color: Color, box: Dp = 14.dp) {
    Canvas(Modifier.size(box)) {
        val w = size.width
        val h = size.height
        fun x(v: Float) = w * v / 100f
        fun y(v: Float) = h * v / 100f
        val stroke = Stroke(width = h * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val body = Path().apply {
            moveTo(x(15f), y(85f))
            lineTo(x(29f), y(58f))
            lineTo(x(62f), y(25f))
            lineTo(x(75f), y(38f))
            lineTo(x(42f), y(71f))
            close()
        }
        drawPath(body, color, style = stroke)
        drawLine(
            color = color,
            start = Offset(x(54f), y(33f)),
            end = Offset(x(67f), y(46f)),
            strokeWidth = h * 0.09f,
            cap = StrokeCap.Round,
        )
    }
}
