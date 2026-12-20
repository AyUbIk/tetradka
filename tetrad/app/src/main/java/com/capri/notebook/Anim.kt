package com.capri.notebook

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.*
import kotlin.random.Random

val Desk = Color(0xFF17120E)

/** Во время анимаций страница под обложкой не должна реагировать на касания. */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val e = awaitPointerEvent(PointerEventPass.Initial)
            e.changes.forEach { it.consume() }
        }
    }
}

private fun seg(t: Float, a: Float, b: Float): Float {
    val x = ((t - a) / (b - a)).coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** Тетрадь лежит на столе закрытой, потом обложка откидывается и камера приближается. */
@Composable
fun OpeningScreen(
    cover: @Composable (Modifier) -> Unit,
    page: @Composable () -> Unit,
    onDone: () -> Unit
) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1f, tween(2800, easing = LinearEasing))
        onDone()
    }
    Box(Modifier.fillMaxSize().background(Desk).blockTouches()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val s = 0.74f + 0.26f * seg(t.value, 0.55f, 1f)
                scaleX = s; scaleY = s
            }
        ) {
            page()
            cover(
                Modifier.fillMaxSize().graphicsLayer {
                    val a = 172f * seg(t.value, 0.22f, 0.68f)
                    rotationY = -a
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    cameraDistance = 12f * density
                    alpha = if (a < 90f) 1f else 0f
                }
            )
        }
    }
}

private class Seed(val x: Float, val y: Float, val delay: Float, val wob: Float)
private class Ember(val seed: Int, val ang: Float, val born: Float, val speed: Float, val size: Float, val drift: Float)

private const val CLOSE_A = 0.03f
private const val CLOSE_B = 0.11f
private const val PULL_B = 0.30f
private const val BURN_A = 0.30f
private const val BURN_B = 0.78f

private fun burnP(v: Float) = ((v - BURN_A) / (BURN_B - BURN_A)).coerceIn(0f, 1f)

/** Захлоп -> камера отъезжает -> тетрадь горит -> под ней чёрная Goon Note -> камера возвращается. */
@Composable
fun BurnScreen(page: @Composable () -> Unit, onDone: () -> Unit) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        t.animateTo(1f, tween(7500, easing = LinearEasing))
        onDone()
    }
    val seeds = remember {
        val r = Random(993)
        val l = ArrayList<Seed>()
        for (cx in 0 until 3) for (cy in 0 until 5) {
            l.add(
                Seed(
                    (cx + 0.5f + (r.nextFloat() - 0.5f) * 0.5f) / 3f,
                    (cy + 0.5f + (r.nextFloat() - 0.5f) * 0.5f) / 5f,
                    r.nextFloat() * 0.55f,
                    r.nextFloat() * 6.28f
                )
            )
        }
        l
    }
    val embers = remember {
        val r = Random(7)
        List(90) {
            Ember(
                r.nextInt(seeds.size), r.nextFloat() * 6.2831f, r.nextFloat(),
                0.25f + r.nextFloat() * 0.5f, 2f + r.nextFloat() * 4f, (r.nextFloat() - 0.5f) * 80f
            )
        }
    }
    val closed by remember { derivedStateOf { t.value >= CLOSE_B } }

    Box(
        Modifier.fillMaxSize().background(Desk).blockTouches().drawBehind {
            val b = burnP(t.value)
            val a = 0.30f * sin(b * PI.toFloat())
            if (a > 0f) {
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFFFF6A00).copy(alpha = a), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.maxDimension * 0.7f
                    )
                )
            }
        }
    ) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val v = t.value
                val s = 1f - 0.08f * seg(v, 0f, CLOSE_B) - 0.37f * seg(v, CLOSE_B, PULL_B) + 0.45f * seg(v, BURN_B, 1f)
                scaleX = s; scaleY = s
                rotationX = 14f * seg(v, CLOSE_B, PULL_B) - 14f * seg(v, BURN_B, 1f)
                cameraDistance = 12f * density
            }
        ) {
            if (closed) DeathCover(Modifier.fillMaxSize()) else page()

            // зелёная обложка: захлопывается, потом выгорает дырами, сквозь которые видна чёрная
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val v = t.value
                        val a = 172f * (1f - seg(v, CLOSE_A, CLOSE_B))
                        rotationY = -a
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        cameraDistance = 12f * density
                        compositingStrategy = CompositingStrategy.Offscreen
                        clip = true
                        alpha = if (a < 90f && v < BURN_B + 0.02f) 1f else 0f
                    }
                    .drawWithContent {
                        drawContent()
                        val v = t.value
                        val b = burnP(v)
                        if (b > 0f) {
                            val px = 1.dp.toPx()
                            val rmax = hypot(size.width / 3f, size.height / 5f) * 0.95f
                            for (s in seeds) {
                                val lp = ((b - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
                                if (b <= s.delay) continue
                                val r = rmax * lp
                                val c = Offset(s.x * size.width, s.y * size.height)
                                val f = 1f + 0.06f * sin(v * 90f + s.wob)
                                drawCircle(Color(0xFF1B0F05), r + 30 * px * f, c)
                                drawCircle(Color(0xFFB3340B), r + 18 * px * f, c)
                                drawCircle(Color(0xFFFF8A1F), r + 9 * px * f, c)
                                drawCircle(Color(0xFFFFD54A), r + 3 * px, c)
                            }
                            for (s in seeds) {
                                if (b <= s.delay) continue
                                val lp = ((b - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
                                drawCircle(
                                    Color.Black, rmax * lp,
                                    Offset(s.x * size.width, s.y * size.height),
                                    blendMode = BlendMode.DstOut
                                )
                            }
                        }
                    }
            ) {
                GreenCover(Modifier.fillMaxSize())
            }

            // искры
            Canvas(Modifier.fillMaxSize()) {
                val bb = ((t.value - BURN_A) / (BURN_B - BURN_A)).coerceIn(0f, 1.25f)
                if (bb <= 0f) return@Canvas
                val rmax = hypot(size.width / 3f, size.height / 5f) * 0.95f
                val px = 1.dp.toPx()
                for (e in embers) {
                    val s = seeds[e.seed]
                    val age = bb - e.born
                    if (age < 0f || age > 0.18f) continue
                    val lp = ((e.born - s.delay) / (1f - s.delay)).coerceIn(0f, 1f)
                    if (lp <= 0f) continue
                    val r0 = rmax * lp
                    val x = s.x * size.width + r0 * cos(e.ang) + e.drift * age * 5f
                    val y = s.y * size.height + r0 * sin(e.ang) - age * size.height * e.speed * 2.2f
                    if (x < 0f || x > size.width || y < 0f || y > size.height) continue
                    val k = 1f - age / 0.18f
                    drawCircle(
                        Color(0xFFFFB02E).copy(alpha = k.coerceIn(0f, 1f)),
                        e.size * px * (0.5f + 0.5f * k),
                        Offset(x, y)
                    )
                }
            }
        }
    }
}
