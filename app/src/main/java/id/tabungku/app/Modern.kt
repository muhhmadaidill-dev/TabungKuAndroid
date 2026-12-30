package id.tabungku.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Warna dan bentuk komponen Material mengikuti tema aplikasi. */
@Composable
fun TemaAplikasi(tema: TemaWarna, isi: @Composable () -> Unit) {
    val dasar = lerp(tema.latar[0], Color.White, 0.06f)
    val naik = lerp(tema.latar[0], Color.White, 0.11f)
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = tema.aksen,
            onPrimary = tema.latar[0],
            secondaryContainer = tema.aksen.copy(alpha = 0.24f).compositeOver(dasar),
            onSecondaryContainer = Color.White,
            surface = dasar,
            surfaceContainerLow = dasar,
            surfaceContainer = dasar,
            surfaceContainerHigh = naik,
            surfaceContainerHighest = naik
        ),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(16.dp),
            small = RoundedCornerShape(14.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = isi
    )
}

/** Form dalam lembar dari bawah: judul + tombol tutup, isi yang bisa digulir, dan satu tombol utama. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LembarForm(
    onDismissRequest: () -> Unit,
    judul: String,
    tombol: String? = null,
    tombolAktif: Boolean = true,
    onTombol: () -> Unit = {},
    isi: @Composable () -> Unit
) {
    val warna = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    judul, color = Color.White, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismissRequest) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup", tint = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.weight(1f, fill = false)) { isi() }
            if (tombol != null) {
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onTombol,
                    enabled = tombolAktif,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = warna.primary, contentColor = warna.onPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) { Text(tombol, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

data class Menu(val ikon: ImageVector, val judul: String, val nilai: String, val klik: () -> Unit)

/** Menu berbentuk kotak dua kolom. */
@Composable
fun KisiMenu(menu: List<Menu>, kacaModifier: Modifier, aksen: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        menu.chunked(2).forEach { baris ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                baris.forEach { m ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight().then(kacaModifier)
                            .clickable(onClick = m.klik).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LencanaIkon(m.ikon, aksen)
                        Text(
                            m.judul, color = Color.White, fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                        Text(m.nilai, color = Color(0xB3FFFFFF), fontSize = 12.sp)
                    }
                }
                if (baris.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun LencanaIkon(ikon: ImageVector, warna: Color) {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(warna.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(ikon, contentDescription = null, tint = warna, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun KepalaProfil(nama: String, keterangan: String, aksen: Color, kacaModifier: Modifier, klik: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(kacaModifier).clickable(onClick = klik).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(aksen), contentAlignment = Alignment.Center) {
            Text(
                nama.trim().take(1).uppercase().ifEmpty { "T" },
                color = Color(0xFF0B1220), fontSize = 22.sp, fontWeight = FontWeight.Bold
            )
        }
        Column(Modifier.weight(1f)) {
            Text(nama.ifBlank { "Atur nama panggilan" }, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(keterangan, color = Color(0xB3FFFFFF), fontSize = 12.sp)
        }
    }
}
