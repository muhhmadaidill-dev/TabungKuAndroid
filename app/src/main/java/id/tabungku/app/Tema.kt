package id.tabungku.app

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

data class TemaWarna(
    val nama: String,
    val label: String,
    val latar: List<Color>,
    val aksen: Color,
    val gelembungAtas: Color,
    val gelembungBawah: Color,
    val previewDot: Color
) {
    val latarBrush: Brush = Brush.verticalGradient(listOf(latar[0], latar[0], latar[1]))
    val gelembungAtasBrush: Brush = Brush.radialGradient(listOf(gelembungAtas.copy(alpha = 0.16f), Color.Transparent))
    val gelembungBawahBrush: Brush = Brush.radialGradient(listOf(gelembungBawah.copy(alpha = 0.08f), Color.Transparent))
}

val DAFTAR_TEMA = listOf(
    TemaWarna(
        nama = "Emerald",
        label = "Emerald",
        latar = listOf(Color(0xFF042F2E), Color(0xFF065F46), Color(0xFF0F766E)),
        aksen = Color(0xFFFBBF24),
        gelembungAtas = Color(0x55FBBF24),
        gelembungBawah = Color(0x4434D399),
        previewDot = Color(0xFF10B981)
    ),
    TemaWarna(
        nama = "Midnight",
        label = "Midnight",
        latar = listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF1D4ED8)),
        aksen = Color(0xFF38BDF8),
        gelembungAtas = Color(0x5538BDF8),
        gelembungBawah = Color(0x446366F1),
        previewDot = Color(0xFF3B82F6)
    ),
    TemaWarna(
        nama = "Purple",
        label = "Purple",
        latar = listOf(Color(0xFF1E1038), Color(0xFF3B0764), Color(0xFF6D28D9)),
        aksen = Color(0xFFF0ABFC),
        gelembungAtas = Color(0x55F0ABFC),
        gelembungBawah = Color(0x44A78BFA),
        previewDot = Color(0xFFA855F7)
    ),
    TemaWarna(
        nama = "Sunset",
        label = "Sunset",
        latar = listOf(Color(0xFF2B1018), Color(0xFF7C2D12), Color(0xFFB45309)),
        aksen = Color(0xFFFDE047),
        gelembungAtas = Color(0x55FB923C),
        gelembungBawah = Color(0x44F43F5E),
        previewDot = Color(0xFFF97316)
    )
)

fun temaUntuk(nama: String): TemaWarna =
    DAFTAR_TEMA.firstOrNull { it.nama.equals(nama, ignoreCase = true) } ?: DAFTAR_TEMA.first()
