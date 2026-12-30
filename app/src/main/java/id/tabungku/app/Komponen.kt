package id.tabungku.app

import androidx.compose.foundation.lazy.LazyListScope
import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.SharedPreferences
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// Warna, gaya, kartu, dan menu yang dipakai layar utama

internal val Pudar = Color(0xB3FFFFFF)
internal val HijauMuda = Color(0xFF6EE7B7)
internal val MerahMuda = Color(0xFFFCA5A5)
internal val KacaBorderColor = Color(0x17FFFFFF)
internal val KacaBentukDefault = RoundedCornerShape(20.dp)

// Cache brush khusus menu kaca bawah bergaya iOS Liquid Glass
internal val DaftarMenu = listOf("Beranda", "Target", "Riwayat", "Profil")
internal val MenuKacaOverlayBrush = Brush.linearGradient(
    listOf(Color(0x36FFFFFF), Color(0x0DFFFFFF), Color(0x24FFFFFF))
)
internal val MenuKacaBorderBrush = Brush.linearGradient(
    listOf(Color(0x8CFFFFFF), Color(0x26FFFFFF), Color(0x4DFFFFFF))
)
internal val PillKacaKilauBrush = Brush.horizontalGradient(
    listOf(Color.Transparent, Color(0xAAFFFFFF), Color.Transparent)
)
internal val WarnaTeksMenuMati = Color(0xB8FFFFFF)
internal val WarnaTeksMenuAktif = Color(0xFFFEF3C7)

// Efek kaca: putih transparan dengan intensitas dinamis + garis tepi tipis
internal fun Modifier.kaca(brush: Brush, bentuk: Shape = KacaBentukDefault) = this
    .clip(bentuk)
    .background(brush)
    .border(1.dp, KacaBorderColor, bentuk)

// Kartu mengecil halus saat digeser keluar layar tanpa memicu offscreen alpha layer
// Hindari membaca layoutInfo dan menghitung transform tiap frame scroll.
internal fun Modifier.efekScroll(daftar: LazyListState, kunci: Any): Modifier = this

