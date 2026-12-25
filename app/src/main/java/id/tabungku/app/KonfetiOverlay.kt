package id.tabungku.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import kotlin.random.Random

private data class PartikelKonfeti(
    val xAwal: Float,
    val kecepatanY: Float,
    val goyangFreq: Float,
    val goyangAmp: Float,
    val ukuran: Float,
    val warna: Color,
    val rotasiAwal: Float,
    val kecepatanRotasi: Float,
    val delay: Float
)

@Composable
fun KonfetiOverlay(
    tampil: Boolean,
    onSelesai: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!tampil) return

    val progress = remember { Animatable(0f) }
    val partikel = remember {
        val warnaList = listOf(
            Color(0xFFFBBF24),
            Color(0xFF34D399),
            Color(0xFF38BDF8),
            Color(0xFFF472B6),
            Color(0xFFA78BFA),
            Color(0xFFFEF08A),
            Color(0xFFFFFFFF)
        )
        val rng = Random(System.currentTimeMillis())
        List(75) {
            PartikelKonfeti(
                xAwal = rng.nextFloat(),
                kecepatanY = 0.75f + rng.nextFloat() * 0.85f,
                goyangFreq = 3f + rng.nextFloat() * 5f,
                goyangAmp = 14f + rng.nextFloat() * 34f,
                ukuran = 7f + rng.nextFloat() * 10f,
                warna = warnaList[it % warnaList.size],
                rotasiAwal = rng.nextFloat() * 360f,
                kecepatanRotasi = 180f + rng.nextFloat() * 360f,
                delay = rng.nextFloat() * 0.25f
            )
        }
    }

    LaunchedEffect(Unit) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 2600, easing = LinearEasing))
        onSelesai()
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val pGlobal = progress.value
        val w = size.width
        val h = size.height
        partikel.forEach { p ->
            val t = ((pGlobal - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (t <= 0f || t >= 1f) return@forEach
            val x = p.xAwal * w + sin(t * p.goyangFreq * Math.PI).toFloat() * p.goyangAmp
            val y = -30f + t * (h + 90f) * p.kecepatanY
            val alpha = (1f - (t - 0.72f).coerceAtLeast(0f) / 0.28f).coerceIn(0f, 1f)
            val rotasi = p.rotasiAwal + t * p.kecepatanRotasi
            rotate(degrees = rotasi, pivot = Offset(x, y)) {
                drawRect(
                    color = p.warna.copy(alpha = alpha),
                    topLeft = Offset(x - p.ukuran / 2f, y - p.ukuran / 3f),
                    size = Size(p.ukuran, p.ukuran * 0.58f)
                )
            }
        }
    }
}
