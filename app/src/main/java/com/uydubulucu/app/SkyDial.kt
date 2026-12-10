package com.uydubulucu.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Gökyüzü haritasında bir uydu. [index] uydu listesindeki sıradır (özel boylam için -1). */
data class SkyItem(val label: String, val azimuth: Double, val elevation: Double, val index: Int)

/**
 * Merkezi zirve (tam tepe), kenarı ufuk olan yuvarlak gökyüzü haritası.
 * Harita telefonun baktığı yöne göre döner (üst = telefonun baktığı yön).
 * Beyaz nişangah telefonun ucunun tam olarak nereye baktığını gösterir; uydu noktası
 * nişangahın içine girince kilitlenmiş olursunuz.
 */
@Composable
fun SkyDial(
    heading: Double?,
    phoneElevation: Double?,
    items: List<SkyItem>,
    arc: List<Pair<Double, Double>>,
    selectedIndex: Int,
    target: SkyItem?,
    locked: Boolean,
    hasLocation: Boolean,
    onPick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "pulseValue",
    )
    val latestItems by rememberUpdatedState(items)
    val latestHeading by rememberUpdatedState(heading ?: 0.0)
    val latestOnPick by rememberUpdatedState(onPick)

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures { tap ->
                val w = size.width.toFloat()
                val h = size.height.toFloat()
                val c = Offset(w / 2f, h / 2f)
                val rOuter = min(w, h) / 2f - 10.dp.toPx()
                val rIn = rOuter - 34.dp.toPx()
                var best: SkyItem? = null
                var bestD = 28.dp.toPx()
                for (item in latestItems) {
                    val p = skyPoint(c, rIn, item.azimuth, item.elevation, latestHeading)
                    val d = (p - tap).getDistance()
                    if (d < bestD) {
                        bestD = d
                        best = item
                    }
                }
                val hit = best
                if (hit != null) latestOnPick(hit.index)
            }
        },
    ) {
        val w = size.width
        val h = size.height
        val c = Offset(w / 2f, h / 2f)
        val rOuter = min(w, h) / 2f - 10.dp.toPx()
        val rIn = rOuter - 34.dp.toPx()
        val hd = heading ?: 0.0
        val ringColor = if (locked) Pal.Lock else Pal.Accent
        val faint = Color.White.copy(alpha = 0.12f)

        // 1) Gökyüzü diski
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF1B3A5C), Color(0xFF09131F)),
                center = c,
                radius = rIn,
            ),
            radius = rIn,
            center = c,
        )

        // 2) Elevasyon halkaları (60° ve 30°) ve yön çizgileri
        drawCircle(faint, radius = rIn / 3f, center = c, style = Stroke(1.dp.toPx()))
        drawCircle(faint, radius = rIn * 2f / 3f, center = c, style = Stroke(1.dp.toPx()))
        rotate(-hd.toFloat(), c) {
            drawLine(faint, Offset(c.x, c.y - rIn), Offset(c.x, c.y + rIn), 1.dp.toPx())
            drawLine(faint, Offset(c.x - rIn, c.y), Offset(c.x + rIn, c.y), 1.dp.toPx())
        }
        val tiny = TextStyle(color = Color.White.copy(alpha = 0.35f), fontSize = 9.sp)
        val l60 = textMeasurer.measure("60°", tiny)
        drawText(
            textLayoutResult = l60,
            topLeft = Offset(c.x + 3.dp.toPx(), c.y - rIn / 3f - l60.size.height),
        )
        val l30 = textMeasurer.measure("30°", tiny)
        drawText(
            textLayoutResult = l30,
            topLeft = Offset(c.x + 3.dp.toPx(), c.y - rIn * 2f / 3f - l30.size.height),
        )

        // 3) Geostationer yay (uyduların dizildiği çizgi)
        if (arc.size > 1) {
            val path = Path()
            arc.forEachIndexed { i, pt ->
                val p = skyPoint(c, rIn, pt.first, pt.second, hd)
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.35f),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(8.dp.toPx(), 8.dp.toPx()),
                        0f,
                    ),
                ),
            )
        }

        // 4) Merkezden hedefe giden yön çizgisi
        if (target != null) {
            val tp = skyPoint(c, rIn, target.azimuth, target.elevation, hd)
            drawLine(Pal.Target.copy(alpha = 0.35f), c, tp, 1.5.dp.toPx())
        }

        // 5) Diğer uydular
        for (item in items) {
            if (item.index == selectedIndex) continue
            val p = skyPoint(c, rIn, item.azimuth, item.elevation, hd)
            drawCircle(Color.White.copy(alpha = 0.18f), radius = 8.dp.toPx(), center = p)
            drawCircle(Color.White.copy(alpha = 0.9f), radius = 3.5.dp.toPx(), center = p)
        }

        // 6) Hedef uydu
        if (target != null) {
            val tp = skyPoint(c, rIn, target.azimuth, target.elevation, hd)
            val col = if (locked) Pal.Lock else Pal.Target
            if (locked) {
                drawCircle(
                    Pal.Lock.copy(alpha = (1f - pulse) * 0.6f),
                    radius = (12f + 16f * pulse).dp.toPx(),
                    center = tp,
                    style = Stroke(2.dp.toPx()),
                )
            }
            drawCircle(col.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = tp)
            drawCircle(col, radius = 7.dp.toPx(), center = tp)
        }

        // 7) Etiketler (üst üste binenleri atla)
        val placed = mutableListOf<Rect>()
        if (target != null) {
            val tp = skyPoint(c, rIn, target.azimuth, target.elevation, hd)
            val l = textMeasurer.measure(
                target.label,
                TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            )
            val padX = 8.dp.toPx()
            val padY = 4.dp.toPx()
            val bw = l.size.width + 2f * padX
            val bh = l.size.height + 2f * padY
            val x = clampF(tp.x + 12.dp.toPx(), 2f, w - bw - 2f)
            val y = clampF(tp.y - bh - 12.dp.toPx(), 2f, h - bh - 2f)
            drawRoundRect(
                color = (if (locked) Pal.Lock else Pal.Accent).copy(alpha = 0.92f),
                topLeft = Offset(x, y),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(8.dp.toPx()),
            )
            drawText(textLayoutResult = l, topLeft = Offset(x + padX, y + padY))
            placed.add(Rect(x, y, x + bw, y + bh))
        }
        val labelStyle = TextStyle(color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
        for (item in items) {
            if (item.index == selectedIndex) continue
            val p = skyPoint(c, rIn, item.azimuth, item.elevation, hd)
            val l = textMeasurer.measure(item.label, labelStyle)
            val x = p.x + 8.dp.toPx()
            val y = p.y - l.size.height / 2f
            val r = Rect(x - 2f, y - 1f, x + l.size.width + 2f, y + l.size.height + 1f)
            if (x + l.size.width > w || placed.any { it.overlaps(r) }) continue
            drawText(textLayoutResult = l, topLeft = Offset(x, y))
            placed.add(r)
        }

        // 8) Telefonun nişangahı (sabit eksen üzerinde, elevasyona göre iner/çıkar)
        if (heading != null && phoneElevation != null) {
            val rr = rIn * ((90.0 - phoneElevation.coerceIn(0.0, 90.0)) / 90.0).toFloat()
            val rp = Offset(c.x, c.y - rr)
            val rc = if (locked) Pal.Lock else Color.White
            drawLine(rc.copy(alpha = 0.25f), c, rp, 1.dp.toPx())
            drawCircle(rc, radius = 16.dp.toPx(), center = rp, style = Stroke(2.dp.toPx()))
            val gap = 16.dp.toPx()
            for (d in listOf(Offset(0f, -1f), Offset(0f, 1f), Offset(-1f, 0f), Offset(1f, 0f))) {
                drawLine(rc, rp + d * (gap - 3.dp.toPx()), rp + d * (gap + 6.dp.toPx()), 2.dp.toPx())
            }
            drawCircle(rc, radius = 2.dp.toPx(), center = rp)
        }

        // 9) Merkez (konumunuz)
        drawCircle(Color.White, radius = 3.dp.toPx(), center = c)

        // 10) Dönen pusula halkası
        rotate(-hd.toFloat(), c) {
            drawCircle(ringColor, radius = rOuter, center = c, style = Stroke(2.5.dp.toPx()))
            drawCircle(
                ringColor.copy(alpha = 0.5f),
                radius = rIn + 2.dp.toPx(),
                center = c,
                style = Stroke(1.dp.toPx()),
            )
            for (deg in 0 until 360 step 2) {
                val major = deg % 10 == 0
                val len = when {
                    deg % 90 == 0 -> 14.dp.toPx()
                    deg % 30 == 0 -> 11.dp.toPx()
                    major -> 8.dp.toPx()
                    else -> 4.dp.toPx()
                }
                val a = Math.toRadians(deg.toDouble())
                val s = sin(a).toFloat()
                val co = cos(a).toFloat()
                drawLine(
                    ringColor,
                    Offset(c.x + rOuter * s, c.y - rOuter * co),
                    Offset(c.x + (rOuter - len) * s, c.y - (rOuter - len) * co),
                    if (major) 1.6.dp.toPx() else 1.dp.toPx(),
                )
            }
            for (deg in 0 until 360 step 30) {
                val cardinal = deg % 90 == 0
                val text = when (deg) {
                    0 -> "K"
                    90 -> "D"
                    180 -> "G"
                    270 -> "B"
                    else -> deg.toString()
                }
                val style = if (cardinal) {
                    TextStyle(
                        color = if (deg == 0) Pal.Accent else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else {
                    TextStyle(color = Pal.TextDim, fontSize = 10.sp)
                }
                val l = textMeasurer.measure(text, style)
                rotate(deg.toFloat(), c) {
                    drawText(
                        textLayoutResult = l,
                        topLeft = Offset(c.x - l.size.width / 2f, c.y - rOuter + 16.dp.toPx()),
                    )
                }
            }
        }

        // 11) Sabit üst işaret (telefonun baktığı yön)
        val tri = Path().apply {
            moveTo(c.x - 7.dp.toPx(), c.y - rOuter - 9.dp.toPx())
            lineTo(c.x + 7.dp.toPx(), c.y - rOuter - 9.dp.toPx())
            lineTo(c.x, c.y - rOuter + 3.dp.toPx())
            close()
        }
        drawPath(tri, if (locked) Pal.Lock else Color.White)

        // 12) Konum yoksa bilgi yazısı
        if (!hasLocation) {
            val l = textMeasurer.measure(
                "Konum gerekli",
                TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp),
            )
            drawText(
                textLayoutResult = l,
                topLeft = Offset(c.x - l.size.width / 2f, c.y + rIn / 2f),
            )
        }
    }
}

private fun clampF(v: Float, lo: Float, hi: Float): Float = max(lo, min(v, hi))

/** Gökyüzü noktasını ekran koordinatına çevirir. Merkez = zirve (90°), kenar = ufuk (0°). */
private fun skyPoint(c: Offset, rIn: Float, az: Double, el: Double, heading: Double): Offset {
    val rr = rIn * ((90.0 - el.coerceIn(0.0, 90.0)) / 90.0).toFloat()
    val a = Math.toRadians(az - heading)
    return Offset(c.x + rr * sin(a).toFloat(), c.y - rr * cos(a).toFloat())
}