internal fun batasWaktuFilter(filter: String): Long {
    if (filter == "Semua") return 0L
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    when (filter) {
        "Minggu Ini" -> cal.add(Calendar.DAY_OF_YEAR, -6)
        "Bulan Ini" -> cal.set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KartuTransaksiSwipe(
    item: Transaksi,
    target: TargetTabungan?,
    pengaturan: PengaturanApp,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onHapus: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { nilai ->
            when (nilai) {
                SwipeToDismissBoxValue.EndToStart -> {
                    onHapus()
                    false
                }
                SwipeToDismissBoxValue.StartToEnd -> {
                    onEdit()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        backgroundContent = {
            val arah = dismissState.dismissDirection
            val warnaLatar = when (arah) {
                SwipeToDismissBoxValue.EndToStart -> Color(0x55EF4444)
                SwipeToDismissBoxValue.StartToEnd -> aksen.copy(alpha = 0.28f)
                else -> Color.Transparent
            }
            val align = if (arah == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(KacaBentukDefault)
                    .background(warnaLatar)
                    .padding(horizontal = 22.dp),
                contentAlignment = align
            ) {
                when (arah) {
                    SwipeToDismissBoxValue.EndToStart -> Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = MerahMuda)
                    SwipeToDismissBoxValue.StartToEnd -> Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color.White)
                    else -> Unit
                }
            }
        }
    ) {
        KartuTransaksi(
            item = item,
            target = target,
            pengaturan = pengaturan,
            aksen = aksen,
            kacaBrush = kacaBrush,
            onClick = onClick
        )
    }
}

@Composable
internal fun KartuTransaksi(
    item: Transaksi,
    target: TargetTabungan?,
    pengaturan: PengaturanApp,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val masuk = item.judul == "Tambah"
    val kategoriLabel = item.kategori.ifBlank { "Umum" }
    Row(
        modifier
            .fillMaxWidth()
            .kaca(kacaBrush)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    when {
                        item.isTransfer -> "Transfer"
                        masuk -> "Nabung"
                        else -> "Ambil"
                    },
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                TagKecil("${emojiUntukKategori(kategoriLabel, pengaturan)} $kategoriLabel", Color(0x33FFFFFF), Color.White)
                if (target != null) {
                    TagKecil("${target.emoji} ${target.nama}", aksen.copy(alpha = 0.22f), aksen)
                }
                if (!item.lampiranPath.isNullOrBlank()) {
                    Text("📎", fontSize = 11.sp)
                }
            }
            if (item.catatan.isNotBlank()) {
                Text(
                    item.catatan,
                    color = Color(0xE6FFFFFF),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(formatTanggal(item.waktu), color = Pudar, fontSize = 11.sp)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            (if (masuk) "+ " else "− ") + tampilNominal(item.jumlah, pengaturan.sembunyikanSaldo),
            color = when {
                item.isTransfer -> aksen
                masuk -> HijauMuda
                else -> MerahMuda
            },
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
internal fun KartuTarget(
    target: TargetTabungan,
    terkumpul: Long,
    sembunyikanSaldo: Boolean,
    aksen: Color,
    kacaBrush: Brush,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onNabung: () -> Unit,
    onArsipkan: () -> Unit
) {
    val progres = (terkumpul.toFloat() / target.nominal.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val infoDeadline = remember(target, terkumpul, sembunyikanSaldo) {
        hitungKebutuhanDeadline(target, terkumpul, sembunyikanSaldo)
    }
    Column(
        modifier
            .fillMaxWidth()
            .kaca(kacaBrush)
            .clickable(onClick = onEdit)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${target.emoji} ${target.nama}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
                Text(
                    "${tampilNominal(terkumpul, sembunyikanSaldo)} / ${tampilNominal(target.nominal, sembunyikanSaldo)}",
                    color = Pudar,
                    fontSize = 12.sp
                )
            }
            val selesai = terkumpul >= target.nominal
            TextButton(onClick = if (selesai) onArsipkan else onNabung) {
                Text(if (selesai) "📦 Arsipkan" else "+ Nabung", color = aksen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Bilah(progres, aksen)
        Text(
            if (terkumpul >= target.nominal) "Target tercapai 🎉"
            else "${(progres * 100).toInt()}% • Kurang ${tampilNominal((target.nominal - terkumpul).coerceAtLeast(0L), sembunyikanSaldo)}",
            color = if (terkumpul >= target.nominal) HijauMuda else Pudar,
            fontSize = 12.sp
        )
        if (!infoDeadline.isNullOrBlank()) {
            Text(
                "⏳ $infoDeadline",
                color = aksen.copy(alpha = 0.92f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
internal fun TagKecil(teks: String, latar: Color, warnaTeks: Color) {
    Text(
        teks,
        color = warnaTeks,
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(latar)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
internal fun Bilah(progres: Float, aksen: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0x33FFFFFF))) {
        Box(Modifier.fillMaxWidth(progres).fillMaxHeight().background(aksen))
    }
}

@Composable
internal fun Tombol(ikon: String, nama: String, aksen: Color, kacaBrush: Brush, klik: () -> Unit) {
    val sentuh = remember { MutableInteractionSource() }
    val ditekan by sentuh.collectIsPressedAsState()
    val skala by animateFloatAsState(
        if (ditekan) 0.85f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "skala"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(width = 96.dp, height = 60.dp).scale(skala).kaca(kacaBrush, RoundedCornerShape(20.dp))
                .clickable(interactionSource = sentuh, indication = null, onClick = klik),
            contentAlignment = Alignment.Center
        ) {
            Text(ikon, color = aksen, fontSize = 28.sp)
        }
        Spacer(Modifier.height(6.dp))
        Text(nama, color = Color.White, fontSize = 13.sp)
    }
}

@Composable
internal fun JudulKaca(tampil: Boolean, saldo: String, warnaLatar: Color, aksen: Color, kacaBrush: Brush) {
    AnimatedVisibility(
        visible = tampil,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .clip(CircleShape)
                .background(warnaLatar)
                .kaca(kacaBrush, CircleShape)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text("TabungKu", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(saldo, color = aksen, fontWeight = FontWeight.Bold)
        }
    }
}

// Menu bawah melayang dengan indikator kaca geser bergaya iOS (tap & drag)
@Composable
internal fun MenuKacaBawah(
    halaman: String,
    dasarBrush: Brush,
    pillFillBrush: Brush,
    pillBorderBrush: Brush,
    onPilih: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val indeksAktif = remember(halaman) {
        DaftarMenu.indexOf(halaman).coerceAtLeast(0)
    }
    val posisiPill = remember { Animatable(indeksAktif.toFloat()) }
    var sedangGeser by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val halamanTerbaru by rememberUpdatedState(halaman)
    val indeksTerbaru by rememberUpdatedState(indeksAktif)

    val skalaTekan by animateFloatAsState(
        targetValue = if (sedangGeser) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 500f),
        label = "skala_pill"
    )

    LaunchedEffect(indeksAktif, sedangGeser) {
        if (!sedangGeser) {
            posisiPill.animateTo(
                targetValue = indeksAktif.toFloat(),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f)
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(CircleShape)
            .background(dasarBrush)
            .background(MenuKacaOverlayBrush)
            .border(1.dp, MenuKacaBorderBrush, CircleShape)
            .padding(6.dp)
    ) {
        val lebarTab = maxWidth / DaftarMenu.size
        val lebarTabPx = with(density) { lebarTab.toPx() }.coerceAtLeast(1f)
        val batasMax = (DaftarMenu.size - 1).toFloat()

        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pointerInput(lebarTabPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { sedangGeser = true },
                        onDragEnd = {
                            sedangGeser = false
                            val targetIndeks = posisiPill.value.roundToInt().coerceIn(0, DaftarMenu.lastIndex)
                            val targetNama = DaftarMenu[targetIndeks]
                            if (targetNama != halamanTerbaru) {
                                onPilih(targetNama)
                            } else {
                                scope.launch {
                                    posisiPill.animateTo(
                                        targetIndeks.toFloat(),
                                        spring(dampingRatio = 0.72f, stiffness = 360f)
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            sedangGeser = false
                            scope.launch {
                                posisiPill.animateTo(
                                    indeksTerbaru.toFloat(),
                                    spring(dampingRatio = 0.72f, stiffness = 360f)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            val baru = (posisiPill.value + dragAmount / lebarTabPx)
                                .coerceIn(-0.10f, batasMax + 0.10f)
                            scope.launch { posisiPill.snapTo(baru) }
                        }
                    )
                }
        ) {
            Box(
                Modifier
                    .width(lebarTab)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val pos = posisiPill.value
                        val jarakDariTarget = abs(pos - indeksAktif.toFloat()).coerceIn(0f, 1f)
                        val efekRegang = if (sedangGeser) 0f else jarakDariTarget * 0.08f
                        translationX = pos * lebarTabPx
                        scaleX = skalaTekan + efekRegang
                        scaleY = if (sedangGeser) 1.08f else 1f - (jarakDariTarget * 0.03f)
                    }
                    .clip(CircleShape)
                    .background(pillFillBrush)
                    .border(1.dp, pillBorderBrush, CircleShape)
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 1.dp, start = 12.dp, end = 12.dp)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(PillKacaKilauBrush)
                )
            }

            Row(Modifier.fillMaxSize()) {
                DaftarMenu.forEachIndexed { index, nama ->
                    val interaksi = remember { MutableInteractionSource() }
                    val kedekatan by remember(index) {
                        derivedStateOf { (1f - abs(posisiPill.value - index)).coerceIn(0f, 1f) }
                    }
                    val warnaTeks = lerp(WarnaTeksMenuMati, WarnaTeksMenuAktif, kedekatan)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interaksi,
                                indication = null
                            ) {
                                onPilih(nama)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                when (nama) {
                                    "Beranda" -> Icons.Rounded.Home
                                    "Target" -> Icons.Rounded.Flag
                                    "Riwayat" -> Icons.Rounded.History
                                    else -> Icons.Rounded.Person
                                },
                                contentDescription = null,
                                tint = warnaTeks,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                nama,
                                color = warnaTeks,
                                fontWeight = if (kedekatan > 0.5f) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

// Chip filter berbentuk pil, terisi warna aksen saat dipilih
@Composable
internal fun ChipPil(aksen: Color, selected: Boolean, onClick: () -> Unit, label: String) {
    Text(
        label,
        color = if (selected) Color(0xFF0B1220) else Color.White,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) aksen else Color(0x17FFFFFF))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}
